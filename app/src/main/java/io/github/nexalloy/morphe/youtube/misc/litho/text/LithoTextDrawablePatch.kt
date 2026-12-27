/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/7133
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.misc.litho.text

import android.graphics.drawable.Drawable
import android.text.Layout
import app.morphe.extension.youtube.patches.utils.LithoTextDrawables
import io.github.nexalloy.createProxy
import io.github.nexalloy.morphe.youtube.interaction.posttranslate.postDrawableLayoutField
import io.github.nexalloy.morphe.youtube.interaction.posttranslate.postDrawableTextField
import io.github.nexalloy.morphe.youtube.interaction.posttranslate.postEnsureMountItems
import io.github.nexalloy.morphe.youtube.interaction.posttranslate.postMountItemAt
import io.github.nexalloy.morphe.youtube.interaction.posttranslate.postMountItemsField
import io.github.nexalloy.morphe.youtube.interaction.posttranslate.postMountItemsSize
import io.github.nexalloy.morphe.youtube.interaction.posttranslate.postMountedContentField
import io.github.nexalloy.patch
import java.util.WeakHashMap

/**
 * Lets the extension find the text drawables of a Litho host, with where they are drawn,
 * and read or change what they draw.
 */
internal val lithoTextDrawablePatch = patch(
    description = "Adds support to read and change the text drawables of Litho hosts."
) {
    // The text drawables are the mounted contents of the hosts,
    // so the contents are read the same way the host reads their texts.
    val ensureMountItems = ::postEnsureMountItems.method
    val mountItemsField = ::postMountItemsField.field
    val size = ::postMountItemsSize.method
    val valueAt = ::postMountItemAt.method
    val content = ::postMountedContentField.field
    val textField = ::postDrawableTextField.field
    val layoutField = ::postDrawableLayoutField.field
    val adapters = WeakHashMap<Drawable, LithoTextDrawables.TextDrawableInterface>()
    LithoTextDrawables.setComponentAdapters({ host ->
        if (!mountItemsField.declaringClass.isInstance(host)) null
        else LithoTextDrawables.ComponentHostInterface {
            ensureMountItems.invoke(host)
            val items = mountItemsField.get(host)
            List(size.invoke(items) as Int) { index -> content.get(valueAt.invoke(items, index)) }
        }
    }, { item ->
        if (item !is Drawable || !textField.declaringClass.isInstance(item)) null
        else adapters.getOrPut(item) {
            item.createProxy { reference ->
                object : LithoTextDrawables.TextDrawableInterface {
                    override fun patch_getLayout() = reference.get()?.let { layoutField.get(it) as? Layout }
                    override fun patch_setLayout(layout: Layout) {
                        reference.get()?.let { layoutField.set(it, layout) }
                    }
                    override fun patch_getText() = reference.get()?.let { textField.get(it) as? CharSequence }
                    override fun patch_setText(text: CharSequence) {
                        reference.get()?.let { textField.set(it, text) }
                    }
                    override fun patch_getDrawable(): Drawable? = reference.get()
                }
            }
        }
    })
}
