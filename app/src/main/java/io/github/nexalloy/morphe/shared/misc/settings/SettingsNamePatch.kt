/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/2691
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.shared.misc.settings

import app.morphe.extension.shared.ResourceUtils
import app.morphe.extension.shared.patches.SettingsNamePatch
import app.morphe.extension.shared.settings.preference.SettingsNamePreference
import io.github.nexalloy.PatchExecutor
import io.github.nexalloy.morphe.shared.misc.settings.preference.ListPreference

/**
 * Key of the Morphe entry added to the app settings screen. The entry declares its name in XML,
 * so renaming it is only possible after it is inflated, by looking it up with this key.
 */
internal const val SETTINGS_NAME_PREFERENCE_KEY = "morphe_settings_root"

internal fun customSettingsNamePreference() = ListPreference(
    key = "morphe_settings_name",
    tag = SettingsNamePreference::class.java
)

/** Renames the entry keyed [SETTINGS_NAME_PREFERENCE_KEY] after the app inflates it. */
internal class SettingsNameHook(executor: PatchExecutor) {
    private val getPreferenceScreen = with(executor) { ::getPreferenceScreenMethod.method }
    private val findPreference = with(executor) { PreferenceGroupFindPreferenceFingerprint.method }
    private val setTitle = with(executor) { PreferenceSetTitleFingerprint.method }

    fun apply(fragment: Any, cairo: Boolean = false) {
        // The Cairo layout shows the Morphe name as the category of the entry.
        // Resolve the default entry title from the app because our XML cannot reference its strings.
        val name = SettingsNamePatch.getCustomSettingsName()
            ?: if (cairo) ResourceUtils.getString("settings") else null
        if (name == null) return

        val screen = getPreferenceScreen(fragment) ?: return
        val preference = findPreference(screen, SETTINGS_NAME_PREFERENCE_KEY) ?: return
        setTitle(preference, name)
    }
}
