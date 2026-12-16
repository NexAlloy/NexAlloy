/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/6499
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.layout.captions

import android.view.View
import app.morphe.extension.youtube.patches.VideoInformation
import app.morphe.extension.youtube.patches.captions.AutoCaptionsPatch
import io.github.nexalloy.PatchExecutor
import io.github.nexalloy.morphe.youtube.misc.playertype.PlayerTypeFingerprint
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_42_or_greater
import io.github.nexalloy.morphe.youtube.shared.StartVideoInformerFingerprint
import io.github.nexalloy.morphe.youtube.video.information.PlayerInitFingerprint
import io.github.nexalloy.morphe.youtube.video.information.PlaybackController
import io.github.nexalloy.morphe.youtube.video.information.onCreateHook
import java.lang.reflect.InvocationTargetException
import java.util.WeakHashMap

private class CaptionStartup : AutoCaptionsPatch.CaptionStartup {
    @Volatile var controller: PlaybackController? = null
    @Volatile private var deadline = 0L
    override fun patch_getCaptionStartupDeadline() = deadline
    override fun patch_setCaptionStartupDeadline(deadline: Long) { this.deadline = deadline }
}

internal fun PatchExecutor.installCaptionPlayerScope(): (Any, Any, Int, Boolean) -> Boolean {
    val controller = PlayerInitFingerprint.declaredClass
    val regularHost = PlayerTypeFingerprint.declaredClass
    val shortsHost = classLoader.loadClass("com.google.android.libraries.youtube.reel.internal.player.ReelPlayerView")

    // The ready method receives a native controller interface. Different controllers can
    // start concurrently, so give each regular player its own zero-initialized deadline.
    val players = WeakHashMap<Any, CaptionStartup>()
    fun startup(player: Any) = synchronized(players) { players.getOrPut(player, ::CaptionStartup) }
    onCreateHook { proxy ->
        // PlaybackController only holds a weak reference to the host.
        if (proxy is PlaybackController) proxy.obj.get()?.let { startup(it).controller = proxy }
    }
    val parameters = StartVideoInformerFingerprint.method.parameterTypes
    val ownerIndex = parameters.indices.single { parameters[it] in controller.interfaces }
    StartVideoInformerFingerprint.hookMethod {
        before {
            val player = it.args[ownerIndex]
            if (controller.isInstance(player)) AutoCaptionsPatch.videoInformationLoaded(startup(player))
        }
    }

    val managerSession = ::captionManagerSession.field
    val currentSession = CaptionCurrentSessionFingerprint.method
    val ownerFields = ::captionSessionOwners.fieldList
    val modality = ::captionPlayerModality.field
    val surface = ::captionPlayerSurface.field
    val surfaceView = PlaybackModalitySurfaceViewFingerprint.method

    // 21.42+ can wrap a session, so compare the sessions that are wrapped.
    val unwrap = if (is_21_42_or_greater) ::unwrapCaptionSession.method else null
    fun session(value: Any?) = if (unwrap == null || value == null) value else unwrap.invoke(null, value)

    fun owner(manager: Any): Any? {
        val session = session(managerSession.get(manager)) ?: return null
        // Several fields can hold the same controller. A session with different controllers has no owner.
        var player: Any? = null
        for (field in ownerFields) {
            if (!field.declaringClass.isInstance(session)) continue
            val candidate = field.get(session)
            if (!controller.isInstance(candidate)) continue
            if (player != null && player !== candidate) return null
            player = candidate
        }
        if (player == null) return null
        val active = try {
            currentSession.invoke(player)
        } catch (ex: InvocationTargetException) {
            // The current session getter can fail while the player is being released.
            if (ex.cause is NullPointerException) return null
            throw ex
        }
        return player.takeIf { session(active) === session }
    }

    fun shortsPlayer(player: Any): Boolean? {
        val display = modality.get(player) ?: return null
        val target = surface.get(display) ?: return null
        var view = surfaceView.invoke(target) as View?
        var shorts: Boolean? = null
        while (view != null) {
            // A Shorts player view can contain a reused regular player view.
            if (shortsHost.isInstance(view)) return true
            if (regularHost.isInstance(view)) shorts = false
            view = view.parent as? View
        }
        return shorts
    }

    // Watch and Reel use the same manager for automatic mute/unmute (reason 4).
    // Reject before the native manager persists a choice or replaces the selected track.
    CaptionSelectionEventCreatorFingerprint.hookMethod {
        before {
            val reason = it.args[2] as Int
            if (reason != 4) return@before
            val player = owner(it.thisObject) ?: return@before
            val shorts = shortsPlayer(player) ?: return@before
            if (AutoCaptionsPatch.ignoreMuteSelection(shorts, reason)) it.result = null
        }
    }

    val eventNonce = ::captionEventNonce.field
    val managerNonce = ::captionManagerNonce.method
    fun matchesEvent(manager: Any, event: Any): Boolean {
        val nonce = eventNonce.get(event) as String?
        return !nonce.isNullOrEmpty() && nonce == managerNonce.invoke(manager)
    }

    installViewerCaptionCommands { manager, event, viewerCommand ->
        if (event != null && !matchesEvent(manager, event)) return@installViewerCaptionCommands null
        val player = owner(manager) ?: return@installViewerCaptionCommands null
        if (viewerCommand) {
            val proxy = startup(player).controller ?: return@installViewerCaptionCommands null
            if (!VideoInformation.isForegroundCaptionPlayer(proxy) || VideoInformation.captionPlaybackEpoch(proxy) == null) {
                return@installViewerCaptionCommands null
            }
        }
        shortsPlayer(player)
    }

    return visibility@{ manager, event, reason, original ->
        if (!matchesEvent(manager, event)) return@visibility original
        val player = owner(manager) ?: return@visibility original
        val shorts = shortsPlayer(player) ?: return@visibility original
        AutoCaptionsPatch.disableAutoCaptionsForPlayer(startup(player), shorts, reason, original)
    }
}
