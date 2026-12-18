package io.github.nexalloy.morphe.youtube.video.quality

import app.morphe.extension.shared.settings.preference.NoTitlePreferenceCategory
import io.github.nexalloy.morphe.shared.misc.settings.preference.BasePreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceCategory
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceScreenPreference
import io.github.nexalloy.morphe.youtube.insertLiteralOverride
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_20_40_or_greater
import io.github.nexalloy.morphe.youtube.misc.settings.PreferenceScreen
import io.github.nexalloy.patch

/**
 * Video quality settings. Used to organize all speed related settings together.
 */
internal val settingsMenuVideoQualityGroup = mutableSetOf<BasePreference>()

val VideoQuality = patch(
    name = "Video quality",
    description = "Adds options to set default video qualities and always use the advanced video quality menu."
) {
    dependsOn(
        RememberVideoQuality,
        hidePremiumVideoQualityPatch,
        AdvancedVideoQualityMenu,
        // TODO Filter adaptive formats before YouTube builds its stream models.
        // prioritizeVideoQualityPatch,
        // SwitchPreference("morphe_prioritize_video_quality", summary = true)
        VideoQualityDialogButtonPatch,
        VersionCheck
    )

    PreferenceScreen.VIDEO_QUALITY.addPreferences(
        // Keep the preferences organized together.
        PreferenceCategory(
            titleKey = null,
            sorting = PreferenceScreenPreference.Sorting.UNSORTED,
            tag = NoTitlePreferenceCategory::class.java,
            preferences = settingsMenuVideoQualityGroup
        )
    )

    if (is_20_40_or_greater) {
        // Keep the player menu whose quality item is known to open the advanced quality menu.
        insertLiteralOverride(45712556)
    }
}