/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 */

package io.github.nexalloy.morphe.music.video.information

import app.morphe.extension.music.shared.VideoInformation
import io.github.nexalloy.patch

internal val musicVideoInformationPatch = patch(
    description = "Tracks the song shown in the player for its Download button."
) {
    // Read the player response model, not the ID of a menu opened over the player.
    val videoId = ::playerResponseVideoIdMethod.method
    VideoIdFingerprint.hookMethod {
        before {
            val response = it.args[0] ?: return@before
            VideoInformation.setVideoId(videoId.invoke(response) as? String ?: "")
        }
    }
}
