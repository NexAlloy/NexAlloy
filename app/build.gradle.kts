import com.google.protobuf.gradle.proto
import groovy.json.JsonGenerator
import groovy.xml.MarkupBuilder
import groovy.xml.XmlSlurper
import groovy.xml.slurpersupport.NodeChild
import org.gradle.kotlin.dsl.support.uppercaseFirstChar
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.protobuf)
}

val gitCommitHashProvider = providers.exec {
    commandLine("git", "rev-parse", "--short", "HEAD")
    workingDir = rootProject.rootDir
}.standardOutput.asText!!

val gitCommitDateProvider = providers.exec {
    commandLine("git log -1 --format=%ct".split(" "))
    workingDir = rootProject.rootDir
}.standardOutput.asText!!

android {
    namespace = "io.github.nexalloy"

    defaultConfig {
        applicationId = "io.github.chsbuffer.revancedxposed"
        versionCode = 117
        versionName = "2.0.$versionCode"
        val patchVersion = Properties().apply {
            rootProject.file("morphe-patches/gradle.properties").inputStream().use { load(it) }
        }["version"]
        buildConfigField("String", "PATCH_VERSION", "\"$patchVersion\"")
        val pikoPatchVersion = Properties().apply {
            rootProject.file("piko/gradle.properties").inputStream().use { load(it) }
        }.getProperty("version")
        buildConfigField("String", "PIKO_PATCH_VERSION", "\"$pikoPatchVersion\"")
        buildConfigField("String", "COMMIT_HASH", "\"${gitCommitHashProvider.get().trim()}\"")
        buildConfigField("long", "COMMIT_DATE", "${gitCommitDateProvider.get().trim()}L")
    }
    androidResources {
        additionalParameters += arrayOf("--allow-reserved-package-id", "--package-id", "0x4b")
    }
    packaging.resources {
        excludes.addAll(
            arrayOf(
                "META-INF/**", "**.bin"
            )
        )
    }
    val ksFile = rootProject.file("signing.properties")
    signingConfigs {
        if (ksFile.exists()) {
            create("release") {
                val properties = Properties().apply {
                    ksFile.inputStream().use { load(it) }
                }

                storePassword = properties["KEYSTORE_PASSWORD"] as String
                keyAlias = properties["KEYSTORE_ALIAS"] as String
                keyPassword = properties["KEYSTORE_ALIAS_PASSWORD"] as String
                storeFile = file(properties["KEYSTORE_FILE"] as String)
            }
        }
    }
    buildFeatures {
        buildConfig = true
        compose = true
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro"
            )
            if (ksFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    packaging {
        resources {
            merges += "META-INF/xposed/*"
//            excludes += "**"
        }
    }

    lint {
        checkReleaseBuilds = false
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    sourceSets {
        named("main") {
            val srcDirs = arrayOf(
                "../morphe-patches/extensions/shared/library/src/main/java",
                "../morphe-patches/extensions/shared-youtube/library/src/main/java",
                "../morphe-patches/extensions/youtube/src/main/java",
                "../morphe-patches/extensions/music/src/main/java",
                "../morphe-patches/extensions/reddit/src/main/java",
                "../morphe-patches-library/extension-library/src/main/java",
            )
            java.directories += srcDirs
            kotlin.directories += srcDirs
            res.directories += "../piko/patches/src/main/resources/newx/settings"

            proto {
                srcDirs(
                    "../morphe-patches/extensions/youtube/src/main/proto",
                    "../morphe-patches/extensions/shared-youtube/library/src/main/proto",
                )
            }
        }
    }
}

// Exclude Morphe-specific files that depend on protobuf/innertube/javascriptengine
// which are not available in the Xposed module build context.
tasks.withType<JavaCompile>().configureEach {
    exclude(
        "**/patches/HideRelatedVideosPatch.java",
        "**/patches/playback/quality/PrioritizeVideoQualityPatch.java",
        "**/OAuth2Preference.java",
        "**/SpoofVideoStreamsSignInPreference.java",
        "**/SpoofSignaturePatch.java",
    )
}
kotlin {
    compilerOptions {
        freeCompilerArgs.addAll(
            "-Xno-param-assertions",
            "-Xno-receiver-assertions",
            "-Xno-call-assertions",
            "-Xcontext-parameters"
        )
        jvmTarget = JvmTarget.JVM_17
    }
}
tasks.withType<Test> {
    useJUnitPlatform()
    val nativeLibraries = layout.projectDirectory.dir(
        if (System.getProperty("os.name") == "Linux" &&
            System.getProperty("os.arch") in listOf("aarch64", "arm64")
        ) "src/test/jniLibs/linux-arm64" else "src/test/jniLibs"
    )
    systemProperty("java.library.path", nativeLibraries.asFile.absolutePath)
    inputs.files(fileTree(nativeLibraries)).withPropertyName("dexkitNativeLibraries")
        .withPathSensitivity(PathSensitivity.RELATIVE)
    val fingerprintReport = layout.buildDirectory.file("reports/fingerprints/$name.json")
    systemProperty("fingerprints.report", fingerprintReport.get().asFile.absolutePath)
    // -PfingerprintApp=com.zing.zalo tests that package's APKs only.
    val fingerprintApp = providers.gradleProperty("fingerprintApp").orNull
    fingerprintApp?.let { systemProperty("fingerprints.app", it) }
    inputs.files(fileTree("binaries") { fingerprintApp?.let { include("**/$it*") } })
        .withPropertyName("fingerprintApks")
        .withPathSensitivity(PathSensitivity.RELATIVE)
    outputs.file(fingerprintReport)
}

val pikoClasses = configurations.create("pikoClasses") {
    isCanBeConsumed = false
    isTransitive = false
}
val pikoDex = configurations.create("pikoDex") {
    isCanBeConsumed = false
    isTransitive = false
}

dependencies {
    add(pikoClasses.name, project(path = ":piko-extension", configuration = "pikoClasses"))
    add(pikoDex.name, project(path = ":piko-extension", configuration = "pikoDex"))
    compileOnly(files(pikoClasses))
    testRuntimeOnly(files(pikoClasses))
//    implementation(libs.dexkit)

    // DexKit fork with instruction operand introspection and register flow analysis
    // https://github.com/NexAlloy/DexKit/commit/3677f57ab2b5b88f64c1860b2a19e60ff707ef33
    implementation(":dexkit-android@aar")
    implementation("com.google.flatbuffers:flatbuffers-java:23.5.26") // dexkit dependency
    implementation(libs.annotation)
    implementation(libs.gson)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.fuel)
    implementation(platform(libs.okhttp.bom))
    implementation(libs.okhttp.client)
    implementation(libs.okhttp.coroutines)
    testImplementation(kotlin("test-junit5"))
    testImplementation(libs.junit.jupiter.params)
    testImplementation(libs.jadx.core)
    testImplementation(libs.slf4j.simple)
    debugImplementation(kotlin("reflect"))
    compileOnly(libs.xposed)
    compileOnly(libs.libxposed.api)
    testImplementation(libs.xposed)
    testImplementation(libs.libxposed.api)
    implementation(libs.libxposed.service)
//    implementation(project(":extensions"))
    compileOnly(project(":stub"))
    testRuntimeOnly(project(":stub")) // File facades can expose host types alongside fingerprint getters.
    compileOnly(libs.appcompat)
    implementation(libs.androidx.javascriptengine)
    implementation(libs.protobuf.javalite)
    implementation(libs.collections4)
    implementation("io.github.fastfilter.fastfilter_java:fastfilter:1.0.5")
    implementation(libs.lang3)
    implementation(libs.hiddenapibypass)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
}

protobuf {
    protoc {
        artifact = libs.protobuf.protoc.get().toString()
    }
    generateProtoTasks {
        all().forEach { task ->
            task.builtins {
                create("java") {
                    option("lite")
                }
            }
        }
    }
}

abstract class GenerateStringsTask @Inject constructor(
) : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val inputDirectory: DirectoryProperty

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val pikoInputDirectory: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @get:OutputDirectory
    abstract val assetsDirectory: DirectoryProperty

    private fun writeNode(builder: MarkupBuilder, node: Any?) {
        if (node !is NodeChild) return
        val attributes = node.attributes()
        builder.withGroovyBuilder {
            if (node.children().any()) {
                node.name()(attributes) {
                    node.children().forEach {
                        writeNode(builder, it)
                    }
                }
            } else {
                node.name()(attributes, node.text())
            }
        }
    }

    private fun readResources(inputFiles: List<File>): List<NodeChild> = buildList {
        val keys = mutableSetOf<String>()
        for (inputFile in inputFiles) {
            if (!inputFile.exists()) continue
            XmlSlurper().parse(inputFile).children().forEach {
                if (it !is NodeChild) return@forEach
                val key = it.attributes()["name"] as? String ?: return@forEach
                if (keys.add(key)) add(it)
            }
        }
    }

    private fun writeResources(resources: List<NodeChild>, output: File, translationsFile: String? = null) {
        output.parentFile.mkdirs()
        output.writer().use { writer ->
            val builder = MarkupBuilder(writer)
            builder.doubleQuotes = true
            builder.withGroovyBuilder {
                "resources" {
                    resources.forEach { writeNode(builder, it) }
                    if (translationsFile != null) {
                        "string"(mapOf("name" to "morphe_translations_file"), translationsFile)
                    }
                }
            }
        }
    }

    // Same Android string decoding as upstream TranslationsJson.resolve.
    private fun resolveString(text: String): String {
        val result = StringBuilder()
        var quoted = false
        var pendingSpace = false
        var index = 0
        while (index < text.length) {
            val char = text[index++]
            if (!quoted && (char == ' ' || char == '\n' || char == '\t' || char == '\r')) {
                pendingSpace = result.isNotEmpty()
                continue
            }
            if (pendingSpace) {
                result.append(' ')
                pendingSpace = false
            }
            when (char) {
                '"' -> quoted = !quoted
                '\\' -> if (index < text.length) {
                    when (val escaped = text[index++]) {
                        'n' -> result.append('\n')
                        't' -> result.append('\t')
                        'u' -> {
                            result.append(text.substring(index, index + 4).toInt(16).toChar())
                            index += 4
                        }
                        else -> result.append(escaped)
                    }
                }
                else -> result.append(char)
            }
        }
        return result.toString()
    }

    // Subdirectories within each variant that contain resource files.
    private val subDirs = listOf("shared", "shared-youtube", "youtube", "music", "reddit", "sponsorblock")

    // YouTube reads the injected settings labels directly from native preference XML.
    private val nativeSettingsLabels = setOf("morphe_settings_title", "morphe_settings_submenu_title", "piko_newx_settings_title")

    @TaskAction
    fun action() {
        val inputDir = inputDirectory.get().asFile
        val pikoDir = pikoInputDirectory.get().asFile
        fun resourceFiles(variant: String, filename: String): List<File> =
            subDirs.map { File(inputDir, "$variant/$it/$filename") } +
                listOf("shared", "newx").map { File(pikoDir, "$variant/$it/$filename") }
        val outputDir = outputDirectory.get().asFile
        val assetsDir = assetsDirectory.get().asFile
        val defaultNames = readResources(resourceFiles("values", "strings.xml"))
            .mapTo(hashSetOf()) { it.attributes()["name"] as String }

        outputDir.deleteRecursively()
        assetsDir.deleteRecursively()
        assetsDir.mkdirs()

        runCatching {
            // Process each variant directory (values, values-xx-rYY, ...)
            val variants = listOf(inputDir, pikoDir).flatMap { it.listFiles().orEmpty().toList() }
                .filter(File::isDirectory).map(File::getName).toSortedSet()
            variants.forEach { variant ->
                val genResDir = File(outputDir, variant).apply { mkdirs() }

                val stringFiles = resourceFiles(variant, "strings.xml")
                val locale = variant.removePrefix("values-")
                if (variant == "values") {
                    writeResources(readResources(stringFiles), File(genResDir, "strings.xml"), "")
                } else {
                    val strings = readResources(stringFiles)
                    val translations = strings
                        .filter { it.attributes()["name"] in defaultNames }
                        .associate { it.attributes()["name"] as String to resolveString(it.text()) }
                    File(assetsDir, "morphe/strings/$locale.json").apply {
                        parentFile.mkdirs()
                        writeText(JsonGenerator.Options().disableUnicodeEscaping().build().toJson(translations))
                    }
                    writeResources(
                        strings.filter { it.attributes()["name"] in nativeSettingsLabels },
                        File(genResDir, "strings.xml"), locale
                    )
                }

                // Merge arrays.xml from all subdirectories
                val arrayFiles = subDirs.map { File(inputDir, "$variant/$it/arrays.xml") }
                if (arrayFiles.any { it.exists() }) {
                    writeResources(readResources(arrayFiles), File(genResDir, "arrays.xml"))
                }
            }
        }.onFailure {
            System.err.println(it)
            throw it
        }
    }
}

abstract class CopyResourcesTask @Inject constructor() : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val inputDirectory: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun action() {
        val baseDir = inputDirectory.get().asFile
        val outputDir = outputDirectory.get().asFile
        outputDir.deleteRecursively()

        val resourcePaths = mapOf(
            "change-header/drawable" to null,
            "channelsearch/drawable" to null,
            "qualitybutton/drawable" to null,
            "settings/drawable" to null,
            "settings/menu" to null,
            "settings/layout" to listOf("morphe_settings_with_toolbar.xml"),
            "sponsorblock/drawable" to null,
            "sponsorblock/layout" to listOf("morphe_sb_skip_sponsor_button.xml"),
            "swipecontrols/drawable" to null,
            "copyvideolinkbutton/drawable" to null,
            "downloads/drawable" to null,
            "dearrowbutton/drawable" to null,
            "speedbutton/drawable" to null,
            "navigationbar/drawable" to null,
            "transcriptsearch/drawable" to null,
            "unwatchedvideos/drawable" to null,
            "speed/drawable" to null,
        )

        // Android resource file names cannot contain dots or hyphens. ResourceUtils falls back
        // to the sanitized name when loading resources from the Xposed module package.
        val spoofRawDir = File(baseDir, "spoof/raw")
        val rawOutputDir = File(outputDir, "raw").apply { mkdirs() }
        for (source in spoofRawDir.listFiles().orEmpty()) {
            if (!source.isFile) continue
            val name = source.nameWithoutExtension.replace('-', '_').replace('.', '_')
            val extension = source.extension.takeIf { it.isNotEmpty() }?.let { ".$it" }.orEmpty()
            source.copyTo(File(rawOutputDir, name + extension), overwrite = true)
        }

        for ((resourcePath, excludes) in resourcePaths) {
            val dir = resourcePath.substringAfter('/')
            val sourceDir = File(baseDir, resourcePath)
            val targetDir = File(outputDir, dir)
            sourceDir.listFiles()?.forEach { file ->
                if (excludes == null || !excludes.contains(file.name)) {
                    file.copyTo(File(targetDir, file.name), overwrite = true)
                }
            }
        }
    }
}

@CacheableTask
abstract class SyncPikoAssets : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val dex: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val assetsDirectory: DirectoryProperty

    @get:Inject
    abstract val fileSystem: FileSystemOperations

    @TaskAction
    fun syncAssets() {
        fileSystem.sync {
            from(dex) { into("piko") }
            into(assetsDirectory)
        }
    }
}

androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        variant.packaging.resources.excludes.add("kotlin/**")
    }

    onVariants { variant ->
        val variantName = variant.name.uppercaseFirstChar()
        val pikoAssets = tasks.register<SyncPikoAssets>("syncPikoAssets$variantName") {
            dex.from(pikoDex)
        }
        variant.sources.assets?.addGeneratedSourceDirectory(pikoAssets, SyncPikoAssets::assetsDirectory)

        val strTask = project.tasks.register<GenerateStringsTask>("generateStrings$variantName") {
            inputDirectory.set(project.file("../morphe-patches/patches/src/main/resources/addresources"))
            pikoInputDirectory.set(project.file("../piko/patches/src/main/resources/addresources"))
        }
        variant.sources.res?.addGeneratedSourceDirectory(
            strTask, GenerateStringsTask::outputDirectory
        )
        variant.sources.assets?.addGeneratedSourceDirectory(
            strTask, GenerateStringsTask::assetsDirectory
        )

        val resTask = project.tasks.register<CopyResourcesTask>("copyResources$variantName") {
            inputDirectory.set(project.file("../morphe-patches/patches/src/main/resources"))
        }
        variant.sources.res?.addGeneratedSourceDirectory(
            resTask, CopyResourcesTask::outputDirectory
        )
    }
}
