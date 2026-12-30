/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/6499
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.layout.captions

import app.morphe.extension.shared.Logger
import app.morphe.extension.shared.Utils
import app.morphe.extension.youtube.patches.VideoInformation
import app.morphe.extension.youtube.patches.captions.AutoCaptionsPatch
import app.morphe.extension.youtube.patches.captions.CaptionVisibility.ManualVisibility
import app.morphe.extension.youtube.patches.captions.KnownCaptionLanguages
import app.morphe.extension.youtube.patches.captions.PreferredCaptionLanguagePatch
import app.morphe.extension.youtube.settings.Settings
import io.github.nexalloy.PatchExecutor
import io.github.nexalloy.hookMethod
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_02_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_30_or_greater
import io.github.nexalloy.scopedHook
import java.lang.ref.WeakReference
import java.util.concurrent.atomic.AtomicReference

internal class CaptionEvent(val native: Any, private val reason: Int, private val nonce: String?) :
    KnownCaptionLanguages.Event {
    override fun patch_captionSelectionReason() = reason
    override fun patch_captionPlaybackNonce() = nonce
}

/** Resolve both viewer entry points before injecting either. A partial pair can forget explicit CC OFF. */
internal fun PatchExecutor.installViewerCaptionCommands(
    playerScope: (manager: Any, event: Any?) -> CaptionPlayer?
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

    // YouTube can select captions before publishing the channel. Retain only the last
    // automatic event and verify its catalog and playback nonce before dispatching it again.
    class Pending(manager: Any, tracks: Any, val event: Any, val applied: ManualVisibility) {
        val owner = WeakReference(manager)
        val catalog = WeakReference(tracks)
    }
    val pending = AtomicReference<Pending>()
    val dispatch = SubtitleManagerFingerprint.method
    fun reapply() {
        val saved = pending.get() ?: return
        if (!Settings.CAPTION_CHANNEL_MEMORY.get()) return
        val manager = saved.owner.get() ?: return
        val tracks = saved.catalog.get() ?: return
        if (tracks !== catalog.get(manager)) return
        val player = playerScope(manager, saved.event) ?: return
        if (player.shorts || player.hasManualChoice(manager)) return
        val current = player.channelVisibility()
        if (current == saved.applied || VideoInformation.getRegularChannelId().isEmpty()) return
        if (pending.compareAndSet(saved, null)) dispatch.invoke(manager, saved.event)
    }
    fun onPublication() {
        if (pending.get() == null) return
        Utils.runOnMainThread {
            try {
                reapply()
            } catch (ex: Exception) {
                Logger.printException({ "reapplyPendingChannelVisibility failure" }, ex)
            }
        }
    }
    val observers by lazy {
        VideoInformation.onChannelIdChange.addObserver { onPublication() }
        VideoInformation.onVideoIdChange.addObserver { onPublication() }
    }

    fun viewerChoice(preferred: Boolean) = scopedHook(select) {
        before {
            if (innerDepth != 0) return@before
            val manager = managerField.get(it.thisObject) ?: return@before
            val track = it.args[0]
            captionAdapters?.let { adapters ->
                val controller = PreferredCaptionLanguagePatch.SelectionController { adapters.manager(manager) }
                if (preferred) PreferredCaptionLanguagePatch.onPreferredTrack(controller, adapters.track(track))
                else PreferredCaptionLanguagePatch.onCaptionButton(controller, adapters.track(track))
                return@before
            }
            // Auto captions can run independently if the language patch is unavailable.
            val enabled = choice(track) ?: return@before
            val player = playerScope(manager, null) ?: return@before
            // Before 21.30 only the selected track identifies the foreground video on CC OFF.
            if (url != null) {
                val current = if (enabled) track else selected?.get(manager)
                if (!url.declaringClass.isInstance(current) ||
                    !AutoCaptionsPatch.isCurrentCaptionTrack(url.get(current) as String?)
                ) return@before
            }
            pending.get()?.takeIf { it.owner.get() === manager }?.let { pending.compareAndSet(it, null) }
            player.remember(manager, enabled)
        }
    }
    menu.hookMethod(viewerChoice(true))
    button.hookMethod(viewerChoice(false))

    // Apply the player mode and any current playback override when tracks load.
    // NexAlloy: both the default and manifest gates call the same method for the current playback.
    val playback = ::captionPlayback.field
    SubtitleManagerDefaultTrackGateFingerprint.hookMethod(scopedHook(::captionEnabled.method) {
        after {
            if (innerDepth != 0 || it.hasThrowable()) return@after
            val manager = outerParam.thisObject
            val current = playback.get(manager) ?: return@after
            if (current !== outerParam.args[0]) return@after
            val player = playerScope(manager, null) ?: return@after
            it.result = AutoCaptionsPatch.enableCaptionsOnLoad(
                it.result as Boolean, player.shorts, player.visibility(manager)
            )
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
            val manager = it.thisObject
            // Observe every native event, including stale and already displayable tracks.
            // The extension owns pending channel replay when language adapters are installed.
            val adapters = captionAdapters
            if (adapters != null) {
                val original = track.get(event)
                val playbackNonce = nonce.get(event) as String?
                val restored = PreferredCaptionLanguagePatch.restoreCaptionTrackForEvent(
                    adapters.manager(manager), adapters.track(original),
                    CaptionEvent(event, selectionReason, playbackNonce)
                ) as NativeCaptionTrack?
                if (restored?.native !== original) {
                    it.args[0] = constructor.newInstance(restored?.native, type.get(event), selectionReason, playbackNonce)
                }
                return@before
            }
            val player = playerScope(manager, event) ?: return@before
            player.observeSelection(manager)
            if (is_21_30_or_greater && !player.shorts && Settings.CAPTION_CHANNEL_MEMORY.get() &&
                (selectionReason == 2 || (selectionReason == 0 && choice(track.get(event)) == true))
            ) {
                val tracks = catalog.get(manager)
                if (tracks != null) {
                    observers
                    pending.set(Pending(manager, tracks, event, player.channelVisibility()))
                }
            }
            if (selectionReason != 2) return@before // Tracks loaded, never a clear or a manual selection.
            if (choice(track.get(event)) == true) return@before
            if (!AutoCaptionsPatch.enableCaptionsOnLoad(false, player.shorts, player.visibility(manager))) return@before
            val tracks = catalog.get(manager) ?: return@before
            val fallback = defaultSource.invoke(tracks)?.takeIf { choice(it) == true }
                ?: (directTracks.invoke(tracks) as? List<*>)?.firstOrNull { choice(it) == true }
                ?: return@before
            it.args[0] = constructor.newInstance(fallback, type.get(event), selectionReason, nonce.get(event))
        }
    }
}
