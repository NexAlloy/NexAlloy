@file:OptIn(DexKitExperimentalApi::class)

package io.github.nexalloy

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Application
import android.content.Context.MODE_PRIVATE
import android.content.SharedPreferences
import android.os.Build
import android.os.Bundle
import android.webkit.WebView
import app.morphe.extension.shared.Logger
import app.morphe.extension.shared.ResourceUtils
import app.morphe.extension.shared.Utils
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedInterface.Hooker
import io.github.libxposed.api.XposedModuleInterface
import io.github.nexalloy.BuildConfig.DEBUG
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.FingerprintMatchCache
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer
import org.luckypray.dexkit.DexKitBridge
import org.luckypray.dexkit.DexKitCacheBridge
import org.luckypray.dexkit.annotations.DexKitExperimentalApi
import org.luckypray.dexkit.result.ClassData
import org.luckypray.dexkit.result.FieldData
import org.luckypray.dexkit.result.MethodData
import org.luckypray.dexkit.wrap.DexClass
import org.luckypray.dexkit.wrap.DexField
import org.luckypray.dexkit.wrap.DexMethod
import java.lang.reflect.Constructor
import java.lang.reflect.Field
import java.lang.reflect.Member
import java.lang.reflect.Method
import kotlin.reflect.KProperty0
import kotlin.system.measureTimeMillis

typealias FindFunc = DexKitBridge.() -> Any
typealias FindClassFunc = DexKitBridge.() -> ClassData
typealias FindMethodFunc = DexKitBridge.() -> MethodData
typealias FindMethodListFunc = DexKitBridge.() -> List<MethodData>
typealias FindFieldFunc = DexKitBridge.() -> FieldData
typealias FindFieldListFunc = DexKitBridge.() -> List<FieldData>

fun patch(
    name: String = "",
    description: String = "",
    use: Boolean = true,
    legacyNames: List<String> = emptyList(),
    func: PatchExecutor.() -> Unit
) =
    Patch(name, description, use, legacyNames, func)

class Patch(
    val name: String,
    val description: String,
    val use: Boolean,
    val legacyNames: List<String> = emptyList(),
    val run: PatchExecutor.() -> Unit
)

internal fun SharedPreferences?.readPatchEnabled(patch: Patch): Boolean {
    if (this == null) return patch.use
    if (contains(patch.name)) return getBoolean(patch.name, patch.use)
    patch.legacyNames.firstOrNull { contains(it) }?.let { return getBoolean(it, patch.use) }
    return patch.use
}

abstract class IHook(val xposed: XposedInterface) : XposedInterface by xposed {
    abstract val classLoader: ClassLoader

    fun DexMethod.hookMethod(callback: XC_MethodHook) {
        toMember().hookMethod(callback)
    }

    fun DexMethod.hookMethod(block: HookDsl<IHookCallback>.() -> Unit) {
        toMember().hookMethod(block)
    }

    fun DexClass.toClass() = getInstance(classLoader)
    fun DexMethod.toMethod(): Method {
        var clz = classLoader.loadClass(className)
        do {
            return XposedHelpers.findMethodExactIfExists(clz, name, *paramTypeNames.toTypedArray())
                ?: continue
        } while (clz.superclass.also { clz = it } != null)
        throw NoSuchMethodException("Method $this not found")
    }

    fun DexMethod.toConstructor(): Constructor<*> {
        var clz = classLoader.loadClass(className)
        do {
            return XposedHelpers.findConstructorExactIfExists(clz, *paramTypeNames.toTypedArray())
                ?: continue
        } while (clz.superclass.also { clz = it } != null)
        throw NoSuchMethodException("Method $this not found")
    }

    fun DexMethod.toMember(): Member {
        return when {
            isMethod -> toMethod()
            isConstructor -> toConstructor()
            else -> throw NotImplementedError()
        }
    }

    fun DexField.toField() = getFieldInstance(classLoader)

    override fun getApiVersion(): Int = xposed.apiVersion
}

@Suppress("UNCHECKED_CAST")
class SharedPrefCache(app: Application) : DexKitCacheBridge.Cache {
    val pref = app.getSharedPreferences("xpmorphe", MODE_PRIVATE)!!
    private val map = mutableMapOf<String, String>().apply {
        putAll(pref.all as Map<String, String>)
    }

    override fun clearAll() {
        map.clear()
    }

    override fun getString(key: String, default: String?): String? = map.getOrDefault(key, default)

    override fun getAllKeys(): Collection<String> = map.keys

    override fun getStringList(
        key: String, default: List<String>?
    ): List<String>? =
        map.getOrDefault(key, null)?.takeIf(String::isNotBlank)?.split('|') ?: default

    override fun putString(key: String, value: String) {
        map.put(key, value)
    }

    override fun putStringList(key: String, value: List<String>) {
        map.put(key, value.joinToString("|"))
    }

    override fun remove(key: String) {
        map.remove(key)
    }

    fun saveCache() {
        val edit = pref.edit()
        edit.clear()
        map.forEach { (k, v) ->
            edit.putString(k, v)
        }
        edit.commit()
    }
}

class FingerprintNotFoundException(
    key: String, cause: Throwable?
) : Exception(
    "Fingerprint $key not found" + (cause?.let { ": ${it.javaClass.simpleName}: ${it.message}" } ?: ""),
    cause,
)

/** Store a finder's entire result under the same APK and module ID as DexKit members. */
internal fun <T : Any> DexKitCacheBridge.Cache.getOrResolve(
    dexkit: DexKitCacheBridge.RecyclableBridge,
    finder: KProperty0<DexKitBridge.() -> T>,
    serializer: KSerializer<T>,
): T = synchronized(this) {
    val key = "result:${finder.name}"
    getString(key, null)?.let { return Json.decodeFromString(serializer, it) }
    dexkit.withBridge(finder.get()).also { putString(key, Json.encodeToString(serializer, it)) }
}

class DependedHookFailedException(
    subHookName: String, exception: Throwable
) : Exception("Depended hook $subHookName failed.", exception)

@SuppressLint("CommitPrefEdits")
class PatchExecutor(
    val appContext: Application,
    val lpparam: XposedModuleInterface.PackageReadyParam,
    xposed: XposedInterface
) : IHook(xposed) {
    override val classLoader = lpparam.classLoader

    /**
     * @see io.github.nexalloy.activity.readSettingsState
     * */
    private val patchPreferences = xposed.getRemotePreferences(lpparam.packageName)

    private lateinit var patches: Array<Patch>
    private val appliedPatches = mutableSetOf<Patch>()
    private val failedPatches = mutableListOf<Patch>()
    private var initializationProgress: InitializationProgress? = null

    // cache
    private var cache = SharedPrefCache(appContext)
    private val dexSource: DexSource = dexSourceByPackage[lpparam.packageName] ?: DexSource.APK_PATH

    init {
        System.loadLibrary("dexkit")
        DexKitCacheBridge.init(cache)
    }

    private fun openDexKit() = when (dexSource) {
        DexSource.CLASS_LOADER -> DexKitCacheBridge.create(lpparam.packageName, classLoader)
        DexSource.APK_PATH -> DexKitCacheBridge.create("", lpparam.applicationInfo.sourceDir)
        DexSource.APK_WITH_SPLITS ->
            if (lpparam.applicationInfo.splitSourceDirs.isNullOrEmpty()) {
                DexKitCacheBridge.create("", lpparam.applicationInfo.sourceDir)
            } else {
                // The default class loader already holds base.apk + installed (non-isolated) splits.
                DexKitCacheBridge.create(lpparam.packageName, classLoader)
            }
    }

    private var dexkit = openDexKit()
    private var showFailureToast = true

    fun applyPatches(patchInfo: AppPatchInfo): List<String> {
        patches = patchInfo.patches.filter(::isPatchEnabled).toTypedArray()
        showFailureToast = patchInfo.supportedVersion == null
        if (dexSource == DexSource.CLASS_LOADER) {
            runCatching { dexkit.close() }
            dexGate = KatanaDexGate(this).also { it.start() }
            return emptyList()
        }
        val t = measureTimeMillis {
            try {
                loadCacheIfValid()
                XposedBridge.log("NexAlloy version: ${BuildConfig.BUILD_TYPE} ${BuildConfig.VERSION_NAME} ${BuildConfig.COMMIT_HASH}")
                XposedBridge.log("${lpparam.applicationInfo.packageName} version: ${getAppVersion()}")

                executePatches()
                finalizePatching(showFailureToast)
                logDebugInfo()
            } finally {
                try {
                    dexkit.close()
                } finally {
                    FingerprintMatchCache.shared.clearClosedBridges()
                    initializationProgress?.close()
                    initializationProgress = null
                }
            }
        }
        Logger.printDebug { "${lpparam.packageName} handleLoadPackage: ${t}ms" }
        return failedPatches.map { it.name }
    }

    private var dexGate: KatanaDexGate? = null
    private var cacheChecked = false

    fun isPatchEnabled(patch: Patch): Boolean =
        patchPreferences.readPatchEnabled(patch)

    internal val enabledPatchCount: Int
        get() = patches.size

    internal val outstandingPatchCount: Int
        get() = enabledPatchCount - appliedPatches.size

    internal fun runDeferredAttempt(finalAttempt: Boolean, probe: () -> Boolean): Boolean {
        if (!finalAttempt && !runCatching { probe() }.getOrDefault(false)) {
            Logger.printDebug { "${lpparam.packageName}: dex not ready yet, will retry" }
            return false
        }
        val bridge = runCatching { openDexKit() }.getOrElse { err ->
            XposedBridge.log(err)
            return false
        }
        try {
            dexkit = bridge
            if (!cacheChecked) {
                loadCacheIfValid()
                XposedBridge.log("NexAlloy version: ${BuildConfig.BUILD_TYPE} ${BuildConfig.VERSION_NAME} ${BuildConfig.COMMIT_HASH}")
                XposedBridge.log("${lpparam.applicationInfo.packageName} version: ${getAppVersion()}")
                cacheChecked = true
            }
            failedPatches.clear()
            val t = measureTimeMillis { executePatches() }
            Logger.printDebug {
                "${lpparam.packageName} attempt: ${t}ms applied=${appliedPatches.size}/$enabledPatchCount"
            }
            val done = outstandingPatchCount <= 0 && failedPatches.isEmpty()
            if (done || finalAttempt) {
                finalizePatching(showFailureToast)
                logDebugInfo()
            }
            return done
        } finally {
            runCatching { bridge.close() }
            FingerprintMatchCache.shared.clearClosedBridges()
        }
    }
    @Suppress("UNCHECKED_CAST")
    private fun loadCacheIfValid() {
        // cache by host update time + module version
        // also no cache if is DEBUG
        val packageInfo = appContext.packageManager.getPackageInfo(appContext.packageName, 0)

        val id = packageInfo.patchCacheKey
        val cachedId = cache.getString("id", null)
        val isCached = cachedId.equals(id) && !DEBUG

        Logger.printInfo { "cache ID : $id" }
        Logger.printInfo { "cached ID: ${cachedId ?: ""}" }
        Logger.printInfo { "Using cached keys: $isCached" }

        if (!isCached) {
            cache.clearAll()
            cache.putString("id", id)
            if (lpparam.packageName == YOUTUBE_PACKAGE_NAME && appContext.isMainProcess()) {
                initializationProgress = runCatching {
                    InitializationProgress.start(appContext, patches.size)
                }.onFailure { XposedBridge.log(it) }.getOrNull()
            }
            if (initializationProgress == null) {
                Utils.showToastLong("NexAlloy is initializing, please wait...")
            }
        }
    }

    private fun executePatches() {
        initializationProgress?.update(0)
        patches.forEachIndexed { index, hook ->
            if (!appliedPatches.contains(hook)) {
                runCatching { runPatch(hook) }.onFailure { err ->
                    XposedBridge.log(err)
                    // Also to logcat: the framework's own log is often switched off.
                    Logger.printInfo({ "Patch failed: ${hook.name}" }, err as? Exception ?: Exception(err))
                    failedPatches.add(hook)
                }.onSuccess {
                    appliedPatches.add(hook)
                }
            }
            initializationProgress?.update(index + 1)
        }
    }

    private fun runPatch(hook: Patch) {
        // Match settings: internal dependencies keep the enclosing patch's label visible.
        if (hook.name.isBlank() || hook.name.startsWith("<")) {
            hook.run(this)
            return
        }
        val previousName = initializationProgress?.setPatchName(hook.name)
        try {
            hook.run(this)
        } finally {
            initializationProgress?.setPatchName(previousName)
        }
    }

    private fun finalizePatching(showFailureToast: Boolean) {
        cache.saveCache()
        val success = failedPatches.isEmpty()
        Logger.printInfo {
            "${lpparam.packageName} patches: ${appliedPatches.size} applied, failed: ${failedPatches.map { it.name }}"
        }
        if (!success) {
            XposedBridge.log("${lpparam.applicationInfo.packageName} version: ${getAppVersion()}")
            val patchNames = failedPatches.joinToString { it.name }
            XposedBridge.log("Error while applying patches: $patchNames")
            if (showFailureToast) {
                Utils.showToastLong("Error while apply following patches:\n$patchNames")
            }
        }
    }

    private fun logDebugInfo() {
        val success = failedPatches.isEmpty()
        if (DEBUG) {
            XposedBridge.log("${lpparam.applicationInfo.packageName} version: ${getAppVersion()}")
            if (success) {
                Utils.showToastLong("apply patches success")
            }
        }
    }

    private fun getAppVersion(): String {
        val packageInfo = appContext.packageManager.getPackageInfo(appContext.packageName, 0)
        return "${packageInfo.versionName} (${packageInfo.versionCodeCompat})"
    }

    fun dependsOn(vararg patches: Patch) {
        patches.forEach { hook ->
            if (appliedPatches.contains(hook)) return@forEach
            runCatching { runPatch(hook) }.onFailure { err ->
                throw DependedHookFailedException(hook.name, err)
            }.onSuccess {
                appliedPatches.add(hook)
            }
        }
    }

    val KProperty0<FindMethodFunc>.dexMethod
        get() = getDexMethod(this.name, this.get())

    val KProperty0<FindMethodFunc>.method
        get() = dexMethod.toMethod()

    @get:JvmName("getFingerprintPropertyMethod")
    val KProperty0<Fingerprint>.method: Method
        get() {
            val fingerprint = get()
            return getDexMethod(name) { fingerprint() }.toMethod()
        }

    val KProperty0<FindMethodFunc>.constructor
        get() = dexMethod.toConstructor()

    val KProperty0<FindMethodFunc>.member
        get() = dexMethod.toMember()

    val KProperty0<FindMethodFunc>.memberOrNull
        get() = runCatching { this.member }.getOrNull()

    fun KProperty0<FindMethodFunc>.hookMethod(block: HookDsl<IHookCallback>.() -> Unit) {
        dexMethod.hookMethod(block)
    }

    fun KProperty0<FindMethodFunc>.hookMethod(callback: XC_MethodHook) {
        dexMethod.hookMethod(callback)
    }

    val KProperty0<FindMethodListFunc>.dexMethodList
        get() = getDexMethods(this.name, this.get())

    internal inline val <reified T : Any> KProperty0<DexKitBridge.() -> T>.result: T
        get() = cache.getOrResolve(dexkit, this, serializer())

    val KProperty0<FindFieldFunc>.dexField
        get() = getDexField(this.name, this.get())

    val KProperty0<FindFieldFunc>.field
        get() = dexField.toField()

    val KProperty0<FindFieldListFunc>.fieldList: List<Field>
        get() = dexkit.getFieldsDirect(this.name, wrapFindList(this.name, this.get()) { it.descriptor })
            .map { it.toField() }

    val KProperty0<FindFieldFunc>.declaredClass
        get() = classLoader.loadClass(dexField.declaredClassName)

    val KProperty0<FindFieldFunc>.type
        get() = classLoader.loadClass(dexField.className)

    val KProperty0<FindClassFunc>.dexClass
        get() = getDexClass(this.name, this.get())

    val KProperty0<FindClassFunc>.clazz
        get() = dexClass.toClass()

    // Fingerprint object extensions

    private val Fingerprint.cacheKey
        get() = this::class.simpleName ?: error("Anonymous Fingerprint has no cache key")

    fun Fingerprint.hookMethod(block: HookDsl<IHookCallback>.() -> Unit) {
        dexMethod.hookMethod(block)
    }

    fun Fingerprint.hookMethod(callback: XC_MethodHook) {
        dexMethod.hookMethod(callback)
    }

    val Fingerprint.dexMethod get() = getDexMethod(cacheKey) { this@dexMethod() }

    val Fingerprint.member get() = dexMethod.toMember()

    val Fingerprint.memberOrNull get() = runCatching { this.member }.getOrNull()

    val Fingerprint.method get() = dexMethod.toMethod()

    val Fingerprint.declaredClass get() = classLoader.loadClass(dexMethod.declaredClassName)

    val Fingerprint.constructor get() = dexMethod.toConstructor()

    private inline fun <reified T : Any> wrapFind(
        key: String,
        crossinline funcFunc: DexKitBridge.() -> T,
        crossinline onError: (Throwable) -> Unit = {},
        crossinline serializer: (T) -> String
    ): DexKitBridge.() -> T? {
        return {
            try {
                funcFunc().also { Logger.printInfo { "$key Matches: ${serializer(it)}" } }
            } catch (e: Exception) {
                Logger.printInfo({ "Fingerprint $key Not Found" }, e)
                onError(e)
                null
            }
        }
    }

    private inline fun <reified T : Any> wrapFindList(
        key: String,
        crossinline funcFunc: DexKitBridge.() -> List<T>,
        crossinline serializer: (T) -> String
    ): DexKitBridge.() -> List<T> {
        return {
            try {
                funcFunc().also {
                    Logger.printInfo { "$key Matches: ${it.joinToString { serializer(it) }}" }
                }
            } catch (e: Exception) {
                Logger.printInfo({ "Fingerprint $key Not Found" }, e)
                emptyList()
            }
        }
    }

    private inline fun getDexClass(
        key: String, crossinline findFunc: DexKitBridge.() -> ClassData
    ): DexClass {
        var failure: Throwable? = null
        return dexkit.getClassDirectOrNull(key, wrapFind(key, findFunc, { failure = it }) { it.descriptor })
            ?: throw FingerprintNotFoundException(key, failure)
    }

    private inline fun getDexMethod(
        key: String, crossinline findFunc: DexKitBridge.() -> MethodData
    ): DexMethod {
        var failure: Throwable? = null
        return dexkit.getMethodDirectOrNull(key, wrapFind(key, findFunc, { failure = it }) { it.descriptor })
            ?: throw FingerprintNotFoundException(key, failure)
    }

    private inline fun getDexField(
        key: String, crossinline findFunc: DexKitBridge.() -> FieldData
    ): DexField {
        var failure: Throwable? = null
        return dexkit.getFieldDirectOrNull(key, wrapFind(key, findFunc, { failure = it }) { it.descriptor })
            ?: throw FingerprintNotFoundException(key, failure)
    }

    private inline fun getDexMethods(
        key: String, crossinline findFunc: DexKitBridge.() -> List<MethodData>
    ): List<DexMethod> = dexkit.getMethodsDirectOrEmpty(
        key, wrapFindList(key, findFunc) { it.descriptor })
}

val ExtensionResourceHook = patch {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
        // WebView and configuration changes replace AssetManagers, dropping manually added paths.
        // Add module assets before the replacement becomes visible to background threads.
        val hostResourcePath = appContext.applicationInfo.sourceDir
        XposedHelpers.findMethodExact(
            "android.app.ResourcesManager",
            classLoader,
            "createAssetManager",
            "android.content.res.ResourcesKey"
        ).hookMethod {
            after { param ->
                if (param.args[0].getObjectField("mResDir") != hostResourcePath) return@after
                param.result?.callMethod("addAssetPath", modulePath)
            }
        }
    }

    appContext.addModuleAssets()
    // Morphe creates a separate configuration context for an explicit language.
    Utils.getContext().takeIf { it !== appContext }?.addModuleAssets()
    ResourceUtils.fallbackPackageName = BuildConfig.APPLICATION_ID

    appContext.callMethod(
        "registerActivityLifecycleCallbacks", object : Application.ActivityLifecycleCallbacks {
            var handleWebView: Boolean = false

            override fun onActivityCreated(activity: Activity, bundle: Bundle?) {
                Logger.printDebug { "onActivityCreated $activity" }
                if (!handleWebView) {
                    WebView(activity).destroy()
                    appContext.addModuleAssets()
                    handleWebView = true
                }

                activity.addModuleAssets()
            }

            override fun onActivityDestroyed(activity: Activity) {
                Logger.printDebug { "onActivityDestroyed $activity" }
            }

            override fun onActivityPaused(activity: Activity) {
                Logger.printDebug { "onActivityPaused $activity" }
            }

            override fun onActivityResumed(activity: Activity) {
                Logger.printDebug { "onActivityResumed $activity" }
                activity.addModuleAssets()
            }

            override fun onActivitySaveInstanceState(activity: Activity, bundle: Bundle) {
                Logger.printDebug { "onActivitySaveInstanceState $activity" }
            }

            override fun onActivityStarted(activity: Activity) {
                Logger.printDebug { "onActivityStarted $activity" }
            }

            override fun onActivityStopped(activity: Activity) {
                Logger.printDebug { "onActivityStopped $activity" }
            }
        })
}
