package io.github.nexalloy.morphe.youtube.misc.playertype

import android.annotation.SuppressLint
import android.view.View
import app.morphe.extension.youtube.patches.PlayerTypeHookPatch
import io.github.nexalloy.patch

@SuppressLint("NonUniqueDexKitData")
val PlayerTypeHook = patch(
    description = "Hook to get the current player type and video playback state.",
) {
    PlayerTypeFingerprint.hookMethod {
        before { param ->
            PlayerTypeHookPatch.setPlayerType(param.args[0] as Enum<*>)
        }
    }

    ReelWatchPagerFingerprint.hookMethod {
        val field = ::ReelPlayerViewField.field
        after { param ->
            val thiz = param.thisObject
            val view = field.get(thiz) as View
            PlayerTypeHookPatch.onShortsCreate(view)
        }
    }

    // The overlay gets the state also while the controls were never shown, as after a cold start.
    val field = ::videoStateParameterField.field
    listOf(VideoStateFingerprint, ControlsOverlayControlsStateFingerprint).forEach { fingerprint ->
        fingerprint.hookMethod {
            before { param ->
                PlayerTypeHookPatch.setVideoState(field.get(param.args[0]) as Enum<*>)
            }
        }
    }
}