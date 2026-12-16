package io.github.nexalloy.morphe.shared.layout.comments

import android.view.View
import app.morphe.extension.shared.ResourceUtils.getIdIdentifier
import io.github.nexalloy.PatchExecutor
import io.github.nexalloy.scopedHook

/**
 * Passes the information button of the comments to the extension, once the button is found.
 */
internal fun PatchExecutor.hookCommentsInfoButton(onFound: (View) -> Unit) {
    val buttonId = getIdIdentifier("information_button")
    val findViewById = View::class.java.getDeclaredMethod("findViewById", Int::class.javaPrimitiveType)
    InformationButtonFingerprint.hookMethod(scopedHook(findViewById) {
        after {
            if (innerDepth == 0 && it.args[0] == buttonId) {
                (it.result as? View)?.let(onFound)
            }
        }
    })
}
