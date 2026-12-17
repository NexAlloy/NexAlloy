package io.github.nexalloy.morphe.youtube.misc.backgroundplayback

import android.os.Bundle
import app.morphe.extension.youtube.patches.BackgroundPlaybackPatch
import de.robv.android.xposed.XC_MethodReplacement.returnConstant
import io.github.nexalloy.ScopedHook
import io.github.nexalloy.atLast
import io.github.nexalloy.hookMethod
import io.github.nexalloy.morphe.shared.misc.debugging.experimentalBooleanFeatureFlagFingerprint
import io.github.nexalloy.morphe.shared.misc.debugging.experimentalIndexedBooleanFeatureFlagFingerprint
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
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_36_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_42_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_46_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_51_or_greater
import io.github.nexalloy.morphe.youtube.misc.settings.PreferenceScreen
import io.github.nexalloy.morphe.youtube.video.information.VideoInformationPatch
import io.github.nexalloy.morphe.youtube.video.information.onCreateHook
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook

val BackgroundPlayback = patch(
    name = "Remove background playback restrictions",
    description = "Removes restrictions on background playback, including playing kids videos in the background.",
) {

    dependsOn(VersionCheck, PlayerTypeHook, VideoInformationPatch)

    PreferenceScreen.SHORTS.addPreferences(
        SwitchPreference("morphe_shorts_disable_background_playback")
    )

    PreferenceScreen.MISC.addPreferences(
        SwitchPreference("morphe_remove_background_playback_restrictions"),
        ListPreference("morphe_auto_pause_on_screen_lock")
    )

    onCreateHook(BackgroundPlaybackPatch::initialize)

    BackgroundPlaybackManagerFingerprint.hookMethod {
        after {
            it.result = BackgroundPlaybackPatch.isBackgroundPlaybackAllowed(it.result as Boolean)
        }
    }

    ::backgroundPlaybackManagerShortsFingerprint.dexMethodList.forEach {
        it.hookMethod {
            after {
                it.result =
                    BackgroundPlaybackPatch.isBackgroundShortsPlaybackAllowed(it.result as Boolean)
            }
        }
    }

    // Enable background playback option in YouTube settings
    val backgroundPlaybackAllowedMatch = if (is_21_23_or_greater)
        ::backgroundPlaybackSettingsSubFingerprint
    else
        ::backgroundPlaybackSettingsLegacySubFingerprint
    backgroundPlaybackAllowedMatch.hookMethod {
        before { if (BackgroundPlaybackPatch.isPatchEnabled()) it.result = true }
    }

    // Prevents playback from resuming if it was interrupted from the notification
    // and the app was subsequently brought to the foreground.
    if (is_21_15_or_greater) {
        val allowed = BackgroundPlaybackSettingFingerprint.method
        ::backgroundPlaybackSettingConstructor.hookMethod {
            after {
                val setting = it.thisObject
                BackgroundPlaybackPatch.setBackgroundPlaybackSetting { allowed.invoke(setting) as Boolean }
            }
        }
        if (is_21_51_or_greater) {
            // The flag is gone. Only change the saved state within the corresponding bundle calls.
            val key = "was_playing_when_backgrounded"
            val getBoolean = Bundle::class.java.getMethod("getBoolean", String::class.java)
            val putBoolean = Bundle::class.java.getMethod("putBoolean", String::class.java, Boolean::class.javaPrimitiveType)
            RestorePlayingWhenBackgroundedFingerprint.hookMethod(scopedHook(getBoolean) {
                after {
                    if (it.args[0] == key && !it.hasThrowable()) {
                        it.result = BackgroundPlaybackPatch.isAutomaticForegroundPlaybackAllowed(it.result as Boolean)
                    }
                }
            })
            SavePlayingWhenBackgroundedFingerprint.hookMethod(scopedHook(putBoolean) {
                before {
                    if (it.args[0] == key) {
                        it.args[1] = BackgroundPlaybackPatch.isAutomaticForegroundPlaybackAllowed(it.args[1] as Boolean)
                    }
                }
            })
            KeepPlayingWhenBackgroundedFingerprint.hookMethod(scopedHook(::keepPlayingStateMethod.method) {
                before { if (!BackgroundPlaybackPatch.isAutomaticForegroundPlaybackAllowed(true)) it.result = null }
            })
            // Only guard the resume task. The other task handles configuration changes.
            ResumePlaybackTaskFingerprint.hookMethod(scopedHook(ConsumePlayingStateFingerprint.method) {
                before { if (!BackgroundPlaybackPatch.isAutomaticForegroundPlaybackAllowed(true)) it.result = null }
            })
        } else {
            val accessors = mutableListOf(::experimentalBooleanFeatureFlagFingerprint.method)
            if (is_21_42_or_greater) accessors += ::experimentalIndexedBooleanFeatureFlagFingerprint.method
            ::playingWhenBackgroundedMethods.dexMethodList.forEach { method ->
                accessors.forEach { accessor ->
                    method.hookMethod(scopedHook(accessor) {
                        after {
                            if (it.args.atLast(2) == 45770945L) {
                                it.result = BackgroundPlaybackPatch.isAutomaticForegroundPlaybackAllowed(it.result as Boolean)
                            }
                        }
                    })
                }
            }
        }

        // The media library reloads the video to recover from a playback error, such as the decoder
        // that fails to start again after the screen is unlocked, and the reload always starts playback,
        // even if the video was paused (https://github.com/MorpheApp/morphe-patches/issues/6154).
        // The extension keeps the video paused under the same condition as the flag above.
        val previousState = ::playbackPreviousStateField.field
        val playWhenReady = ::playbackRequestedPlayWhenReadyField.field
        val resumeAfterSeek = ::playbackResumeAfterSeekField.field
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
        insertLiteralOverride(45741823L, BackgroundPlaybackPatch::isAutomaticPlaybackPauseInFlyout)
    }

    // Force allowing background play for Shorts.
    insertLiteralOverride(45415425L, BackgroundPlaybackPatch::enableFeatureFlag)

    // Force allowing background play for videos labeled for kids.
    (if (is_21_46_or_greater)
        KidsBackgroundPlaybackPolicyControllerFingerprint else KidsBackgroundPlaybackPolicyControllerLegacyFingerprint).hookMethod {
        before { if (BackgroundPlaybackPatch.isPatchEnabled()) it.result = null }
    }
    if (is_20_51_or_greater) {
        val artwork = ::mediaSessionArtworkStateMethod.method

        artwork.hookMethod {
            after { if (it.result == 0) it.result = 0x100 }
        }
    }

    // Fix PiP buttons not working after locking/unlocking device screen.
    if (!is_21_21_or_greater) {
        insertLiteralOverride(45638483L, BackgroundPlaybackPatch::disableFeatureFlag)
    }

    if (is_20_29_or_greater && !is_21_36_or_greater) {
        // Client flag that interferes with background playback of some video types.
        // Exact purpose is not clear and it's used in ~ 100 locations.
        // Flag cannot be forced off with 21.36+ or the player seekbar is missing.
        //
        // Edit: This override may not be needed and only 45752335L override might be needed.
        insertLiteralOverride(45698813L, BackgroundPlaybackPatch::disableFeatureFlag)
    }

    // If NewPlayerTypeEnumFeatureFlagFingerprint is overridden then must also
    // force off new player control flags otherwise player has no buttons visible.
    disableNewPlayerControlsFeatureFlag()
}
