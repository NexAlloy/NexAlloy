/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/6499
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.layout.captions

import android.view.View
import app.morphe.extension.shared.innertube.utils.AuthUtils
import app.morphe.extension.shared.patches.BaseVideoInformation.isVideoId
import app.morphe.extension.youtube.patches.VideoInformation
import app.morphe.extension.youtube.patches.captions.CaptionVisibility.ManualVisibility
import app.morphe.extension.youtube.patches.captions.AutoCaptionsPatch
import app.morphe.extension.youtube.patches.captions.CaptionRuntime
import io.github.nexalloy.PatchExecutor
import io.github.nexalloy.hookMethod
import io.github.nexalloy.morphe.youtube.misc.playertype.PlayerTypeFingerprint
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_42_or_greater
import io.github.nexalloy.morphe.youtube.shared.StartVideoInformerFingerprint
import io.github.nexalloy.morphe.youtube.video.information.PlayerInitFingerprint
import io.github.nexalloy.morphe.youtube.video.information.PlaybackController
import io.github.nexalloy.morphe.youtube.video.information.onCreateHook
import java.lang.ref.WeakReference
import java.lang.reflect.InvocationTargetException
import java.util.WeakHashMap

private class CaptionStartup : AutoCaptionsPatch.CaptionStartup {
    @Volatile var controller: PlaybackController? = null
    @Volatile private var deadline = 0L
    override fun patch_getCaptionStartupDeadline() = deadline
    override fun patch_setCaptionStartupDeadline(deadline: Long) { this.deadline = deadline }
}

internal var captionSessionForManager: ((Any) -> AutoCaptionsPatch.CaptionSession?)? = null

// NexAlloy: capture the native binding used by CaptionTracks.PlaybackCatalog without
// adding interfaces to the host's manager, session and controller classes.
internal class CaptionPlayer(
    val shorts: Boolean,
    val startup: AutoCaptionsPatch.CaptionStartup? = null,
    private val session: Any? = null,
    private val controller: VideoInformation.PlaybackController? = null,
    private val nonce: String? = null,
    private val catalog: Any? = null
) {
    private val epoch = VideoInformation.captionPlaybackEpoch(controller)
    private val account = AuthUtils.getAccountEpoch()

    private class Choice(manager: Any, player: CaptionPlayer, val visibility: ManualVisibility, val video: String?) {
        private val manager = WeakReference(manager)
        private val session = WeakReference(player.session)
        private val controller = WeakReference(player.controller)
        private val catalog = WeakReference(player.catalog)
        private val account = player.account
        private val nonce = player.nonce
        private val epoch = player.epoch

        fun matches(current: Any, player: CaptionPlayer): Boolean {
            if (manager.get() !== current || account !== player.account || nonce != player.nonce) return false
            // A CC choice survives a track list refresh in the same playback. Without a nonce,
            // the same manager can serve another video, so require the original catalog too.
            if (player.session == null) return epoch == null && player.catalog != null && catalog.get() === player.catalog
            if (session.get() !== player.session || controller.get() !== player.controller ||
                epoch == null || player.epoch == null
            ) return false
            if (epoch === player.epoch) {
                return !nonce.isNullOrEmpty() || (player.catalog != null && catalog.get() === player.catalog)
            }
            // A mid-roll changes the playback epoch and catalog. Only a viewer preference can
            // follow the returning native session.
            return !nonce.isNullOrEmpty() && video != null &&
                    VideoInformation.isForegroundCaptionPlayer(player.controller) && video == VideoInformation.getVideoId()
        }
    }

    private companion object {
        // One manager can alternate between content and an ad. Only remember user intent.
        val choices = WeakHashMap<Any, Choice>()
    }

    fun remember(manager: Any, enabled: Boolean) {
        if (catalog == null) return
        if (session != null && (epoch == null || !VideoInformation.isForegroundCaptionPlayer(controller))) return
        val visibility = if (enabled) ManualVisibility.ON else ManualVisibility.OFF
        val video = VideoInformation.getVideoId().takeIf { isVideoId(it) }
        if (!shorts) AutoCaptionsPatch.saveChannelVisibility(video, enabled)
        synchronized(choices) { choices[session ?: manager] = Choice(manager, this, visibility, video) }
    }

    fun channelVisibility(): ManualVisibility {
        if (shorts || (session != null && !VideoInformation.isForegroundCaptionPlayer(controller))) {
            return ManualVisibility.UNSET
        }
        return AutoCaptionsPatch.currentChannelVisibility(VideoInformation.getVideoId())
    }

    fun hasManualChoice(manager: Any): Boolean {
        val choice = synchronized(choices) { choices[session ?: manager] }
        return choice?.matches(manager, this) == true
    }

    fun visibility(manager: Any): ManualVisibility {
        captionAdapters?.let { return CaptionRuntime.visibility(it.manager(manager)) }
        val choice = synchronized(choices) { choices[session ?: manager] }
        return if (choice != null && choice.matches(manager, this)) choice.visibility else channelVisibility()
    }

    // Bind a resumed choice to the new epoch once native tracks arrive. A clear can
    // precede a new catalog, and a prefetched player may still be awaiting publication.
    fun observeSelection(manager: Any) {
        if (catalog == null || (session != null && epoch == null)) return
        val key = session ?: manager
        synchronized(choices) {
            val choice = choices[key] ?: return
            if (choice.matches(manager, this)) {
                choices[key] = Choice(manager, this, choice.visibility, choice.video)
            } else {
                choices.remove(key)
            }
        }
    }
}

/**
 * Lets the extension find the player of a subtitle manager, and if that player shows Shorts.
 * Requires YouTube 21.30+.
 */
internal fun PatchExecutor.installCaptionPlayerScope(): (Any, Any?) -> CaptionPlayer? {
    val controller = PlayerInitFingerprint.declaredClass
    val regularHost = PlayerTypeFingerprint.declaredClass
    val shortsHost = classLoader.loadClass("com.google.android.libraries.youtube.reel.internal.player.ReelPlayerView")

    // The ready method receives a native controller interface. Different controllers can
    // start concurrently, so give each regular player its own zero-initialized deadline.
    val players = WeakHashMap<Any, CaptionStartup>()
    fun startup(player: Any) = synchronized(players) { players.getOrPut(player, ::CaptionStartup) }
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
    fun unwrapSession(value: Any?) = if (unwrap == null || value == null) value else unwrap.invoke(null, value)

    fun activeSession(player: Any): Any? = try {
        unwrapSession(currentSession.invoke(player))
    } catch (ex: InvocationTargetException) {
        // The current session getter can fail while the player is being released.
        if (ex.cause is NullPointerException) null else throw ex
    }

    fun owner(session: Any): Any? {
        // A session keeps its controller in fields of the callback interfaces of the controller.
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
        return player.takeIf { activeSession(it) === session }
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

    // PlaybackCatalog compares the two session references by identity. Neither the
    // controller nor its adapter may keep a released host session alive.
    val sessions = WeakHashMap<Any, AutoCaptionsPatch.CaptionSession>()
    fun adapt(session: Any) = synchronized(sessions) {
        sessions.getOrPut(session) {
            val ref = WeakReference(session)
            AutoCaptionsPatch.CaptionSession { ref.get()?.let(::owner)?.let(::startup)?.controller }
        }
    }
    captionSessionForManager = { unwrapSession(managerSession.get(it))?.let(::adapt) }
    onCreateHook { proxy ->
        if (proxy is PlaybackController) {
            proxy.captionSession = { activeSession(it)?.let(::adapt) }
            proxy.obj.get()?.let { startup(it).controller = proxy }
        }
    }
    // NexAlloy: host views cannot implement CaptionHost. Use the same parent walk
    // as the visibility hooks, after the extension has checked session ownership.
    AutoCaptionsPatch::class.java.getDeclaredMethod("captionScope", VideoInformation.PlaybackController::class.java)
        .hookMethod {
            before {
                val proxy = it.args[0] as? PlaybackController ?: return@before
                it.result = CaptionRuntime.scope(proxy.obj.get()?.let(::shortsPlayer))
            }
        }

    val eventNonce = ::captionEventNonce.field
    val managerNonce = ::captionManagerNonce.method
    val catalog = ::captionCatalog.field
    fun resolve(manager: Any, event: Any?): CaptionPlayer? {
        val nonce = managerNonce.invoke(manager) as String?
        if (event != null && (nonce.isNullOrEmpty() || nonce != eventNonce.get(event))) return null
        val session = unwrapSession(managerSession.get(manager)) ?: return null
        val player = owner(session) ?: return null
        val state = startup(player)
        return CaptionPlayer(shortsPlayer(player) ?: return null, state, session, state.controller, nonce, catalog.get(manager))
    }

    // Watch and Reel use the same manager for automatic mute/unmute (reason 4).
    // Reject before the native manager persists a choice or replaces the selected track.
    CaptionSelectionEventCreatorFingerprint.hookMethod {
        before {
            if (it.args[2] != 4) return@before
            val player = resolve(it.thisObject, null) ?: return@before
            if (AutoCaptionsPatch.ignoreMuteSelection(player.shorts, player.visibility(it.thisObject))) it.result = null
        }
    }
    return ::resolve
}
