package io.github.nexalloy.morphe.shared.misc.settings

import app.morphe.extension.shared.settings.autoexport.AutoExportPreference
import app.morphe.extension.shared.settings.preference.ClearNewSettingsIndicatorPreference
import app.morphe.extension.shared.settings.preference.ImportExportPreference
import app.morphe.extension.shared.settings.preference.SeekBarPreference
import app.morphe.extension.shared.settings.preference.SortedListPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.BasePreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.InputType
import io.github.nexalloy.morphe.shared.misc.settings.preference.ListPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.NonInteractivePreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.TextPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.noTitleUnsortedPreferenceCategory

/** Shared preferences for the settings name, new settings indicator, import and export, and language. */
internal fun morpheSettingsPreferences() = arrayOf<BasePreference>(
    customSettingsNamePreference(),
    noTitleUnsortedPreferenceCategory(
        NonInteractivePreference(
            key = "morphe_settings_new_indicator_days",
            tag = SeekBarPreference::class.java,
            selectable = true
        ),
        NonInteractivePreference(
            key = "morphe_settings_new_indicator_clear",
            tag = ClearNewSettingsIndicatorPreference::class.java,
            selectable = true
        )
    ),
    TextPreference(
        key = null,
        titleKey = "morphe_pref_import_export_title",
        summaryKey = "morphe_pref_import_export_summary",
        inputType = InputType.TEXT_MULTI_LINE,
        tag = ImportExportPreference::class.java,
    ),
    NonInteractivePreference(
        key = "morphe_auto_export",
        summaryKey = null,
        tag = AutoExportPreference::class.java,
        selectable = true
    ),
    ListPreference("morphe_language", tag = SortedListPreference::class.java),
    // TODO Patch update notices need the upstream lifecycle and release channel integration.
    // ListPreference("morphe_patches_update_notice"),
)
