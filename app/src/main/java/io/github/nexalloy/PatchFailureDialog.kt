package io.github.nexalloy

import android.app.Activity
import android.app.Application
import android.content.pm.PackageInfo
import android.os.Bundle
import android.widget.Toast
import app.morphe.extension.shared.ui.CustomDialog
import de.robv.android.xposed.XposedBridge
import io.github.nexalloy.common.MODULE_BUILD_LABEL
import io.github.nexalloy.common.confirmNightlyDownload
import io.github.nexalloy.common.launchModuleUpdate
import io.github.nexalloy.common.showWithinActivity

private const val IGNORED_CACHE_KEY = "ignored_cache_key"

/** Returns whether a patch failure dialog is scheduled for this launch. */
internal fun Application.schedulePatchFailureDialog(
    appName: String,
    supportedVersion: RecommendedVersions,
    failedPatchNames: List<String>,
): Boolean = runCatching {
    if (!isMainProcess()) return false

    val packageInfo = packageManager.getPackageInfo(packageName, 0)
    val preferences = getSharedPreferences("nexalloy_patch_failure", Application.MODE_PRIVATE)
    val cacheKey = packageInfo.patchCacheKey
    if (preferences.getString(IGNORED_CACHE_KEY, null) == cacheKey) return false

    registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
        override fun onActivityResumed(activity: Activity) {
            if (activity.isFinishing || activity.isDestroyed) return
            runCatching {
                showPatchFailureDialog(activity, appName, packageInfo, supportedVersion, failedPatchNames) {
                    preferences.edit().putString(IGNORED_CACHE_KEY, cacheKey).apply()
                }
            }.onSuccess {
                unregisterActivityLifecycleCallbacks(this)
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

private fun showPatchFailureDialog(
    activity: Activity,
    appName: String,
    packageInfo: PackageInfo,
    supportedVersion: RecommendedVersions,
    failedPatchNames: List<String>,
    onIgnore: () -> Unit,
) {
    // This dialog must also work when the patch that loads module resources has failed.
    activity.addModuleAssets()
    val appVersion = activity.getString(
        R.string.patch_failure_version,
        appName,
        packageInfo.versionName ?: "—",
        packageInfo.versionCodeCompat,
    )
    val moduleVersion = activity.getString(
        R.string.patch_failure_module_version,
        activity.getString(R.string.app_name),
        MODULE_BUILD_LABEL,
    )
    val explanation = activity.getString(R.string.patch_failure_message, supportedVersion.format(activity))
    val message = buildString {
        append("$explanation\n\n$appVersion\n$moduleVersion")
        if (failedPatchNames.isNotEmpty()) {
            append("\n\n")
            appendLine(activity.getString(R.string.patch_failure_failed_patches))
            append(failedPatchNames.joinToString("\n"))
        }
    }
    CustomDialog.Builder(activity)
        .setTitle(activity.getText(R.string.patch_failure_title))
        .setMessage(message)
        .setOkButton(activity.getText(R.string.nightly_download_title)) {
            confirmNightlyDownload(activity) { downloadNightly(activity) }
        }
        .setCancelButton(activity.getText(R.string.patch_failure_later)) {}
        .setNeutralButton(activity.getText(R.string.patch_failure_ignore)) { onIgnore() }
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
