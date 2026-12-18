package io.github.nexalloy.morphe.youtube.video.playerresponse

import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_20_46_or_greater
import io.github.nexalloy.patch

private val hooks = mutableSetOf<Hook<*>>()

fun addPlayerResponseMethodHook(hook: Hook<*>) {
    hooks += hook
}

// Xposed omits the receiver from the parameter numbers of the patched method.
private const val PARAMETER_VIDEO_ID = 0
private const val PARAMETER_PROTO_BUFFER = 2
private const val PARAMETER_PLAYLIST_ID = 3
private const val PARAMETER_IS_SHORT_AND_OPENING_OR_PLAYING = 12

val PlayerResponseMethodHook = patch {
    dependsOn(VersionCheck)

    val fingerprint = if (is_20_46_or_greater) {
        PlayerParameterBuilderFingerprint
    } else {
        PlayerParameterBuilder2026Fingerprint
    }
    fingerprint.hookMethod {
        before { param ->
            val videoId = param.args[PARAMETER_VIDEO_ID] as String
            var protobuf = param.args[PARAMETER_PROTO_BUFFER] as String
            val playlistId = param.args[PARAMETER_PLAYLIST_ID] as String?
            val isShortAndOpeningOrPlaying =
                param.args[PARAMETER_IS_SHORT_AND_OPENING_OR_PLAYING] as Boolean

            // Upstream prepends instructions. Run the resulting groups in execution order,
            // preserving registration order within each group.
            hooks.filterIsInstance<Hook.ProtoBufferParameterBeforeVideoId>().forEach {
                protobuf = it(protobuf, videoId, isShortAndOpeningOrPlaying)
            }
            hooks.filterIsInstance<Hook.VideoId>().forEach {
                it(videoId, isShortAndOpeningOrPlaying)
            }
            hooks.filterIsInstance<Hook.PlaylistId>().forEach {
                it(playlistId, isShortAndOpeningOrPlaying)
            }
            hooks.filterIsInstance<Hook.ProtoBufferParameter>().forEach {
                protobuf = it(protobuf, videoId, isShortAndOpeningOrPlaying)
            }
            param.args[PARAMETER_PROTO_BUFFER] = protobuf
        }
    }
}

sealed class Hook<T> {
    class PlaylistId(val hook: (String?, Boolean) -> Unit) : Hook<(String?, Boolean) -> Unit>() {
        operator fun invoke(p1: String?, p2: Boolean) = hook(p1, p2)
    }

    class VideoId(val hook: (String, Boolean) -> Unit) : Hook<(String, Boolean) -> Unit>() {
        operator fun invoke(p1: String, p2: Boolean) = hook(p1, p2)
    }

    class ProtoBufferParameter(val hook: (String, String, Boolean) -> String) :
        Hook<(String, String, Boolean) -> String>() {
        operator fun invoke(p1: String, p2: String, p3: Boolean): String = hook(p1, p2, p3)
    }

    class ProtoBufferParameterBeforeVideoId(val hook: (String, String, Boolean) -> String) :
        Hook<(String, String, Boolean) -> String>() {
        operator fun invoke(p1: String, p2: String, p3: Boolean): String = hook(p1, p2, p3)
    }
}
