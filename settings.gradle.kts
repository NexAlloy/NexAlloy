pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        flatDir {
            dirs("libs")
        }
        google()
        mavenCentral()
        maven(url = "https://api.xposed.info")
        maven(url = "https://jitpack.io") {
            content { includeGroup("io.github.fastfilter.fastfilter_java") }
        }
    }
}

plugins {
    id("com.android.settings") version ("9.4.1")
}

android {
    compileSdk = 37
    minSdk = 27
}

rootProject.name = "NexAlloy"
include(":app")
include(":piko-extension")
include(":stub")
