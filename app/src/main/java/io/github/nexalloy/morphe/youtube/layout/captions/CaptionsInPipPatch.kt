/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3907
 * Additional adaptations from https://github.com/itolkien/morphe-universal-captions
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.layout.captions

import android.view.View
import app.morphe.extension.youtube.patches.captions.CaptionsInPipPatch
import io.github.nexalloy.ScopedHook
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.youtube.misc.playertype.PlayerTypeHook
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_20_29_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_28_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_41_or_greater
import io.github.nexalloy.morphe.youtube.misc.settings.PreferenceScreen
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook

internal val captionsInPipPatch = patch(
    description = "Adds options to show captions in picture-in-picture mode and in the miniplayer."
) {
    dependsOn(VersionCheck, PlayerTypeHook)
    PreferenceScreen.CAPTIONS.addPreferences(SwitchPreference("morphe_captions_in_pip"))
    val overlayName = CaptionsOverlayNameFingerprint.method

    // 20.29+ gives overlays a player state that includes whether picture-in-picture is active.
    // Report it as inactive to the captions overlay.
    if (is_20_29_or_greater) {
        val pipActive = ::overlayPipActive.field
        val scope = ScopedHook()
        for (check in ::overlayStateChecks.dexMethodList) {
            val method = check.toMethod()
            val name = method.declaringClass.getMethod(overlayName.name)
            scope.hookInnerMethod(method, before = {
                if (innerDepth == 0 && pipActive.getBoolean(it.args[0])) {
                    val overlay = name.invoke(it.thisObject) as String
                    // The host constructs a new state immediately before each check.
                    val active = CaptionsInPipPatch.isPipActive(overlay)
                    if (!active) pipActive.setBoolean(it.args[0], false)
                    it.setObjectExtra("hideInPip", CaptionsInPipPatch.hideInPipState(overlay, active))
                }
            }, after = {
                // Keep the native call, but hide captions while the setting is off even if it ignores isPipActive.
                if (!it.hasThrowable() && it.getObjectExtra("hideInPip") == true) it.result = false
            })
        }
        ::overlayStateGates.dexMethodList.forEach { it.hookMethod(scope) }
    }

    // Before 21.41, overlays are also given the player type, which can be picture-in-picture.
    // 21.05+ only uses it depending on a server flag.
    if (!is_21_41_or_greater) {
        val scope = ScopedHook()
        for (check in ::overlayPlayerTypeChecks.dexMethodList) {
            val method = check.toMethod()
            val name = method.declaringClass.getMethod(overlayName.name)
            scope.hookInnerMethod(method, before = {}, after = {
                if (innerDepth == 0 && !it.hasThrowable()) {
                    val type = it.args[0] as Enum<*>
                    val overlay = name.invoke(it.thisObject) as String
                    if (CaptionsInPipPatch.showInPip(overlay, type)) it.result = true
                    if (CaptionsInPipPatch.hideInPip(overlay, type)) it.result = false
                }
            })
        }
        PlayerTypeOverlayVisibilityFingerprint.hookMethod(scope)

        // 21.28+ also uses the player type to remove the captions overlay from the miniplayer.
        if (is_21_28_or_greater) {
            PreferenceScreen.CAPTIONS.addPreferences(SwitchPreference("morphe_captions_in_miniplayer"))
            val gate = PlayerTypeOverlayVisibilityFingerprint.method
            val attach = scopedHook(gate) {
                after {
                    // The overlay view is the second parameter of both methods.
                    val view = outerParam.args[1]
                    if (innerDepth == 0 && !it.hasThrowable() && it.thisObject === outerParam.thisObject &&
                        it.args[0] === outerParam.args[0] && overlayName.declaringClass.isInstance(view)
                    ) {
                        it.result = CaptionsInPipPatch.allowMiniplayerCaptions(view as View, it.result as Boolean)
                    }
                }
            }
            ::overlayAttachMethods.dexMethodList.forEach { it.hookMethod(attach) }
        }
    }

    // The current caption track can be set again when entering or leaving picture-in-picture,
    // which clears the caption on screen until the next one. Only set the track if it changed.
    val current = ::currentCaptionTrack.field
    CaptionTrackEventFingerprint.hookMethod(scopedHook(::setCaptionTrack.method) {
        before {
            if (innerDepth == 0 && it.thisObject === outerParam.thisObject &&
                CaptionsInPipPatch.isCurrentTrack(it.args[0], current.get(it.thisObject))
            ) it.result = null
        }
    })
}
