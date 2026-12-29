package io.github.nexalloy.morphe.music.misc.toolbar

import android.view.Menu
import io.github.nexalloy.PatchExecutor

// ToolbarButton.show adds the item at runtime with the order chosen by the extension.
// Pages with buttons from the server can clear the menu after its initial inflation.
internal fun PatchExecutor.addToolbarButton(show: (Menu) -> Unit) {
    listOf(MusicActivityOnCreateOptionsMenuFingerprint, ToolbarServerButtonsFingerprint).forEach { menuBuilder ->
        menuBuilder.hookMethod {
            after {
                if (!it.hasThrowable()) show(it.args[0] as Menu)
            }
        }
    }
}
