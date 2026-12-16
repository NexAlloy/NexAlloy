/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/6499
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.layout.captions

import app.morphe.extension.youtube.patches.captions.AutoCaptionsPatch
import io.github.nexalloy.PatchExecutor
import io.github.nexalloy.hookMethod
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_02_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_30_or_greater
import io.github.nexalloy.scopedHook

/** Resolve both viewer entry points before injecting either. A partial pair can forget explicit CC OFF. */
internal fun PatchExecutor.installViewerCaptionCommands(
    shortsPlayer: (manager: Any, event: Any?, viewerCommand: Boolean) -> Boolean?
) {
    val button = CaptionButtonSelectionFingerprint.method
    val menu = CaptionMenuSelectionFingerprint.method
    val select = CaptionSelectionFacadeFingerprint.method
    val managerField = ::captionSelectionManager.field
    val catalog = ::captionCatalog.field
    val selected = if (is_21_30_or_greater) null else ::selectedCaptionTrack.field
    val url = if (is_21_30_or_greater) null else ::captionTrackUrl.field

    val language: (Any) -> String
    val vss: (Any) -> String
    if (is_21_02_or_greater) {
        val languageField = ::captionLanguage.field
        val vssField = ::captionVss.field
        language = { languageField.get(it) as String }
        vss = { vssField.get(it) as String }
    } else {
        val languageGetter = ::captionLanguageLegacy.method
        val vssGetter = ::captionVssLegacy.method
        language = { languageGetter.invoke(it) as String }
        vss = { vssGetter.invoke(it) as String }
    }

    // A null track clears native state. The auto-translate row opens another menu.
    fun choice(track: Any?): Boolean? {
        if (track == null) return null
        val code = language(track)
        return when {
            code == "AUTO_TRANSLATE_CAPTIONS_OPTION" -> null
            code == "DISABLE_CAPTIONS_OPTION" || vss(track) == "-" -> false
            code.isEmpty() -> null
            else -> true
        }
    }

    fun viewerChoice(source: String) = scopedHook(select) {
        before {
            if (innerDepth != 0) return@before
            val manager = managerField.get(it.thisObject) ?: return@before
            if (catalog.get(manager) == null) return@before
            val track = it.args[0]
            val enabled = choice(track) ?: return@before
            val shorts = shortsPlayer(manager, null, true) ?: return@before
            // Before 21.30 only the selected track identifies the foreground video on CC OFF.
            if (url != null) {
                val current = if (enabled) track else selected?.get(manager)
                if (!url.declaringClass.isInstance(current) ||
                    !AutoCaptionsPatch.isCurrentCaptionTrack(url.get(current) as String?)
                ) return@before
            }
            AutoCaptionsPatch.rememberManualChoice(enabled, source, shorts)
        }
    }
    menu.hookMethod(viewerChoice("track-menu"))
    button.hookMethod(viewerChoice("player-button"))

    // Restore the remembered caption visibility when a video loads. Both the default
    // and manifest paths ask the same question for the manager's current playback.
    val playback = ::captionPlayback.field
    SubtitleManagerDefaultTrackGateFingerprint.hookMethod(scopedHook(::captionEnabled.method) {
        after {
            if (innerDepth != 0 || it.hasThrowable() || it.result == true) return@after
            val manager = outerParam.thisObject
            val current = playback.get(manager) ?: return@after
            if (current !== outerParam.args[0]) return@after
            val shorts = shortsPlayer(manager, null, false) ?: return@after
            it.result = if (is_21_30_or_greater) {
                AutoCaptionsPatch.enableRememberedCaptions(false, shorts)
            } else {
                AutoCaptionsPatch.isRememberedOn(shorts)
            }
        }
    })

    // Restore a valid track when YouTube's shared CC state suppressed the default track.
    // Pass a new event to the native dispatch so other listeners keep the original event.
    val reason = ::captionSelectionReasonField.field
    val track = ::captionEventTrack.field
    val type = ::captionEventSelectionType.field
    val nonce = ::captionEventNonce.field
    val constructor = CaptionSelectionEventConstructorFingerprint.constructor
    val defaultSource = CaptionTracksManagerDefaultSourceFingerprint.method
    val directTracks = CaptionTracksManagerDirectTracksFingerprint.method
    SubtitleManagerFingerprint.hookMethod {
        before {
            val event = it.args[0]
            val selectionReason = reason.getInt(event)
            if (selectionReason != 2) return@before // Tracks loaded, never a clear or a manual selection.
            val manager = it.thisObject
            val shorts = shortsPlayer(manager, event, false) ?: return@before
            if (!AutoCaptionsPatch.isRememberedOn(shorts) || choice(track.get(event)) == true) return@before
            val tracks = catalog.get(manager) ?: return@before
            val fallback = defaultSource.invoke(tracks)?.takeIf { choice(it) == true }
                ?: (directTracks.invoke(tracks) as? List<*>)?.firstOrNull { choice(it) == true }
                ?: return@before
            it.args[0] = constructor.newInstance(fallback, type.get(event), selectionReason, nonce.get(event))
        }
    }
}
