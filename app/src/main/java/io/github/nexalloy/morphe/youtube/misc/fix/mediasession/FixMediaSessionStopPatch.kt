package io.github.nexalloy.morphe.youtube.misc.fix.mediasession

import android.app.Activity
import android.os.Looper
import app.morphe.extension.youtube.patches.FixMediaSessionStopPatch
import de.robv.android.xposed.XC_MethodHook.MethodHookParam
import io.github.nexalloy.PatchExecutor
import io.github.nexalloy.ScopedHook
import io.github.nexalloy.createProxy
import io.github.nexalloy.hookMethod
import io.github.nexalloy.morphe.youtube.misc.playertype.PlayerTypeHook
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_42_or_greater
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook

internal val fixMediaSessionStopPatch = patch {
    dependsOn(VersionCheck, PlayerTypeHook)

    val start = MediaSessionStartFingerprint.method
    val owner = if (is_21_42_or_greater) ::sessionOwner.field else null
    val active = ::sessionActive.method
    val current = ::session.field
    MediaSessionConstructorFingerprint.hookMethod {
        after {
            if (it.hasThrowable()) return@after
            FixMediaSessionStopPatch.setMediaSession(it.thisObject.createProxy { ref ->
                object : FixMediaSessionStopPatch.MediaSession {
                    override fun patch_isActive(): Boolean {
                        val target = ref.get() ?: return false
                        val session = current.get(target) ?: return false
                        return active.invoke(session) as Boolean
                    }

                    override fun patch_start() {
                        val target = ref.get() ?: return
                        owner?.set(target, null)
                        start.invoke(target)
                    }
                }
            })
        }
    }

    // Track the player only if the call actually reaches the shared session.
    val player = PlayerMediaSessionStartFingerprint.declaredClass
    val captured = if (!is_21_42_or_greater) ::sessionStartPlayer.field else null
    ::sessionStartCallers.dexMethodList.forEach { caller ->
        caller.hookMethod(scopedHook(start) {
            before {
                val source = outerParam.thisObject
                val instance = if (player.isInstance(source)) source else captured?.get(source)
                if (player.isInstance(instance)) FixMediaSessionStopPatch.setMediaSessionOwner(instance)
            }
        })
    }

    val stop = BackgroundPlaybackStopFingerprint.method
    ::backgroundStopCallers.dexMethodList.forEach { caller ->
        caller.hookMethod(scopedHook(stop) {
            before {
                FixMediaSessionStopPatch.setBackgroundPlaybackStoppingPlayer(outerParam.thisObject)
                if (!FixMediaSessionStopPatch.isBackgroundPlaybackStopAllowed()) it.result = null
            }
        })
    }
    if (is_21_42_or_greater) {
        // The hot (IJ)Z flag reader bypasses the usual (JZ)Z and (IJZ)Z accessors.
        MediaSessionOwnerFeatureFlagFingerprint.hookMethod {
            after { if (!it.hasThrowable()) it.result = true }
        }
    } else {
        val stopSession = MediaSessionStopFingerprint.method
        ::sessionStopCallers.dexMethodList.forEach { caller ->
            caller.hookMethod(scopedHook(stopSession) {
                before {
                    FixMediaSessionStopPatch.setMediaSessionStoppingPlayer(outerParam.thisObject)
                    if (!FixMediaSessionStopPatch.isMediaSessionStopAllowed(it.args[0] as Boolean)) it.result = null
                }
            })
        }
    }

    val prepare = BackgroundPlaybackPrepareFingerprint.method
    val foreground = BackgroundPlaybackToForegroundFingerprint.method
    val state = ::transitionState.field
    val idle = ::transitionIdleState.result
    val isPlaying = ::playing.field
    // The background-only notification can prepare playback on pause on every Android version.
    hookForegroundCheck()
    BackgroundPlaybackConstructorFingerprint.hookMethod {
        after {
            if (it.hasThrowable()) return@after
            FixMediaSessionStopPatch.setBackgroundPlayback(it.thisObject.createProxy { ref ->
                object : FixMediaSessionStopPatch.BackgroundPlayback {
                    override fun patch_isIdle() = ref.get()?.let { state.getInt(it) == idle } == true
                    override fun patch_isPlaying() = ref.get()?.let { isPlaying.getBoolean(it) } == true
                    override fun patch_prepare() { ref.get()?.let { prepare.invoke(it) } }
                    override fun patch_stop() { ref.get()?.let { stop.invoke(it) } }

                    override fun patch_moveToForeground() { ref.get()?.let { foreground.invoke(it) } }
                }
            })
        }
    }

    MainActivityOnResumeFingerprint.hookMethod {
        before { FixMediaSessionStopPatch.onMainActivityResumed() }
    }
    prepare.hookMethod {
        before { if (!FixMediaSessionStopPatch.isBackgroundPlaybackPrepareAllowed()) it.result = null }
    }
    MainActivityOnPauseFingerprint.hookMethod {
        before { FixMediaSessionStopPatch.onMainActivityPaused(it.thisObject as Activity) }
    }
    MainActivityOnStopFingerprint.hookMethod {
        after { if (!it.hasThrowable()) FixMediaSessionStopPatch.onMainActivityStopped() }
    }
}

// Only the two field reads after the playback eligibility check should see the override.
// Restore the shared app state before dispatching any service or notification work.
private fun PatchExecutor.hookForegroundCheck() {
    val applicationState = ::appState.field
    val background = ::inBackground.field
    val isPlaying = ::playing.field
    val key = "morpheForegroundAppState"

    fun restore(param: MethodHookParam) {
        val app = param.getObjectExtra(key) ?: return
        background.setBoolean(app, false)
        param.setObjectExtra(key, null)
    }

    val scope = ScopedHook(::restore)
    scope.hookInnerMethod(::foregroundAllowed.method, before = {}, after = {
        if (!it.hasThrowable() && it.result == true && it.thisObject === outerParam.thisObject &&
            Looper.getMainLooper().isCurrentThread && FixMediaSessionStopPatch.isAppInBackground(false) &&
            isPlaying.getBoolean(it.thisObject)
        ) {
            val app = applicationState.get(it.thisObject)
            if (!background.getBoolean(app)) {
                outerParam.setObjectExtra(key, app)
                background.setBoolean(app, true)
            }
        }
    })
    scope.hookInnerMethod(::foregroundDispatch.method, before = {
        if (it.thisObject === outerParam.thisObject) restore(outerParam)
    }, after = {})
    BackgroundPlaybackToForegroundFingerprint.hookMethod(scope)
}
