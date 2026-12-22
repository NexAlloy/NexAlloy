/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/6375
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.shared.misc.litho.hosts

import app.morphe.extension.shared.patches.LithoHostsPatch
import app.morphe.extension.shared.patches.LithoHostsPatch.LithoHostInterface
import app.morphe.extension.shared.patches.LithoHostsPatch.TextContentInterface
import io.github.nexalloy.patch

/**
 * Lets the extension recognize the Litho hosts and read the texts they draw.
 */
internal val lithoHostsPatch = patch(
    description = "Adds support to read the texts drawn by Litho hosts."
) {
    val content = ComponentHostTextContentFingerprint.method
    val items = TextContentGetTextItemsFingerprint.method
    LithoHostsPatch.LITHO_HOST.register(content.declaringClass) { host ->
        LithoHostInterface { content.invoke(host) }
    }
    // Every Litho text content implements this interface, including mounted text drawables.
    LithoHostsPatch.TEXT_CONTENT.register(items.declaringClass) { text ->
        @Suppress("UNCHECKED_CAST")
        TextContentInterface { items.invoke(text) as List<CharSequence> }
    }
}
