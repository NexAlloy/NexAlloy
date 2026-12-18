/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 */

package io.github.nexalloy.morphe.music.video.information

import app.morphe.extension.music.shared.VideoInformation
import io.github.nexalloy.morphe.shared.misc.videoinformation.PlayerControllerSetTimeReferenceFingerprint
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook

private val videoTimeHooks = mutableListOf<(Long) -> Unit>()

internal val musicVideoInformationPatch = patch(
    description = "Hooks video ID, length and playback time for YouTube Music."
) {
    // TODO: Bridge PlaybackController.patch_seekTo and setPlayer when a Music patch needs seeking.
    // TODO: Hook the player constructor for VideoInformation.initialize and onMusicCreateHook
    // when a Music patch needs per-player state. Smart downloads resets its counters on song changes.

    // Hook broadcastCurrentProgress at its position-long parameter. The progress-object
    // constructor it eventually calls has multiple overloads and the long passed there is not
    // the playback position, so resolve the position from this method's own parameter list.
    val parameters = PlayerControllerSetTimeReferenceFingerprint.method.parameterTypes
    val positionIndex = parameters.indices.filter { parameters[it] == Long::class.javaPrimitiveType }[1]
    PlayerControllerSetTimeReferenceFingerprint.hookMethod {
        before {
            val position = it.args[positionIndex] as Long
            // TODO: Call VideoInformation.setVideoTime before callbacks when a patch reads getVideoTime().
            videoTimeHooks.forEach { hook -> hook(position) }
        }
    }

    // NexAlloy: 9.15 can return before reading the ID. Later versions read it more than once.
    val videoLength = ::playerResponseVideoLengthMethod.method
    VideoIdFingerprint.hookMethod(scopedHook(::playerResponseVideoIdGetter.method) {
        after {
            if (it.hasThrowable() || it.thisObject !== outerParam.args[0]) return@after
            if (outerParam.getObjectExtra("musicVideoIdRead") != null) return@after
            outerParam.setObjectExtra("musicVideoIdRead", true)
            VideoInformation.setVideoId(it.result as? String ?: "")
            VideoInformation.setVideoLength(videoLength.invoke(it.thisObject) as Long)
        }
    })
}

/** Hook called ~every 1000ms with current playback position. */
internal fun musicVideoTimeHook(hook: (Long) -> Unit) {
    videoTimeHooks += hook
}

// TODO: Add musicVideoIdHook after setVideoLength when a patch needs the post-update callback.
// Smart downloads already listens for ID changes through VideoInformation.addVideoIdListener.
