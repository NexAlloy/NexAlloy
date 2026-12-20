package io.github.nexalloy.morphe.youtube.layout.captions

import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.youtube.misc.settings.PreferenceScreen
import io.github.nexalloy.patch

// Turning off Morphe captions disables all caption settings, without changing their saved values.
internal const val CAPTIONS_ENABLED = "morphe_captions_enabled"

internal val captionsPatch = patch {
    PreferenceScreen.CAPTIONS.addPreferences(
        SwitchPreference(CAPTIONS_ENABLED, summary = true)
    )
}
