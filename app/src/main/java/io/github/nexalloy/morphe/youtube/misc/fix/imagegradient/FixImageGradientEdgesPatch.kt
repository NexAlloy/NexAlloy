/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/5776
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.misc.fix.imagegradient

import android.graphics.BitmapShader
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import app.morphe.extension.youtube.patches.FixImageGradientEdgesPatch
import io.github.nexalloy.ScopedHook
import io.github.nexalloy.patch

/**
 * Litho draws an image with a gradient over it as two drawings with the shape of the image, each with its own
 * anti-aliased edge, and the image shows through the edge of the gradient as a light arc at the rounded corners.
 * RenderNext draws the gradient with the image. An example is the blurred avatar background at the bottom of the
 * feed cards of a newer A/B test.
 */
internal val fixImageGradientEdgesPatch = patch(
    description = "Fixes the light edges at the rounded corners of the images with a gradient, such as the feed cards."
) {
    val holderField = ::imageGradientHolderField.field
    val gradientField = ::imageGradientField.field

    // The gradient is drawn with the image, so each shape skips its own drawing of the gradient.
    // NexAlloy: hide the holder for the rest of this draw so all four shapes skip the
    // second pass. Restore it even if drawing throws, as the drawable is reused.
    val drawScope = ScopedHook { draw ->
        val holder = draw.getObjectExtra("imageGradientHolder") ?: return@ScopedHook
        holderField.set(draw.thisObject, holder)
    }
    drawScope.hookInnerMethod(
        Paint::class.java.getMethod("setShader", Shader::class.java),
        before = {
            val image = it.args[0] as? BitmapShader ?: return@hookInnerMethod
            val drawable = outerParam.thisObject
            val holder = holderField.get(drawable) ?: return@hookInnerMethod
            val gradient = gradientField.get(holder) as? LinearGradient ?: return@hookInnerMethod
            val combined = FixImageGradientEdgesPatch.getImageShader(image, gradient)
            outerParam.setObjectExtra("imageGradientHolder", holder)
            holderField.set(drawable, null)
            it.args[0] = combined
        },
        after = {}
    )
    BorderImageProcessorDrawShapesFingerprint.hookMethod(drawScope)
}
