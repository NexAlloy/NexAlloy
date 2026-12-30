package io.github.nexalloy.morphe.youtube.video.quality

import app.morphe.extension.shared.settings.preference.ExplainedListPreference
import app.morphe.extension.youtube.videoplayer.PlayerButton
import app.morphe.extension.youtube.videoplayer.VideoQualityDialogButton
import io.github.nexalloy.morphe.shared.misc.settings.preference.ListPreference
import io.github.nexalloy.morphe.youtube.layout.buttons.overlay.addPlayerOverlayPreferences
import io.github.nexalloy.morphe.youtube.layout.player.buttons.addPlayerBottomButton
import io.github.nexalloy.morphe.youtube.layout.player.buttons.playerOverlayButtonsHook
import io.github.nexalloy.patch

val VideoQualityDialogButtonPatch = patch(
    description = "Adds the option to display video quality dialog button in the video player.",
) {
    dependsOn(
        RememberVideoQuality,
        playerOverlayButtonsHook
    )

    addPlayerOverlayPreferences(
        ListPreference(
            key = "morphe_video_quality_button",
            titleKey = "morphe_video_quality_dialog_button_title",
            tag = ExplainedListPreference::class.java
        )
    )
    addPlayerBottomButton(PlayerButton.VIDEO_QUALITY, VideoQualityDialogButton::initializeButton)
}
