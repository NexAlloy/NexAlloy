/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/6811
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.video.speed.shorts

import android.app.Activity
import app.morphe.extension.youtube.patches.playback.speed.ShortsSpeedLockPatch
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.youtube.insertLiteralOverride
import io.github.nexalloy.morphe.youtube.misc.engagement.EngagementPanelHook
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_13_or_greater
import io.github.nexalloy.morphe.youtube.shared.YouTubeActivityOnCreateFingerprint
import io.github.nexalloy.morphe.youtube.video.information.VideoInformationPatch
import io.github.nexalloy.morphe.youtube.video.speed.custom.CustomPlaybackSpeed
import io.github.nexalloy.morphe.youtube.video.speed.settingsMenuShortsSpeedGroup
import io.github.nexalloy.patch

internal val shortsSpeedLockPatch = patch(
    description = "Adds an option to hold the side of a Short to play faster, and slide down to keep that speed.",
) {
    dependsOn(VersionCheck, VideoInformationPatch, CustomPlaybackSpeed, EngagementPanelHook)

    settingsMenuShortsSpeedGroup.add(
        SwitchPreference("morphe_shorts_speed_lock", summary = true)
    )

    YouTubeActivityOnCreateFingerprint.hookMethod {
        before { ShortsSpeedLockPatch.initialize(it.thisObject as Activity) }
    }

    // The lock of the app keeps the faster speed if the finger moves down by only 50 pixels
    // while a Short is held, and holding and releasing the Short again does not end it.
    // The setting of this patch adds a lock with a longer slide that a swipe down ends.
    if (is_21_13_or_greater) insertLiteralOverride(45769270L)
}
