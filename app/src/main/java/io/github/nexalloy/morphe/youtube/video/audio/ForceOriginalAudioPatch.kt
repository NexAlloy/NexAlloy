package io.github.nexalloy.morphe.youtube.video.audio

import app.morphe.extension.youtube.patches.ForceOriginalAudioPatch
import io.github.nexalloy.morphe.shared.misc.audio.tracks.VIDEO_FORMATS_MAX_FRAME_RATE_FLAG
import io.github.nexalloy.morphe.shared.misc.audio.tracks.forceOriginalAudioPatch
import io.github.nexalloy.morphe.youtube.insertLiteralOverride
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_20_51_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_26_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_45_or_greater
import io.github.nexalloy.morphe.youtube.misc.settings.PreferenceScreen
import io.github.nexalloy.morphe.youtube.shared.YouTubeActivityOnCreateFingerprint
import io.github.nexalloy.morphe.youtube.video.information.VideoInformationPatch

val ForceOriginalAudio = forceOriginalAudioPatch(
    block = {
        dependsOn(
            VersionCheck,
            // The playback speed.
            VideoInformationPatch
        )
    },
    // Localized audio track flag was removed in 21.26+
    fixUseLocalizedAudioTrackFlag = { !is_21_26_or_greater },
    executeBlock = {
        // Disable the feature flag that sets the decoder operating rate for the frame rate of the video
        // (30 fps without it) until playback runs above 1x. The frame rate can be overridden when the app
        // returns from the background, and that limits the available video qualities to 480p.
        // Faster playback of 60 fps videos needs the frame rate, otherwise the decoder drops most frames;
        // once an operating rate has been set, returning to 1x must keep using the frame rate so the
        // player does not lower operating-rate to 30 fps.
        // The flag is overridden where the getter of the frame rate reads it, which the player calls
        // again when the playback speed changes.
        // Removed in 21.45+, where the frame rate is always used.
        if (!is_21_45_or_greater) {
            MainActivityOnStopFingerprint.hookMethod {
                before { ForceOriginalAudioPatch.onAppBackgrounded() }
            }
            if (is_20_51_or_greater) {
                VideoFormatsMaxFrameRateGetterFingerprint.hookMethod {
                    before {
                        // NexAlloy: emulate the flag-off branch without changing the cached flag.
                        if (!ForceOriginalAudioPatch.disableVideoFormatsMaxFrameRate(true)) it.result = 0f
                    }
                }
            } else {
                // The getter reads the flag itself.
                insertLiteralOverride(VIDEO_FORMATS_MAX_FRAME_RATE_FLAG, ForceOriginalAudioPatch::disableVideoFormatsMaxFrameRate)
            }
        }
    },
    forcedServerAdaptiveStreaming = { is_21_26_or_greater },
    mainActivityOnCreateFingerprint = YouTubeActivityOnCreateFingerprint,
    subclassExtensionClassDescriptor = "Lapp/morphe/extension/youtube/patches/ForceOriginalAudioPatch;",
    preferenceScreen = PreferenceScreen.VIDEO,
)
