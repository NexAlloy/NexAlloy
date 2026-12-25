package io.github.nexalloy.morphe.youtube.misc.fix.likebutton

import app.morphe.extension.youtube.patches.FixLikeButtonPatch
import io.github.nexalloy.hookMethod
import io.github.nexalloy.morphe.youtube.misc.playertype.PlayerTypeHook
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_46_or_greater
import io.github.nexalloy.patch

internal val fixLikeButtonPatch = patch {
    dependsOn(PlayerTypeHook, VersionCheck)

    val getters = buildList {
        add(::nativeAnimationUrl.method)
        if (!is_21_46_or_greater) add(::protoAnimationUrl.method)
    }
    getters.forEach { getter ->
        getter.hookMethod {
            after {
                if (!it.hasThrowable()) it.result = FixLikeButtonPatch.fixThemedLikeAnimations(it.result as String?)
            }
        }
    }
}
