/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.layout.dearrow

import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.parameters
import io.github.nexalloy.morphe.shared.misc.glide.GlideRequestBuilderIntoFingerprint
import io.github.nexalloy.morphe.shared.misc.litho.relayout.LithoTextDrawableGetTextItemsFingerprint
import java.lang.reflect.Modifier
import org.luckypray.dexkit.result.MethodData

/**
 * Checks if the Litho text drawable handles a touch event, which is only if the event is inside
 * the bounds of the text: if a clickable span can be tapped, or a long clickable span is pressed.
 */
internal object LithoTextDrawableShouldHandleTouchEventFingerprint : Fingerprint(
    classFingerprint = LithoTextDrawableGetTextItemsFingerprint,
    returnType = "Z",
    parameters = listOf("Landroid/view/MotionEvent;"),
    filters = listOf(
        methodCall(
            definingClass = "this",
            parameters = listOf("Landroid/view/MotionEvent;"),
            returnType = "Z"
        ),
        methodCall(
            definingClass = "this",
            parameters = listOf("Landroid/view/MotionEvent;"),
            returnType = "Z",
            location = MatchAfterWithin(5)
        )
    )
)

/**
 * Handles a touch event of the Litho text drawable, and taps the clickable span at the event.
 */
internal object LithoTextDrawableOnTouchEventFingerprint : Fingerprint(
    classFingerprint = LithoTextDrawableGetTextItemsFingerprint,
    returnType = "Z",
    parameters = listOf("Landroid/view/MotionEvent;", "Landroid/view/View;"),
    filters = listOf(
        methodCall(smali = "Landroid/text/style/ClickableSpan;->onClick(Landroid/view/View;)V")
    )
)

/**
 * Loads an image source of a RenderNext image paint unit, in the background. From 21.38 the last parameter
 * is if the loading can wait until the paint unit is drawn. The paint unit keeps the source that it loaded,
 * and does not load it again. Before 21.12 the paint unit does not keep it.
 */
@RequireAppVersion("21.12.000")
internal object ImagePaintUnitLoadImageFingerprint : Fingerprint(
    interfaces = listOf("Landroid/graphics/drawable/Drawable\$Callback;"),
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    filters = listOf(
        methodCall(definingClass = "Landroid/content/Context;", name = "getApplicationContext"),
        methodCall(definingClass = "Ljava/util/concurrent/ExecutorService;", name = "execute")
    )
) {
    override fun matchesMethod(method: MethodData): Boolean {
        val parameters = method.parameters
        val fields = method.declaredClass!!.fields
        return (parameters.size == 2 || parameters.size == 3 && parameters[2] == "Z")
                && parameters[0] == "Landroid/content/Context;"
                && fields.any { it.typeSign == $$"Landroid/widget/ImageView$ScaleType;" }
                && fields.any { !Modifier.isStatic(it.modifiers) && it.typeSign == parameters[1] }
    }
}

// The paint unit can keep a pending source, that it loads when it's drawn.
@get:RequireAppVersion("21.12.000")
internal val loadedImageSource = findFieldDirect {
    val load = ImagePaintUnitLoadImageFingerprint()
    val owner = load.declaredClass!!
    val source = load.parameters[1]
    val pending = owner.methods.filter {
        !Modifier.isStatic(it.modifiers) && it.returnType?.descriptor == "V" &&
                it.parameters.take(2) == load.parameters.take(2)
    }.flatMap { method ->
        method.instructions.filter { it.opcode == Opcode.IPUT_OBJECT.opCode }
            .mapNotNull { it.fieldRef }.filter { it.typeSign == source }.map { it.name }
    }.toSet()
    owner.fields.single { !Modifier.isStatic(it.modifiers) && it.typeSign == source && it.name !in pending }
}

// The Glide target of the paint unit, which keeps the paint unit that it loads the image of.
@get:RequireAppVersion("21.12.000")
internal val targetPaintUnit = findFieldDirect {
    val owner = ImagePaintUnitLoadImageFingerprint().declaredClass!!
    val target = GlideRequestBuilderIntoFingerprint().parameters.first()
    owner.fields.filterNot { Modifier.isStatic(it.modifiers) }.distinctBy { it.typeSign }
        .mapNotNull { it.type }.filter { type ->
            generateSequence(type) { it.superClass }.any { clazz ->
                clazz.interfaces.any { it.descriptor == target }
            }
        }.flatMap { it.fields }.single { !Modifier.isStatic(it.modifiers) && it.typeSign == owner.descriptor }
}
