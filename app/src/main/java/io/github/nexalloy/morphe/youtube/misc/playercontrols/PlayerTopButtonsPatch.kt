package io.github.nexalloy.morphe.youtube.misc.playercontrols

import android.view.View
import android.view.ViewStub
import app.morphe.extension.youtube.videoplayer.PlayerButton
import io.github.nexalloy.morphe.resourceMappings
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.youtube.layout.buttons.overlay.addPlayerOverlayPreferences
import io.github.nexalloy.morphe.youtube.layout.player.buttons.playerOverlayButtonsHook
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook

private val topButtons = mutableListOf<(View) -> Unit>()

/**
 * Adds a button to the top of the player. The order of the buttons is set by the extension.
 *
 * @param button Button to register.
 * @param initializeTopButton Extension method that adds the button to the controls.
 */
internal fun addPlayerTopButton(button: PlayerButton, initializeTopButton: (View) -> Unit) {
    button.registered = true
    topButtons.add(initializeTopButton)
}

internal val playerTopButtonsPatch = patch {
    dependsOn(
        // Turns off the new top controls of the app, which have no place for the buttons.
        LegacyPlayerControls,
        // The buttons can be moved to the bottom.
        playerOverlayButtonsHook
    )

    addPlayerOverlayPreferences(SwitchPreference("morphe_player_top_buttons_background", summary = true))

    val controlsStub = resourceMappings["id", "controls_layout_stub"]
    PlayerTopControlsInflateFingerprint.hookMethod(scopedHook(ViewStub::class.java.getMethod("inflate")) {
        after {
            if ((it.thisObject as ViewStub).id != controlsStub) return@after
            val controls = it.result as? View ?: return@after
            topButtons.forEach { initialize -> initialize(controls) }
        }
    })
}
