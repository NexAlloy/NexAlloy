package io.github.nexalloy.morphe.youtube.layout.buttons.overlay

import app.morphe.extension.youtube.settings.preference.PlayerButtonsLayoutPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.BasePreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.NonInteractivePreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceScreenPreference
import io.github.nexalloy.morphe.youtube.misc.settings.PreferenceScreen
import io.github.nexalloy.patch

// Use initially null field so an exception is thrown if this patch was not included.
private var playerOverlayPreferences : MutableSet<BasePreference>? = mutableSetOf()

internal fun addPlayerOverlayPreferences(vararg preference: BasePreference) {
    playerOverlayPreferences!!.addAll(preference)
}

val PlayerOverlayButtonsSettings = patch {
    if (playerOverlayPreferences!!.isNotEmpty()) {
        addPlayerOverlayPreferences(
            NonInteractivePreference(
                "morphe_player_buttons_layout",
                tag = PlayerButtonsLayoutPreference::class.java
            )
        )

        PreferenceScreen.PLAYER.addPreferences(
            PreferenceScreenPreference(
                key = "morphe_overlay_buttons_screen",
                preferences = playerOverlayPreferences!!
            )
        )
    }
}