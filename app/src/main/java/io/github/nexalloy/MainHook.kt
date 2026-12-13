package io.github.nexalloy

import android.app.Application
import app.morphe.extension.shared.Utils
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam
import io.github.nexalloy.common.CHECK_BETA_UPDATES
import io.github.nexalloy.common.UpdateChecker
import io.github.nexalloy.morphe.ResourceFinder
import io.github.nexalloy.morphe.resourceMappings

class MainHook : XposedModule() {
    lateinit var param: PackageReadyParam
    lateinit var app: Application
    var targetPackageName: String? = null

    fun shouldHook(packageName: String): Boolean {
        if (!appPatchesByPackage.containsKey(packageName)) return false
        if (targetPackageName == null) targetPackageName = packageName
        return targetPackageName == packageName
    }

    override fun onModuleLoaded(param: XposedModuleInterface.ModuleLoadedParam) {
        modulePath = moduleApplicationInfo.sourceDir
    }

    override fun onPackageReady(param: PackageReadyParam) {
        if (!param.isFirstPackage) return
        if (param.packageName == "com.twitter.android") {
            installPikoClassLoading(MainHook::class.java.classLoader!!, param.classLoader)
        }
        if (!shouldHook(param.packageName)) return
        this.param = param
        val patchInfo = appPatchesByPackage.getValue(param.packageName)

        val patchesReleaseVersion = if (param.packageName == "com.twitter.android") {
            BuildConfig.PIKO_PATCH_VERSION
        } else {
            BuildConfig.PATCH_VERSION
        }
        Utils::class.java.getDeclaredMethod("getPatchesReleaseVersion").hookMethod {
            before { it.result = patchesReleaseVersion }
        }

        inContext(param) { app ->
            this.app = app
            if (isReVancedPatched(param)) {
                Utils.showToastLong("NexAlloy module does not work with patched app")
                hookAutomaticUpdateCheck()
                return@inContext
            }

            resourceMappings = object : ResourceFinder {
                override operator fun get(type: String, name: String): Int {
                    val id = app.resources.getIdentifier(name, type, param.packageName)
                    if (id == 0) throw Exception("Could not find resource type: $type name: $name")
                    return id
                }
            }

            val supportedVersion = patchInfo.supportedVersion
            val patchResult = runCatching { PatchExecutor(app, param, this).applyPatches(patchInfo) }
                .onFailure { error ->
                    if (supportedVersion == null ||
                        (error !is Exception && error !is LinkageError)
                    ) throw error
                    XposedBridge.log(error)
                }
            val failedPatchNames = patchResult.getOrDefault(emptyList())
            if (supportedVersion != null && (patchResult.isFailure || failedPatchNames.isNotEmpty()) &&
                app.schedulePatchFailureDialog(patchInfo.appName, supportedVersion, failedPatchNames)
            ) {
                return@inContext
            }
            hookAutomaticUpdateCheck()
        }
    }

    private fun hookAutomaticUpdateCheck() {
        if (!modulePath.startsWith("/data/app/")) return
        val prefs = getRemotePreferences("prefs")
        if (!prefs.getBoolean("disable_auto_check_update", false)) {
            UpdateChecker { prefs.getBoolean(CHECK_BETA_UPDATES, false) }.hookNewActivity()
        }
    }

    private fun isReVancedPatched(param: PackageReadyParam): Boolean {
        return runCatching {
            param.classLoader.loadClass("app.morphe.extension.shared.Utils")
        }.isSuccess || runCatching {
            param.classLoader.loadClass("app.morphe.extension.shared.utils.Utils")
        }.isSuccess || runCatching {
            param.classLoader.loadClass("app.revanced.integrations.shared.Utils")
        }.isSuccess || runCatching {
            param.classLoader.loadClass("app.revanced.integrations.shared.utils.Utils")
        }.isSuccess
    }

}

private fun inContext(lpparam: PackageReadyParam, onApplicationCreate: (Application) -> Unit) {
    val appClazz = XposedHelpers.findClass(lpparam.applicationInfo.className, lpparam.classLoader)
    appClazz.getMethod("onCreate").hookMethod {
        before {
            val app = it.thisObject as Application
            Utils.setContext(app)
            onApplicationCreate(app)
        }
    }
}
