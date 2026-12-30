plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "io.github.nexalloy.piko.extension"
    enableKotlin = false
    buildTypes {
        release {
            // The app links directly against this extension's exported classes and methods.
            isMinifyEnabled = false
        }
    }
    lint {
        checkReleaseBuilds = false
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

val sharedSources = files(
    "../morphe-patches-library/extension-library/src/main/java",
    "src/compileOnly/java",
)
tasks.withType<JavaCompile>().configureEach {
    // Resolve shared extension types from the same sources as :app. The app owns their classes.
    options.sourcepath = sharedSources
    options.compilerArgs.add("-implicit:none")
    inputs.files(sharedSources).withPathSensitivity(PathSensitivity.RELATIVE)

    exclude {
        it.file.invariantSeparatorsPath.contains("/piko/extensions/shared/library/") &&
            it.name in setOf("Requester.java", "Route.java", "CustomDialog.java", "SheetBottomDialog.java")
    }
    exclude("app/morphe/extension/crimera/legacydownloader/**")
    // Bookmark folders are wired by upstream patches and use the inline downloader.
    exclude("app/morphe/extension/newx/bookmarks/**")

    // FeatureSwitchStore needs InlineActionFilter. Keep the local InlineDownloadButton
    // implementation for builds without the upstream downloader and its Media3 dependency.
    val unsupportedDownloads = setOf(
        "DownloadOptionsFragment",
        "DownloadRemuxer",
        "InlineDownloadButton",
        "Media3GifRemuxer",
        "MediaMerger",
        "MediaPickerDialog",
        "NativeDownloadRouter",
        "NewXDownloadFolders",
        "NewXDownloadTransfer",
        "NewXDownloader",
        "ResolutionChooserDialog",
    )
    exclude {
        it.file.nameWithoutExtension in unsupportedDownloads &&
            it.file.invariantSeparatorsPath.contains("/piko/extensions/newx/src/main/java/app/morphe/extension/newx/misc/")
    }
}

dependencies {
    compileOnly(libs.annotation)
    compileOnly(libs.appcompat)
    compileOnly(kotlin("stdlib"))
}

val pikoClasses = configurations.create("pikoClasses") {
    isCanBeResolved = false
    isCanBeConsumed = true
}
val pikoDex = configurations.create("pikoDex") {
    isCanBeResolved = false
    isCanBeConsumed = true
}

androidComponents {
    onVariants { variant ->
        variant.sources.java?.apply {
            addStaticSourceDirectory("../piko/extensions/shared/library/src/main/java")
            addStaticSourceDirectory("../piko/extensions/newx/src/main/java")
            addStaticSourceDirectory("../piko-patches-library/extension/src/main/java")
        }
    }

    onVariants(selector().withBuildType("release")) {
        val classesJar = tasks.register<Jar>("pikoClassesJar") {
            archiveBaseName.set("piko-extension")
            from(tasks.named<JavaCompile>("compileReleaseJavaWithJavac").flatMap { it.destinationDirectory })
        }
        pikoClasses.outgoing.artifact(classesJar)

        // Like Morphe's syncExtension, export AGP's Release DEX output directly.
        val dexDirectory = layout.buildDirectory.dir("piko-dex")
        val syncDex = tasks.register<Sync>("syncExtensionDex") {
            from(tasks.named("mergeDexRelease")) {
                include("classes*.dex")
            }
            into(dexDirectory)
        }
        pikoDex.outgoing.artifact(dexDirectory) {
            builtBy(syncDex)
        }
    }
}
