/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/6591
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.misc.translation

import io.github.nexalloy.morphe.shared.misc.settings.preference.ListPreference
import io.github.nexalloy.morphe.youtube.misc.settings.PreferenceScreen
import io.github.nexalloy.patch

/**
 * The translation language, shared by every patch that translates text.
 */
internal val translationLanguageSettingsPatch = patch {
    PreferenceScreen.TRANSLATION.addPreferences(
        ListPreference(
            "morphe_translate_language",
            titleKey = "morphe_translation_language_title",
            entriesKey = "morphe_post_translate_language_entries",
            entryValuesKey = "morphe_post_translate_language_entry_values",
        ),
    )
}
