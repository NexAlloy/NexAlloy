/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/7298
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.shared.misc.audio.focus

import app.morphe.extension.shared.patches.IgnoreAudioFocusPatch
import io.github.nexalloy.morphe.shared.misc.settings.preference.BasePreferenceScreen
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.patch

internal fun ignoreAudioFocusPatch(
    preferenceScreen: BasePreferenceScreen.PreferenceContainer
) = patch(
    name = "Ignore audio focus",
    description = "Adds an option to play at the same time as other apps that play or record sound."
) {
    preferenceScreen.addPreferences(
        SwitchPreference("morphe_ignore_audio_focus", summary = true)
    )

    // The app does not use audio focus while casting, so do the same as if playback is casting.
    // Audio focus is then never seen as granted, and the app requests it again
    // the next time playback starts if the setting is turned off.
    val controller = ::audioFocusController.field
    val abandon = ::abandonAudioFocus.method
    PlaybackAudioFocusChangeFingerprint.hookMethod {
        before {
            // NexAlloy: leave actual casting checks and focus gains to the app.
            if (IgnoreAudioFocusPatch.ignoreAudioFocusChange(false, it.args[0] as Int)) {
                abandon.invoke(controller.get(it.thisObject))
                it.result = null
            }
        }
    }

    ::requestAudioFocus.hookMethod {
        before {
            if (IgnoreAudioFocusPatch.skipAudioFocusRequest(false)) it.result = null
        }
    }
}
