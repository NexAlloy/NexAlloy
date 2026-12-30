/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3907
 * Additional adaptations from https://github.com/itolkien/morphe-universal-captions
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.layout.captions

import app.morphe.extension.youtube.patches.captions.CaptionsInPipPatch
import io.github.nexalloy.ScopedHook
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceCategory
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceScreenPreference.Sorting
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.youtube.misc.playertype.PlayerTypeHook
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_20_29_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_15_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_41_or_greater
import io.github.nexalloy.morphe.youtube.misc.settings.PreferenceScreen
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook

internal val captionsInPipPatch = patch(
    description = "Adds options to show captions in picture-in-picture mode and in the miniplayer, " +
            "and to hide captions while dragging the fullscreen player."
) {
    dependsOn(captionsPatch, VersionCheck, PlayerTypeHook)
    PreferenceScreen.CAPTIONS.addPreferences(
        PreferenceCategory(
            key = "morphe_captions_presentation",
            dependency = CAPTIONS_ENABLED,
            sorting = Sorting.UNSORTED,
            preferences = buildSet {
                // TODO: Hook caption viewport and native formatting before exposing publisher style overrides.
                // NonInteractivePreference(
                //     "morphe_caption_appearance_editor",
                //     tag = CaptionAppearancePreference::class.java,
                //     selectable = true,
                // ),
                // TODO: Stable blocks require the native line measurement and reflow hooks.
                // if (is_21_15_or_greater) add(SwitchPreference("morphe_stable_caption_blocks", summary = true))
                add(SwitchPreference("morphe_captions_in_pip"))
                add(SwitchPreference("morphe_captions_in_miniplayer"))
                // Older versions always hide captions while dragging, and do not have community captions.
                if (is_21_15_or_greater) {
                    add(SwitchPreference("morphe_hide_captions_on_fullscreen_drag", summary = true))
                }
            }
        )
    )
    val overlayName = CaptionsOverlayNameFingerprint.method

    // 20.29+ gives overlays a player state that includes whether picture-in-picture is active.
    // Report it as inactive to the captions overlay.
    if (is_20_29_or_greater) {
        val layout = ::overlayLayout.field
        val vr = ::overlayVrActive.field
        val inline = ::overlayInlineActive.field
        val pipActive = ::overlayPipActive.field
        val scope = ScopedHook()
        for (check in ::overlayStateChecks.dexMethodList) {
            val method = check.toMethod()
            val name = method.declaringClass.getMethod(overlayName.name)
            scope.hookInnerMethod(method, before = {
                // The host constructs a new state immediately before each check.
                if (innerDepth == 0 && pipActive.getBoolean(it.args[0]) &&
                    !CaptionsInPipPatch.isPipActive(name.invoke(it.thisObject) as String?)
                ) pipActive.setBoolean(it.args[0], false)
            }, after = {
                if (innerDepth != 0 || it.hasThrowable()) return@hookInnerMethod
                val state = it.args[0]
                val allowed = it.result as Boolean
                if (pipActive.getBoolean(state)) {
                    if (allowed && CaptionsInPipPatch.hideInPipState(name.invoke(it.thisObject) as String?, true)) {
                        it.result = false
                    }
                } else if (!vr.getBoolean(state) && !inline.getBoolean(state)) {
                    it.result = CaptionsInPipPatch.overlayVisible(
                        name.invoke(it.thisObject) as String?, layout.get(state) as Enum<*>?, allowed
                    )
                }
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
                    it.result = CaptionsInPipPatch.overlayVisible(
                        name.invoke(it.thisObject) as String?, it.args[0] as Enum<*>?, it.result as Boolean
                    )
                }
            })
        }
        PlayerTypeOverlayVisibilityFingerprint.hookMethod(scope)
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
