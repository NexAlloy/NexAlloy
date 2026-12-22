/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3075
 *
 * Original hard forked code:
 * https://github.com/ReVanced/revanced-patches/commit/724e6d61b2ecd868c1a9a37d465a688e83a74799
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 */

package io.github.nexalloy.morphe.youtube.layout.returnyoutubedislike

import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.newInstance
import io.github.nexalloy.morphe.opcode
import org.luckypray.dexkit.result.MethodData

/**
 * Measures an animated number that RenderNext draws, such as the like count of the player, 21.25+.
 */
@RequireAppVersion(minVersion = "21.31.000")
internal object RenderNextRollingNumberMeasureFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL, AccessFlags.BRIDGE, AccessFlags.SYNTHETIC),
    returnType = "Landroid/util/Size;",
    filters = listOf(
        methodCall(definingClass = "this", returnType = "L"),
        methodCall(smali = "Ljava/lang/Math;->max(FF)F"),
        methodCall(returnType = "Ljava/lang/String;", parameters = listOf()),
        // Measures the text of the number.
        methodCall(returnType = "F", parameters = listOf("Ljava/lang/String;")),
        opcode(Opcode.MOVE_RESULT, location = MatchAfterImmediately()),
        methodCall(smali = "Ljava/lang/Math;->max(FF)F"),
        methodCall(smali = "Ljava/lang/Math;->ceil(D)D"),
        newInstance("Landroid/util/Size;")
    )
)

/**
 * Draws an animated number in the center of the bounds of its RenderNext paint unit, 21.31+.
 * The drawable of Litho draws its number with the same code.
 */
@RequireAppVersion(minVersion = "21.31.000")
internal object RenderNextRollingNumberDrawFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("Landroid/graphics/Canvas;"),
    filters = listOf(
        methodCall(smali = "Landroid/graphics/Bitmap;->getWidth()I"),
        methodCall(smali = "Ljava/lang/Math;->max(FF)F"),
        opcode(Opcode.MOVE_RESULT, location = MatchAfterImmediately()),
        methodCall(smali = "Landroid/graphics/Canvas;->drawBitmap(Landroid/graphics/Bitmap;FFLandroid/graphics/Paint;)V")
    )
) {
    override fun matchesMethod(method: MethodData) =
        method.declaredClass!!.superClass?.descriptor != "Landroid/graphics/drawable/Drawable;"
}

@get:RequireAppVersion(minVersion = "21.31.000")
internal val measureNumber = findMethodDirect {
    RenderNextRollingNumberMeasureFingerprint.instructionMatches[3].instruction.methodRef!!
}

@get:RequireAppVersion(minVersion = "21.31.000")
internal val numberTextPaint = findFieldDirect {
    measureNumber().declaredClass!!.fields.single { it.typeSign == "Landroid/text/TextPaint;" }
}

@get:RequireAppVersion(minVersion = "21.31.000")
internal val numberBitmap = findFieldDirect {
    RenderNextRollingNumberDrawFingerprint().declaredClass!!.fields.single {
        it.typeSign == "Landroid/graphics/Bitmap;"
    }
}
