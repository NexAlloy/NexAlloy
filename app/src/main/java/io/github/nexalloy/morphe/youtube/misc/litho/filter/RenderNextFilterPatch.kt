/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/6375
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.misc.litho.filter

import app.morphe.extension.shared.patches.components.RenderNextFilterPatch
import io.github.nexalloy.morphe.shared.misc.proto.RenderNextEnablementCheckFingerprint
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook

/**
 * Draws the elements that a Litho filter hides with Litho instead of RenderNext.
 *
 * RenderNext keeps the components of an element in its native code, so the Litho filters don't see them.
 * The app checks the bytes of each element of a list, such as the feed, to choose between RenderNext and Litho.
 * The extension runs the filters on the whole element, and gives the check no bytes if a filter hides it,
 * so the element is drawn with Litho and the filter hides it as any other element.
 */
internal val renderNextFilterPatch = patch(
    description = "Draws the elements that a Litho filter hides with Litho instead of RenderNext."
) {
    // 20.26 and some later builds check the bytes directly.
    if (RenderNextEnablementCheckFingerprint.method.parameterTypes.first() == ByteArray::class.java) {
        RenderNextEnablementCheckFingerprint.hookMethod {
            before { it.args[0] = RenderNextFilterPatch.getRenderNextElement(it.args[0] as ByteArray) }
        }
    } else {
        // Other builds create an input stream just before the check. The length was
        // read from the original bytes, so update it too when substituting an empty array.
        val inputStream = ::renderNextInputStream.method
        ::renderNextCheckCallers.dexMethodList.forEach { caller ->
            caller.hookMethod(scopedHook(inputStream) {
                before {
                    if (innerDepth != 0) return@before
                    val bytes = it.args[0] as ByteArray
                    if (it.args[1] != 0 || it.args[2] != bytes.size) return@before
                    val filtered = RenderNextFilterPatch.getRenderNextElement(bytes)
                    it.args[0] = filtered
                    it.args[2] = filtered.size
                }
            })
        }
    }
}
