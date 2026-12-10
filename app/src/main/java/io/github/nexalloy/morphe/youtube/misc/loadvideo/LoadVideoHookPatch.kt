/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 */

package io.github.nexalloy.morphe.youtube.misc.loadvideo

import app.morphe.extension.youtube.patches.LoadVideoPatch
import app.morphe.extension.youtube.patches.LoadVideoPatch.InlinePlaybackInterface
import app.morphe.extension.youtube.patches.LoadVideoPatch.PlayerInterface
import io.github.nexalloy.createProxy
import io.github.nexalloy.morphe.youtube.misc.commandrouter.commandRouterHookPatch
import io.github.nexalloy.patch

internal val loadVideoHookPatch = patch(
    description = "Hooks the player so the extension can dismiss it and open videos."
) {
    dependsOn(commandRouterHookPatch)

    val dismissPlayer = ::dismissPlayerMethod.method

    // Add interface and helper methods to allow extension code to call obfuscated methods.
    // Add methods to access obfuscated player methods.
    ::playerControllerConstructor.hookMethod {
        after {
            LoadVideoPatch.initialize(it.thisObject.createProxy { reference ->
                object : PlayerInterface {
                    override fun patch_dismissPlayer() {
                        reference.get()?.let { player -> dismissPlayer(player) }
                    }
                }
            })
        }
    }

    // Once the player is dismissed, a video in the feed below it can start playing
    // and take the place of the video opened next, so the extension blocks it.
    val blockInlinePlayback = BlockInlinePlaybackFingerprint.method
    val unblockInlinePlayback = UnblockInlinePlaybackFingerprint.method
    ::inlinePlaybackConstructor.hookMethod {
        after {
            LoadVideoPatch.initializeInlinePlayback(it.thisObject.createProxy { reference ->
                object : InlinePlaybackInterface {
                    override fun patch_blockInlinePlayback(reason: Int) {
                        reference.get()?.let { controller -> blockInlinePlayback(controller, reason) }
                    }

                    override fun patch_unblockInlinePlayback(reason: Int) {
                        reference.get()?.let { controller -> unblockInlinePlayback(controller, reason) }
                    }
                }
            })
        }
    }

    BackButtonFinishActivityOnNewVideoIntentFingerprint.hookMethod {
        before { it.result = null }
    }
}
