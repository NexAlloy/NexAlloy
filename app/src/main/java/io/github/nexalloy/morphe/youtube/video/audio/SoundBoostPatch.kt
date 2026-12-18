package io.github.nexalloy.morphe.youtube.video.audio

import android.media.AudioTrack
import app.morphe.extension.youtube.patches.SoundBoostPatch
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_51_or_greater
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook


@Suppress("unused")
val soundBoostPatch = patch(
    description = "Adds an option to swipe the volume above the maximum level."
) {
    dependsOn(VersionCheck)
    val sink = if (is_21_51_or_greater) AudioTrackSessionIdFingerprint else AudioTrackSessionIdLegacyFingerprint
    sink.hookMethod(scopedHook(AudioTrack::class.java.getMethod("getAudioSessionId")) {
        after {
            if (!it.hasThrowable()) SoundBoostPatch.onAudioSessionId(it.result as Int)
        }
    })
}
