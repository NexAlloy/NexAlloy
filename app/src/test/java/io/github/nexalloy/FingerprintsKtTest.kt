package io.github.nexalloy

import io.github.nexalloy.morphe.Fingerprint
import kotlinx.serialization.Serializable
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.TestFactory
import org.junit.jupiter.params.AfterParameterizedClassInvocation
import org.junit.jupiter.params.ParameterizedClass
import org.junit.jupiter.params.provider.ArgumentsSource
import org.luckypray.dexkit.DexKitBridge
import org.luckypray.dexkit.result.ClassData
import org.luckypray.dexkit.result.FieldData
import org.luckypray.dexkit.result.MethodData
import org.luckypray.dexkit.wrap.DexField
import org.luckypray.dexkit.wrap.DexMethod
import java.io.File
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.lang.reflect.ParameterizedType
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap
import java.util.jar.JarFile

@ParameterizedClass
@ArgumentsSource(FilePathArgumentsProvider::class)
class FingerprintsKtTest(val apkPath: Path) {
    val context = contexts.computeIfAbsent(apkPath) { ApkContext(it.toString()) }
    val dexkit: DexKitBridge = context.dexkit
    val appVersion: AppVersion = context.appVersion

    // region Test runner

    private val errors = mutableListOf<Throwable>()
    private lateinit var resultGroup: FingerprintTestReport.Group

    companion object {
        private val contexts = ConcurrentHashMap<Path, ApkContext>()
        private val fingerprints = ConcurrentHashMap<String, Map<String, List<Finder>>>()

        @AfterParameterizedClassInvocation
        @JvmStatic
        fun closeApkContext(apkPath: Path) {
            contexts.remove(apkPath)?.close()
        }

        @AfterAll
        @JvmStatic
        fun writeJsonReport() = FingerprintTestReport.write()
    }

    private fun matchDescriptors(value: Any, allowAbstract: Boolean): List<String> = when (value) {
        is ClassData -> listOf(value.descriptor)
        is FieldData -> listOf(value.descriptor)
        is MethodData -> {
            check(allowAbstract || !Modifier.isAbstract(value.modifiers)) {
                "Matched abstract method: ${value.descriptor}"
            }
            listOf(value.descriptor)
        }
        is DexMethod -> matchDescriptors(checkNotNull(dexkit.getMethodData(value.serialize())), allowAbstract)
        is DexField -> matchDescriptors(checkNotNull(dexkit.getFieldData(value.serialize())), allowAbstract)
        is List<*> -> {
            assertTrue(value.isNotEmpty())
            value.flatMap { matchDescriptors(checkNotNull(it), allowAbstract) }
        }
        else -> if (value.javaClass.isAnnotationPresent(Serializable::class.java)) {
            // Validate the resolved variant's members without running the finder again.
            val getters = value.javaClass.declaredMethods.filter {
                it.name.startsWith("get") && it.parameterCount == 0 && !it.isStatic && !it.isSynthetic
            }
            assertTrue(getters.isNotEmpty())
            getters.sortedBy { it.name }.flatMap { getter ->
                matchDescriptors(checkNotNull(getter.invoke(value)), getter.isAnnotationPresent(AllowAbstract::class.java))
            }
        } else listOf(value.toString())
    }

    /**
     * Run a named fingerprint test, printing result and timing.
     */
    private fun runTest(name: String, annotations: Array<Annotation>, block: DexKitBridge.() -> Any?) {
        print("$name: ")
        val started = System.nanoTime()
        try {
            val value = block(dexkit)
            val matches = value?.let { matchDescriptors(it, annotations.any { it is AllowAbstract }) }.orEmpty()
            print(if (value is List<*>) value.joinToString(", ") else "$value")
            val time = (System.nanoTime() - started) / 1_000_000
            if (time > 20) print(", slow match: ${time}ms")
            println()
            resultGroup.results.add(FingerprintTestReport.Result(
                name, if (value == null) "unvalidated" else "matched", matches, time
            ))
        } catch (e: FingerprintNotApplicableException) {
            println("Skipping: ${e.message}")
            resultGroup.results.add(FingerprintTestReport.Result(
                name, "skipped", reason = e.message
            ))
        } catch (e: Throwable) {
            println()
            errors.add(e)
            System.err.println(e.stackTraceToString())
            resultGroup.results.add(FingerprintTestReport.Result(
                name, "failed", duration_ms = (System.nanoTime() - started) / 1_000_000,
                error = e.stackTraceToString()
            ))
        }
    }

    /**
     * Check @SkipTest / @RequireAppVersion / @TargetApp annotations.
     * Returns true if the test should be skipped.
     */
    private fun shouldSkip(
        name: String,
        annotations: Array<Annotation>,
        app: String,
    ): Boolean {
        fun skip(reason: String): Boolean {
            resultGroup.results.add(FingerprintTestReport.Result(name, "skipped", reason = reason))
            return true
        }

        if (annotations.any { it is SkipTest }) return skip("skip_test")

        annotations.filterIsInstance<TargetApp>().firstOrNull()?.let {
            if (it.app != app) return skip("target_app")
        }

        annotations.filterIsInstance<RequireAppVersion>().firstOrNull()?.let { anno ->
            try {
                match(appVersion, anno.minVersion, anno.maxVersion)
            } catch (e: VersionConstraintFailedException) {
                print("$name: ")
                System.out.flush()
                System.err.println("Skipping: ${e.message}")
                return skip("version")
            }
        }

        return false
    }

    // endregion

    // region Fingerprint discovery

    private data class Finder(
        val name: String,
        val annotations: Array<Annotation>,
        val resolve: DexKitBridge.() -> Any?,
    )

    /** Scan the production Kotlin output once per root, without initializing patch files. */
    private fun discover(root: String): Map<String, List<Finder>> {
        val anchor = Fingerprint::class.java
        val location = checkNotNull(anchor.protectionDomain?.codeSource?.location) {
            "Cannot locate compiled fingerprints for $root"
        }
        val output = File(location.toURI())
        val prefix = root.replace('.', '/') + "/"
        fun classNames(paths: Sequence<String>) = paths
            .filter { it.startsWith(prefix) && it.endsWith(".class") && '$' !in it }
            .map { it.removeSuffix(".class").replace('/', '.') }
            .sorted().toList()

        val names = if (output.isDirectory) {
            classNames(output.resolve(prefix).walkTopDown().filter { it.isFile }
                .map { it.relativeTo(output).invariantSeparatorsPath })
        } else {
            JarFile(output).use { jar -> classNames(jar.entries().asSequence().map { it.name }) }
        }
        val packages = sortedMapOf<String, MutableList<Finder>>()
        for (name in names) {
            val cls = Class.forName(name, false, anchor.classLoader)
            if (!Modifier.isPublic(cls.modifiers)) continue
            val entries = when {
                anchor.isAssignableFrom(cls) -> {
                    val instance = cls.fields.singleOrNull { it.name == "INSTANCE" && it.type == cls && it.isStatic }
                        ?: continue
                    listOf(Finder(cls.simpleName, cls.annotations) { (instance.get(null) as Fingerprint)() })
                }
                // Kotlin file facades and multifile facades, including files with @file:JvmName.
                cls.getAnnotation(Metadata::class.java)?.kind in listOf(2, 4) ->
                    cls.declaredMethods.filter { it.isFinderGetter() }.map { getter ->
                        Finder(getter.name.drop(3), getter.annotations) {
                            val value = getter.invoke(null)
                            @Suppress("UNCHECKED_CAST")
                            if (value is Fingerprint) value() else (value as FindFunc)()
                        }
                    }
                else -> continue
            }
            if (entries.isNotEmpty()) packages.getOrPut(cls.packageName) { mutableListOf() }.addAll(entries)
        }
        return packages.mapValues { (_, entries) -> entries.sortedBy { it.name } }
    }

    private fun Method.isFinderGetter(): Boolean {
        if (!Modifier.isPublic(modifiers) || !isStatic || isSynthetic ||
            parameterCount != 0 || !name.startsWith("get")
        ) return false
        if (Fingerprint::class.java.isAssignableFrom(returnType)) return true
        if (returnType != Function1::class.java) return false
        // Only DexKitBridge.() -> T properties are finders. Other files can expose arbitrary callbacks.
        val signature = genericReturnType as? ParameterizedType ?: return false
        return signature.actualTypeArguments.firstOrNull() == DexKitBridge::class.java
    }

    private fun testFingerprints(app: String, group: FingerprintTestReport.Group, finders: List<Finder>) {
        resultGroup = group
        errors.clear()
        try {
            context.setupCurrentThread()
            for (finder in finders) {
                if (!shouldSkip(finder.name, finder.annotations, app)) {
                    runTest(finder.name, finder.annotations, finder.resolve)
                }
            }
        } catch (e: Throwable) {
            group.error = e.stackTraceToString()
            throw e
        } finally {
            ApkContext.jadxResourceReader.remove()
            group.completed = true
        }
        if (errors.isNotEmpty()) throw AssertionError()
    }

    // endregion

    @TestFactory
    fun fingerprintTest(): Iterator<DynamicTest> {
        val app = FingerprintTestReport.appFor(apkPath) ?: return emptyList<DynamicTest>().iterator()
        val report = FingerprintTestReport.forApk(apkPath, appVersion)
        val roots = if (app == "youtube" || app == "music") listOf(app, "shared") else listOf(app)
        return roots.flatMap { root ->
            val packageName = "io.github.nexalloy.morphe.$root"
            val packages = fingerprints.computeIfAbsent(packageName, ::discover)
            check(packages.isNotEmpty()) { "No fingerprints found under $packageName" }
            packages.map { (name, finders) ->
                val group = FingerprintTestReport.Group(name)
                report.groups.add(group)
                val category = name.removePrefix(packageName).removePrefix(".").ifEmpty { root }
                DynamicTest.dynamicTest(category) { testFingerprints(app, group, finders) }
            }
        }.iterator()
    }
}
