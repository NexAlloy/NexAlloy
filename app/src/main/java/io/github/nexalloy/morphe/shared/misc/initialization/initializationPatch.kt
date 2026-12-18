/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.shared.misc.initialization

import android.annotation.SuppressLint
import app.morphe.extension.shared.patches.InitializationPatch
import app.morphe.extension.shared.settings.Setting
import app.morphe.extension.shared.settings.SharedYouTubeSettings
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook

@SuppressLint("CommitPrefEdits")
internal fun initializationPatch() = patch(
    description = "Prompts to restart the app on first load of a clean install",
) {
    if (SharedYouTubeSettings.SETTINGS_INITIALIZED.get()) return@patch

    // The app calls SharedPreferences.Editor through its interface. Resolve the concrete
    // editor from the same app context and only intercept the cold config timestamp write.
    val putLong = Setting.preferences.preferences.edit().javaClass.getMethod(
        "putLong", String::class.java, Long::class.javaPrimitiveType
    )
    GlobalConfigGroupFingerprint.hookMethod(scopedHook(putLong) {
        before {
            if (it.args[0] == COLD_STORED_TIMESTAMP) InitializationPatch.onGlobalConfigUpdated()
        }
    })
}
