package io.github.nexalloy.morphe.youtube.misc.backgroundplayback

import android.app.Activity
import android.os.Bundle
import app.morphe.extension.youtube.patches.BackgroundPlaybackPatch
import app.morphe.extension.youtube.patches.BackgroundPlaybackPatch.ReelWatchFragment
import app.morphe.extension.youtube.patches.FixMediaSessionStopPatch
import io.github.libxposed.api.XposedInterface
import io.github.nexalloy.PatchExecutor
import io.github.nexalloy.ScopedHook
import io.github.nexalloy.boundProxy
import io.github.nexalloy.createProxy
import io.github.nexalloy.hookMethod
import io.github.nexalloy.morphe.shared.misc.fix.bitmap.fixRecycledBitmapPatch
import io.github.nexalloy.morphe.shared.misc.settings.preference.ListPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.shared.misc.mediasession.mediaSessionHookPatch
import io.github.nexalloy.morphe.youtube.insertLiteralOverride
import io.github.nexalloy.morphe.youtube.misc.fix.mediasession.MainActivityOnPauseFingerprint
import io.github.nexalloy.morphe.youtube.misc.fix.mediasession.MainActivityOnResumeFingerprint
import io.github.nexalloy.morphe.youtube.misc.fix.mediasession.MainActivityOnStartFingerprint
import io.github.nexalloy.morphe.youtube.misc.fix.mediasession.MainActivityOnStopFingerprint
import io.github.nexalloy.morphe.youtube.misc.fix.mediasession.fixMediaSessionStopPatch
import io.github.nexalloy.morphe.youtube.misc.playercontrols.disableNewPlayerControlsFeatureFlag
import io.github.nexalloy.morphe.youtube.misc.playertype.PlayerTypeHook
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_20_29_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_20_49_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_20_51_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_15_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_21_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_23_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_30_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_36_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_46_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_51_or_greater
import io.github.nexalloy.morphe.youtube.misc.settings.PreferenceScreen
import io.github.nexalloy.morphe.youtube.shared.BackgroundPlaybackManagerShortsFingerprint
import io.github.nexalloy.morphe.youtube.video.information.VideoInformationPatch
import io.github.nexalloy.morphe.youtube.video.information.onCreateHook
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook

val BackgroundPlayback = patch(
    name = "Remove background playback restrictions",
    description = "Removes restrictions on background playback, including playing kids videos in the background.",
) {
    dependsOn(
        PlayerTypeHook,
        VideoInformationPatch,
        VersionCheck,
        fixMediaSessionStopPatch,
        fixRecycledBitmapPatch,
        mediaSessionHookPatch,
    )

    PreferenceScreen.SHORTS.addPreferences(
        SwitchPreference("morphe_shorts_disable_background_playback")
    )

    PreferenceScreen.PLAYER_BACKGROUND.addPreferences(
        SwitchPreference("morphe_remove_background_playback_restrictions"),
        SwitchPreference("morphe_media_notification_only_in_background", summary = true),
        ListPreference("morphe_auto_pause_on_screen_lock")
    )

    onCreateHook(BackgroundPlaybackPatch::initialize)

    arrayOf(
        BackgroundPlaybackManagerFingerprint to BackgroundPlaybackPatch::isBackgroundPlaybackAllowed,
        BackgroundPlaybackManagerShortsFingerprint to BackgroundPlaybackPatch::isBackgroundShortsPlaybackAllowed,
    ).forEach { (fingerprint, override) ->
        fingerprint.hookMethod {
            after {
                if (!it.hasThrowable()) it.result = override(it.result as Boolean)
            }
        }
    }

    // Enable background playback option in YouTube settings.
    val backgroundPlaybackAllowedMatch = if (is_21_23_or_greater) {
        ::backgroundPlaybackSettingsSubFingerprint
    } else {
        ::backgroundPlaybackSettingsLegacySubFingerprint
    }
    backgroundPlaybackAllowedMatch.hookMethod {
        before { if (BackgroundPlaybackPatch.isPatchEnabled()) it.result = true }
    }

    // Prevents playback from resuming if it was interrupted from the notification
    // and the app was subsequently brought to the foreground.
    if (is_21_15_or_greater) {
        // The same flag resumes the video when a Short opened over it is closed, so it is only
        // overridden where the main activity goes to the background and returns to the foreground
        // (https://github.com/MorpheApp/morphe-patches/issues/2506).
        //
        // If the background playback setting of YouTube does not allow background playback,
        // the app pauses the video when it goes to the background, and the flag keeps the value
        // of the account so the video resumes when the app returns to the foreground
        // (https://github.com/MorpheApp/morphe-patches/issues/4639).
        // The extension reads the setting with a method added to the setting class.
        val allowed = BackgroundPlaybackSettingFingerprint.method
        ::backgroundPlaybackSettingConstructor.hookMethod {
            // After the super constructor call, before the register of 'this' can be reused.
            // NexAlloy: adapt the initialized instance after construction.
            after {
                if (it.hasThrowable()) return@after
                val setting = it.thisObject
                BackgroundPlaybackPatch.setBackgroundPlaybackSetting { allowed.invoke(setting) as Boolean }
            }
        }

        val override = BackgroundPlaybackPatch::isAutomaticForegroundPlaybackAllowed
        if (is_21_51_or_greater) {
            // The flag is gone and its code always runs. The same places are overridden
            // where the code uses if the video was playing, or if a video is loaded.
            val key = "was_playing_when_backgrounded"
            val putBoolean = Bundle::class.java.getMethod(
                "putBoolean", String::class.java, Boolean::class.javaPrimitiveType
            )
            SavePlayingWhenBackgroundedFingerprint.hookMethod(scopedHook(putBoolean) {
                before {
                    if (it.args[0] == key) it.args[1] = override(it.args[1] as Boolean)
                }
            })

            KeepPlayingWhenBackgroundedFingerprint.hookMethod(scopedHook(::keepPlayingStateMethod.method) {
                before { if (!override(true)) it.result = null }
            })

            // NexAlloy: substitute a no-op before dispatch only for the resume task, never a configuration change.
            val resumeTask = ::resumePlaybackTaskClass.clazz
            ResumePlayingWhenForegroundedFingerprint.hookMethod(scopedHook(::wrapResumePlaybackTask.method) {
                before {
                    if (resumeTask.isInstance(it.args[0]) && !override(true)) it.result = Runnable {}
                }
            })

            val getBoolean = Bundle::class.java.getMethod("getBoolean", String::class.java)
            RestorePlayingWhenBackgroundedFingerprint.hookMethod(scopedHook(getBoolean) {
                after {
                    if (it.args[0] == key && !it.hasThrowable()) it.result = override(it.result as Boolean)
                }
            })
        } else if (is_21_30_or_greater) {
            // NexAlloy: Morphe overrides this ID only at the matched playback call sites.
            // The shared reader checks the ID first. Separate caller scopes keep an outer
            // match active when a different matched method returns.
            val scopes = ::playingWhenBackgroundedMethods.dexMethodList.map { method ->
                ScopedHook().also { method.hookMethod(it) }
            }
            insertLiteralOverride(AUTOMATIC_FOREGROUND_PLAYBACK_RESUME_FLAG) { original ->
                if (scopes.any { it.outerParam.get() != null }) override(original) else original
            }
        } else {
            // 21.29 and older read the flag with a single accessor method.
            val accessor = AutomaticForegroundPlaybackResumeFeatureFlagFingerprint.method
            ::automaticForegroundPlaybackResumeFlagAccessorCallers.dexMethodList.forEach { method ->
                method.hookMethod(scopedHook(accessor) {
                    after { if (!it.hasThrowable()) it.result = override(it.result as Boolean) }
                })
            }
        }

        // The media library reloads the video to recover from a playback error, such as the decoder
        // that fails to start again after the screen is unlocked, and the reload always starts playback,
        // even if the video was paused (https://github.com/MorpheApp/morphe-patches/issues/6154).
        // The extension keeps the video paused under the same condition as the flag above.
        val previousState = ::playbackPreviousStateField.field
        val playWhenReady = ::playbackRequestedPlayWhenReadyField.field
        val resumeAfterSeek = ::playbackResumeAfterSeekField.field
        // NexAlloy: mark the next load only after recovery returns inside the reload method.
        val recoveryCompleted = "playbackRecoveryCompleted"
        val recoveryScope = ScopedHook().apply {
            hookInnerMethod(
                PlaybackRecoveryFingerprint.method,
                before = {},
                after = {
                    if (innerDepth == 0 && !it.hasThrowable()) {
                        outerParam.setObjectExtra(recoveryCompleted, true)
                    }
                }
            )
        }
        PlaybackRecoveryReloadFingerprint.hookMethod(recoveryScope)

        PlayerLoadVideoFingerprint.hookMethod {
            before {
                val request = it.args[0]
                val reload = recoveryScope.outerParam.get()
                // The reload, with the same method as the player.
                if (reload?.getObjectExtra(recoveryCompleted) == true) {
                    reload.setObjectExtra(recoveryCompleted, false)
                    BackgroundPlaybackPatch.setPlaybackRecoveryRequest(request)
                }
                BackgroundPlaybackPatch.setPlayerLoadRequest(it.thisObject, request)
            }
        }
        PlayerLoadVideoFingerprint.hookMethod(scopedHook(::playbackLoadRequestShouldPlayMethod.method) {
            after {
                if (innerDepth == 0 && !it.hasThrowable() && it.result == true) {
                    // Before the load request overwrites the state of the previous load.
                    val player = outerParam.thisObject
                    val state = previousState.get(player)
                    val wasPlaying = playWhenReady.getBoolean(state) || resumeAfterSeek.getBoolean(state)
                    it.result = BackgroundPlaybackPatch.isPlaybackStartAllowed(player, wasPlaying)
                }
            }
        })
    }

    // Prevents playback from pausing when the overlay video settings is invoked.
    if (is_20_49_or_greater) {
        insertLiteralOverride(AUTOMATIC_PLAYBACK_PAUSED_IN_FLYOUT_FLAG, BackgroundPlaybackPatch::isAutomaticPlaybackPauseInFlyout)
    }

    // Force allowing background play for videos labeled for kids.
    if (is_21_46_or_greater) {
        KidsBackgroundPlaybackPolicyControllerFingerprint
    } else {
        KidsBackgroundPlaybackPolicyControllerLegacyFingerprint
    }.hookMethod {
        before { if (BackgroundPlaybackPatch.isPatchEnabled()) it.result = null }
    }

    // Force allowing background play for Shorts.
    insertLiteralOverride(SHORTS_BACKGROUND_PLAYBACK_FLAG, BackgroundPlaybackPatch::enableFeatureFlag)

    // Keep playing Shorts when the app goes to the background and the screen is turned off.
    // The watch player asks to continue in the background when the app is closed, but the Shorts player
    // always pauses. The Short now goes to the background the same way as the video of the watch player.
    if (is_21_51_or_greater) hookShortsBackgroundPlayback()

    // Fix PiP buttons not working after locking/unlocking device screen.
    if (!is_21_21_or_greater) {
        insertLiteralOverride(PIP_INPUT_CONSUMER_FLAG, BackgroundPlaybackPatch::disableFeatureFlag)
    }

    if (is_20_29_or_greater && !is_21_36_or_greater) {
        // Client flag that interferes with background playback of some video types.
        // Exact purpose is not clear and it's used in ~ 100 locations.
        // Flag cannot be forced off with 21.36+ or the player seekbar is missing.
        //
        // Edit: This override may not be needed and only 45752335L override might be needed.
        insertLiteralOverride(NEW_PLAYER_TYPE_ENUM_FLAG, BackgroundPlaybackPatch::disableFeatureFlag)
    }

    // The playback media session publishes its state, and the playback notification is shown, once the state
    // has its artwork, or after a short wait without other changes, which a playing video can keep from ending.
    // Without a thumbnail, such as when it fails to load, the missing artwork is not a change of the state,
    // so the notification can be missing and the service is not kept in the foreground, which stops the audio
    // in the background after a while. The artwork is now always a change of the state, also when it is missing.
    if (is_20_51_or_greater) {
        MediaSessionArtworkStateFingerprint.hookMethod {
            after { if (it.result == 0) it.result = ARTWORK_CHANGE }
        }
    }

    // If NewPlayerTypeEnumFeatureFlagFingerprint is overridden then must also
    // force off new player control flags otherwise player has no buttons visible.
    disableNewPlayerControlsFeatureFlag()
}

private fun PatchExecutor.hookShortsBackgroundPlayback() {
    val player = ::shortsPlayer.field
    val transition = ::shortsBackgroundTransition.field
    val component = ::shortsPlayerComponent.field
    val updater = ::shortsMediaSessionUpdater.method
    val information = ::shortsMediaSessionInformation.method
    val setTitle = MediaSessionInformationSetTitleFingerprint.method
    val move = PlayerMoveToBackgroundFingerprint.method
    val inBackground = ::shortsPlayerInBackground.method
    val removeListeners = ::shortsRemoveListeners.method
    val updateRepeat = ReelWatchFragmentUpdateRepeatFingerprint.method
    val removed = ::shortsListenersRemoved.field

    // NexAlloy: the extension compares fragment identities across pause, stop and resume.
    fun Any.asReelWatchFragment(): ReelWatchFragment = boundProxy() as? ReelWatchFragment ?: createProxy { ref ->
        object : ReelWatchFragment {
            override fun patch_moveToBackground(): Boolean {
                val instance = player.get(ref.get() ?: return false)
                move.invoke(instance)
                return inBackground.invoke(instance) as Boolean
            }

            override fun patch_createMediaSessionUpdater() {
                updater.invoke(component.get(ref.get() ?: return))
            }

            override fun patch_setMediaSessionTitle(title: CharSequence, channelName: CharSequence?) {
                val session = information.invoke(component.get(ref.get() ?: return))
                setTitle.invoke(session, title, channelName)
            }

            override fun patch_getBackgroundPlayback(): FixMediaSessionStopPatch.BackgroundPlayback {
                // Reuse the transition registered by fixMediaSessionStopPatch.
                val instance = player.get(checkNotNull(ref.get()))
                return checkNotNull(transition.get(instance)).boundProxy() as FixMediaSessionStopPatch.BackgroundPlayback
            }

            override fun patch_removeListeners() { ref.get()?.let { removeListeners.invoke(it) } }
            override fun patch_updateRepeat() { ref.get()?.let { updateRepeat.invoke(it) } }
        }
    }

    MainActivityOnStartFingerprint.hookMethod {
        before { BackgroundPlaybackPatch.onMainActivityStarted() }
    }
    // Morphe prepends these callbacks ahead of the media session fix.
    MainActivityOnResumeFingerprint.hookMethod {
        priority = XposedInterface.PRIORITY_DEFAULT + 1
        before { BackgroundPlaybackPatch.onMainActivityResumed() }
    }
    MainActivityOnPauseFingerprint.hookMethod {
        priority = XposedInterface.PRIORITY_DEFAULT + 1
        before { BackgroundPlaybackPatch.onMainActivityPaused() }
    }

    // Before the fragments of the activity stop. The fragment of the watch player uses the same player,
    // and also pauses it if the video cannot play in the background.
    MainActivityOnStopFingerprint.hookMethod {
        before { BackgroundPlaybackPatch.onMainActivityStopped(it.thisObject as Activity) }
    }

    MediaSessionImagesLoadedFingerprint.hookMethod {
        before { if (BackgroundPlaybackPatch.isMediaSessionImageOfShort()) it.result = null }
    }

    ReelWatchFragmentOnStopFingerprint.hookMethod {
        before { BackgroundPlaybackPatch.onShortsPlayerStopped(it.thisObject.asReelWatchFragment()) }
    }
    ReelWatchFragmentOnStopFingerprint.hookMethod(scopedHook(::shortsPlayerPause.method) {
        before {
            if (it.thisObject === player.get(outerParam.thisObject) && BackgroundPlaybackPatch.isShortPlayingInBackground()) {
                it.result = null
            }
        }
    })
    // Only the onStop read controls removal. The same flag is used when resuming and entering PiP.
    val stop = ScopedHook()
    ReelWatchFragmentOnStopFingerprint.hookMethod(stop)
    insertLiteralOverride(SHORTS_KEEP_LISTENERS_FEATURE_FLAG) { original ->
        if (stop.outerParam.get() != null) BackgroundPlaybackPatch.isShortsListenersRemovalAllowed(original) else original
    }

    // The listeners that play the next Short are removed when the activity pauses, before it is known
    // if the Short continues in the background. They are now removed when the fragment stops or resumes.
    ReelWatchFragmentOnPauseFingerprint.hookMethod {
        before { BackgroundPlaybackPatch.onShortsPlayerPaused(it.thisObject.asReelWatchFragment()) }
        after {
            if (it.hasThrowable()) return@after
            // The fragment writes this flag immediately before returning.
            val fragment = it.thisObject
            removed.setBoolean(fragment, BackgroundPlaybackPatch.isShortsListenersRemoved(removed.getBoolean(fragment)))
        }
    }
    // NexAlloy: the feature flag and PiP field both guard this one call. Leave other PiP reads alone.
    ReelWatchFragmentOnPauseFingerprint.hookMethod(scopedHook(removeListeners) {
        before {
            if (it.thisObject === outerParam.thisObject && BackgroundPlaybackPatch.isShortsListenersKept(false)) {
                it.result = null
            }
        }
    })
    ReelWatchFragmentOnResumeFingerprint.hookMethod {
        before { BackgroundPlaybackPatch.onShortsPlayerResumed(it.thisObject.asReelWatchFragment()) }
    }

    insertLiteralOverride(MEDIA_SESSION_UPDATER_PLAYER_EVENTS_FLAG, BackgroundPlaybackPatch::isMediaSessionUpdaterUsingPlayerEvents)
    insertLiteralOverride(SHORTS_MEDIA_SESSION_CONTROLS_FLAG, BackgroundPlaybackPatch::isShortsMediaSessionControlsAllowed)
    // Both flags must be off, otherwise the media session does not get any update.
    insertLiteralOverride(MEDIA_SESSION_UPDATE_BATCHING_FLAG, BackgroundPlaybackPatch::isMediaSessionUpdateBatchingAllowed)
    insertLiteralOverride(MEDIA_SESSION_UPDATE_BATCHING_LISTENER_FLAG, BackgroundPlaybackPatch::isMediaSessionUpdateBatchingAllowed)

    // The Shorts player has its own transition to the background, which the app rejects
    // if the background player service is turned off for Shorts, as it is for some accounts.
    ShortsBackgroundServiceFingerprint.hookMethod {
        after {
            if (!it.hasThrowable()) it.result = BackgroundPlaybackPatch.isShortsBackgroundServiceAllowed(it.result as Boolean)
        }
    }
}
