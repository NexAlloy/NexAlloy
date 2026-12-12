package io.github.nexalloy

import android.app.Activity
import android.app.ActivityManager
import android.app.Application
import android.content.pm.PackageInfo
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.widget.Toast
import app.morphe.extension.shared.ui.CustomDialog
import de.robv.android.xposed.XposedBridge
import io.github.nexalloy.common.MODULE_BUILD_LABEL
import io.github.nexalloy.common.confirmNightlyDownload
import io.github.nexalloy.common.launchModuleUpdate
import io.github.nexalloy.common.showWithinActivity

internal val PackageInfo.versionCodeCompat: Long
    get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        longVersionCode
    } else {
        @Suppress("DEPRECATION") versionCode.toLong()
    }

internal fun Application.isMainProcess(): Boolean {
    val processName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        Application.getProcessName()
    } else {
        getSystemService(ActivityManager::class.java)?.runningAppProcesses
            ?.firstOrNull { it.pid == Process.myPid() }?.processName
    }
    return processName == packageName
}

internal object PatchRecovery {
    /** Returns whether a recovery dialog is scheduled for this launch. */
    fun schedule(
        app: Application,
        appName: String,
        supportedVersion: String,
        failedPatchNames: List<String>,
    ): Boolean = runCatching {
        if (!app.isMainProcess()) return false

        val packageInfo = app.packageManager.getPackageInfo(app.packageName, 0)
        val preferences = app.getSharedPreferences("nexalloy_patch_recovery", Application.MODE_PRIVATE)
        val noticeKey = "${packageInfo.versionCodeCompat}-${BuildConfig.VERSION_NAME}-${BuildConfig.COMMIT_HASH}-${BuildConfig.BUILD_TYPE}"
        if (preferences.getString("last_shown_notice", null) == noticeKey) return false

        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityResumed(activity: Activity) {
                if (activity.isFinishing || activity.isDestroyed) return
                runCatching {
                    show(activity, appName, packageInfo, supportedVersion, failedPatchNames)
                }.onSuccess {
                    app.unregisterActivityLifecycleCallbacks(this)
                    preferences.edit().putString("last_shown_notice", noticeKey).apply()
                }.onFailure { XposedBridge.log(it) }
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityStarted(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivityStopped(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
        true
    }.onFailure { XposedBridge.log(it) }.getOrDefault(false)

    private fun show(
        activity: Activity,
        appName: String,
        packageInfo: PackageInfo,
        supportedVersion: String,
        failedPatchNames: List<String>,
    ) {
        // This dialog must also work when the patch that loads module resources has failed.
        activity.addModuleAssets()
        val appVersion = activity.getString(
            R.string.patch_recovery_version,
            appName,
            packageInfo.versionName ?: "—",
            packageInfo.versionCodeCompat,
        )
        val moduleVersion = activity.getString(
            R.string.patch_recovery_module_version,
            activity.getString(R.string.app_name),
            MODULE_BUILD_LABEL,
        )
        val explanation = activity.getString(R.string.patch_recovery_message, supportedVersion)
        val message = buildString {
            append("$explanation\n\n$appVersion\n$moduleVersion")
            if (failedPatchNames.isNotEmpty()) {
                append("\n\n")
                appendLine(activity.getString(R.string.patch_recovery_failed_patches))
                append(failedPatchNames.joinToString("\n"))
            }
        }
        CustomDialog.Builder(activity)
            .setTitle(activity.getText(R.string.patch_recovery_title))
            .setMessage(message)
            .setOkButton(activity.getText(R.string.nightly_download_title)) {
                confirmNightlyDownload(activity) { downloadNightly(activity) }
            }
            .setCancelButton(activity.getText(R.string.patch_recovery_later)) {}
            .build()
            .showWithinActivity(activity)
    }

    private fun downloadNightly(activity: Activity) {
        try {
            launchModuleUpdate(activity, betaUpdates = true)
        } catch (error: Exception) {
            XposedBridge.log(error)
            Toast.makeText(activity, R.string.update_open_module_failed, Toast.LENGTH_LONG).show()
        }
    }
}
