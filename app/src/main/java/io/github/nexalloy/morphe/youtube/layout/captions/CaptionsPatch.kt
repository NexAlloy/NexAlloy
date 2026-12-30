package io.github.nexalloy.morphe.youtube.layout.captions

import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.youtube.misc.settings.PreferenceScreen
import io.github.nexalloy.patch

// Turning off Morphe captions disables all caption settings, without changing their saved values.
internal const val CAPTIONS_ENABLED = "morphe_captions_enabled"

internal val captionsPatch = patch {
    // TODO: Restore the upstream help when known languages, bilingual and community captions,
    // stable blocks, caption appearance and publisher formatting are supported.
    // val infoSections = linkedSetOf("automatic_visibility", "languages")
    // if (is_21_15_or_greater) infoSections += listOf("bilingual", "stable")
    // if (is_21_10_or_greater) infoSections += listOf("appearance", "publisher")
    // if (is_21_15_or_greater) {
    //     infoSections += "community"
    // }
    // infoSections += "export"
    // infoSections += listOf("playback", "limitations")

    PreferenceScreen.CAPTIONS.addPreferences(
        // screenInfoPreferenceCategory(
        //     key = "morphe_captions_about",
        //     preferences = infoSections.mapTo(linkedSetOf()) { section ->
        //         NonInteractivePreference(
        //             "morphe_captions_about_$section",
        //             titleKey = "morphe_captions_about_${section}_title",
        //         )
        //     },
        // ),
        SwitchPreference(CAPTIONS_ENABLED, summary = true)
    )
}
