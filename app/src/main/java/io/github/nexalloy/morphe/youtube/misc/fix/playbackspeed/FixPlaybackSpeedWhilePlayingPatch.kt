package io.github.nexalloy.morphe.youtube.misc.fix.playbackspeed

import app.morphe.extension.youtube.patches.FixPlaybackSpeedWhilePlayingPatch
import io.github.nexalloy.morphe.youtube.misc.playertype.PlayerTypeHook
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook

internal val fixPlaybackSpeedWhilePlayingPatch = patch {
    dependsOn(PlayerTypeHook)

    // The feed can reapply its initial 1x speed after opening comment replies.
    PlaybackSpeedInFeedsFingerprint.hookMethod(scopedHook(::applyFeedPlaybackSpeed.method) {
        before {
            if (FixPlaybackSpeedWhilePlayingPatch.playbackSpeedChanged(it.args[0] as Float)) it.result = null
        }
    })
}
