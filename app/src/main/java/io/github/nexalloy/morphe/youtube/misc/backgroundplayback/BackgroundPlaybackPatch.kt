package io.github.nexalloy.morphe.youtube.misc.backgroundplayback

import android.os.Bundle
import app.morphe.extension.youtube.patches.BackgroundPlaybackPatch
import io.github.nexalloy.ScopedHook
import io.github.nexalloy.atLast
import io.github.nexalloy.hookMethod
import io.github.nexalloy.morphe.shared.misc.debugging.experimentalBooleanFeatureFlagFingerprint
import io.github.nexalloy.morphe.shared.misc.debugging.experimentalIndexedBooleanFeatureFlagFingerprint
import io.github.nexalloy.morphe.shared.misc.fix.bitmap.fixRecycledBitmapPatch
import io.github.nexalloy.morphe.shared.misc.settings.preference.ListPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.youtube.insertLiteralOverride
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
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_42_or_greater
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
    dependsOn(PlayerTypeHook, VideoInformationPatch, VersionCheck, fixRecycledBitmapPatch)

    PreferenceScreen.SHORTS.addPreferences(
        SwitchPreference("morphe_shorts_disable_background_playback")
    )

    PreferenceScreen.PLAYER_BACKGROUND.addPreferences(
        SwitchPreference("morphe_remove_background_playback_restrictions"),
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
            val accessors = mutableListOf(::experimentalBooleanFeatureFlagFingerprint.method)
            if (is_21_42_or_greater) accessors += ::experimentalIndexedBooleanFeatureFlagFingerprint.method
            ::playingWhenBackgroundedMethods.dexMethodList.forEach { method ->
                accessors.forEach { accessor ->
                    method.hookMethod(scopedHook(accessor) {
                        after {
                            if (it.args.atLast(2) == AUTOMATIC_FOREGROUND_PLAYBACK_RESUME_FLAG && !it.hasThrowable()) {
                                it.result = override(it.result as Boolean)
                            }
                        }
                    })
                }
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
