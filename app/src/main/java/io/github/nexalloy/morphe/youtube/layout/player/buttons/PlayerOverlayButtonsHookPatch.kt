package io.github.nexalloy.morphe.youtube.layout.player.buttons

import android.view.View
import app.morphe.extension.youtube.videoplayer.PlayerButton
import app.morphe.extension.youtube.videoplayer.PlayerOverlayButton
import io.github.nexalloy.morphe.youtube.misc.playercontrols.LegacyPlayerControls
import io.github.nexalloy.morphe.youtube.misc.playercontrols.fullscreen_button_id
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook
import org.luckypray.dexkit.wrap.DexMethod

private val initializeButtonList = mutableListOf<(view: View) -> Unit>()

internal fun addPlayerBottomButton(button: PlayerButton, initializeButton: (view: View) -> Unit) {
    button.registered = true
    initializeButtonList.add(initializeButton)
}

val playerOverlayButtonsHook = patch {
    dependsOn(LegacyPlayerControls)

    ExploderUIFullscreenButtonFingerprint.hookMethod(scopedHook(DexMethod("Landroid/view/View;->findViewById(I)Landroid/view/View;").toMember()) {
        val fullscreenButtonId = fullscreen_button_id
        after {
            if (innerDepth != 0) return@after
            if (it.args[0] == fullscreenButtonId) {
                val view = it.result as? View ?: return@after
                initializeButtonList.forEach { func -> func(view) }
            }
        }
    })

    initializeButtonList.add(PlayerOverlayButton::initializeButton)

    // Buttons of add-on patch bundles, which cannot add a button of their own.
    // TODO: Register the listener when the add-on manager is available.
    // initializeButtonList.add(AddOnApi::initializeButton)
}
