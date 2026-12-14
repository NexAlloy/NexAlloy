/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/5776
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.misc.fix.imagegradient

import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.StringComparisonType
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.newInstance
import io.github.nexalloy.morphe.opcode
import io.github.nexalloy.morphe.string

/**
 * Drawable of the images of the Litho elements, with rounded corners, a border and a gradient over the image.
 */
internal object BorderImageProcessorDrawableFingerprint : Fingerprint(
    name = "draw",
    returnType = "V",
    parameters = listOf("Landroid/graphics/Canvas;"),
    filters = listOf(
        string("BorderImageProcessorDrawable", StringComparisonType.CONTAINS)
    )
)

/**
 * Draws the image in the shape of the image (a circle, a rectangle, a rounded rectangle or a path),
 * and then the gradient over the image in the same shape, with the same paint. Each shape has the
 * same four reads of the gradient.
 */
internal object BorderImageProcessorDrawShapesFingerprint : Fingerprint(
    classFingerprint = BorderImageProcessorDrawableFingerprint,
    accessFlags = listOf(AccessFlags.PRIVATE, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("Landroid/graphics/Canvas;"),
    filters = listOf(
        newInstance("Landroid/graphics/BitmapShader;"),
        // Paint of the image.
        methodCall(
            smali = "Landroid/graphics/Paint;->setShader(Landroid/graphics/Shader;)Landroid/graphics/Shader;",
            location = MatchAfterWithin(10)
        ),
        // Holder of the gradient, and the gradient of the circle.
        fieldAccess(
            opcode = Opcode.IGET_OBJECT,
            definingClass = "this"
        ),
        opcode(Opcode.IF_EQZ, location = MatchAfterImmediately()),
        fieldAccess(
            opcode = Opcode.IGET_OBJECT,
            type = "Landroid/graphics/LinearGradient;",
            location = MatchAfterImmediately()
        ),
        // Gradients of the rectangle, the rounded rectangle and the path.
        fieldAccess(
            opcode = Opcode.IGET_OBJECT,
            type = "Landroid/graphics/LinearGradient;"
        ),
        fieldAccess(
            opcode = Opcode.IGET_OBJECT,
            type = "Landroid/graphics/LinearGradient;"
        ),
        fieldAccess(
            opcode = Opcode.IGET_OBJECT,
            type = "Landroid/graphics/LinearGradient;"
        )
    )
)

internal val imageGradientHolderField = findFieldDirect {
    BorderImageProcessorDrawShapesFingerprint.instructionMatches[2].instruction.fieldRef!!
}

internal val imageGradientField = findFieldDirect {
    BorderImageProcessorDrawShapesFingerprint.instructionMatches[4].instruction.fieldRef!!
}
