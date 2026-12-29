/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/5331
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.misc.fix.litholayout

import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.checkCast
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.findMethodListDirect
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.newInstance
import io.github.nexalloy.morphe.opcode
import io.github.nexalloy.morphe.shared.misc.litho.context.ConversionContextToStringFingerprint
import io.github.nexalloy.morphe.string

internal const val STATE_UPDATE_LOOP_MESSAGE =
    "State update loop during layout detected. Most recent attribution: "

/**
 * Calculates the layout again after a state update. The state updates dispatched while a layout is calculated
 * are counted, and the 50th is reported as a loop, but the layouts go on.
 */
internal object ComponentTreeUpdateStateFingerprint : Fingerprint(
    definingClass = "Lcom/facebook/litho/ComponentTree;",
    returnType = "V",
    parameters = listOf("Z", "Ljava/lang/String;", "Z"),
    filters = listOf(
        string(STATE_UPDATE_LOOP_MESSAGE),
        methodCall(
            opcode = Opcode.INVOKE_STATIC,
            parameters = List(3) { "Ljava/lang/String;" },
            returnType = "Ljava/lang/String;",
            location = MatchAfterWithin(4),
        ),
    ),
)

internal val stateUpdateLoopMessageMethod = findMethodDirect {
    ComponentTreeUpdateStateFingerprint.instructionMatches.last().instruction.methodRef!!
}

/**
 * Creates the component of a collection, such as a horizontal shelf. The server sets how the height
 * of a horizontal collection is found. YouTube 21.15+ can use the height of the first item.
 */
@RequireAppVersion(minVersion = "21.15.000")
internal object CollectionComponentFingerprint : Fingerprint(
    strings = listOf("Span count should be at least 1 for GridCollectionLayout. Provided 0"),
    filters = listOf(
        fieldAccess(
            opcode = Opcode.IGET_OBJECT,
            type = { ConversionContextToStringFingerprint().declaredClass!!.descriptor }
        ),
        // Scroll direction of the collection.
        methodCall(opcode = Opcode.INVOKE_INTERFACE, returnType = "I", parameters = listOf()),
        // How the height is found.
        methodCall(opcode = Opcode.INVOKE_INTERFACE, returnType = "I", parameters = listOf()),
        opcode(Opcode.MOVE_RESULT, location = MatchAfterImmediately())
    )
)

@get:RequireAppVersion(minVersion = "21.15.000")
internal val collectionConversionContext = findFieldDirect {
    CollectionComponentFingerprint.instructionMatches.first().instruction.fieldRef!!
}

@get:RequireAppVersion(minVersion = "21.15.000")
internal val collectionSizingMethods = findMethodListDirect {
    val sizing = CollectionComponentFingerprint.instructionMatches[2].instruction.methodRef!!
    Fingerprint(
        interfaces = listOf(sizing.declaredClass!!.descriptor),
        name = sizing.name,
        parameters = listOf(),
        returnType = "I",
        custom = { not { accessFlags(AccessFlags.ABSTRACT.modifier) } }
    ).matchAll().map { it.method }.also { check(it.isNotEmpty()) }
}

/**
 * RecyclerBinder, which lays out the items of the Litho lists.
 */
internal object RecyclerBinderFingerprint : Fingerprint(
    strings = listOf("Too many retries -- RecyclerView is stuck in layout. Batch size: "),
)

/**
 * Creates the map of the heights of the list items, which the layout threads and the main thread change.
 */
internal object RecyclerBinderConstructorFingerprint : Fingerprint(
    classFingerprint = RecyclerBinderFingerprint,
    name = "<init>",
    filters = listOf(
        newInstance("Ljava/util/HashMap;"),
        methodCall(smali = "Ljava/util/HashMap;-><init>()V", location = MatchAfterWithin(5)),
        fieldAccess(
            opcode = Opcode.IPUT_OBJECT,
            definingClass = "this",
            type = "Ljava/util/Map;",
            location = MatchAfterWithin(5),
        ),
    ),
)

internal val recyclerItemHeightsField = findFieldDirect {
    RecyclerBinderConstructorFingerprint.instructionMatches.last().instruction.fieldRef!!
}

/**
 * Called when a list item is measured, on a layout thread or the main thread. Puts the height of the item
 * in the map of the heights of the list items, unless the map already has another height of the item.
 */
internal object ItemMeasureListenerFingerprint : Fingerprint(
    returnType = "V",
    filters = listOf(
        fieldAccess(reference = recyclerItemHeightsField, opcode = Opcode.IGET_OBJECT),
        methodCall(
            smali = "Ljava/util/Map;->containsKey(Ljava/lang/Object;)Z",
            location = MatchAfterWithin(5),
        ),
        opcode(Opcode.IF_EQZ, location = MatchAfterWithin(5)),
        methodCall(
            smali = "Ljava/util/Map;->get(Ljava/lang/Object;)Ljava/lang/Object;",
            location = MatchAfterWithin(5),
        ),
        checkCast("Ljava/lang/Integer;", location = MatchAfterWithin(5)),
    ),
)

/**
 * Calculates a layout, or waits until the thread that already calculates it is done.
 */
internal object LayoutStateFutureFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    parameters = listOf("I"),
    filters = listOf(
        methodCall(
            opcode = Opcode.INVOKE_STATIC,
            returnType = "Ljava/lang/Object;",
            parameters = listOf("Ljava/util/concurrent/Future;")
        ),
        opcode(Opcode.MOVE_RESULT_OBJECT, location = MatchAfterImmediately()),
        string("FUTURE_TASK_END", location = MatchAfterWithin(15))
    )
)

internal val layoutFutureGet = findMethodDirect {
    LayoutStateFutureFingerprint.instructionMatches.first().instruction.methodRef!!
}

/**
 * Component of the light that is shown over a pressed button, such as the buttons of the playback speed menu.
 * YouTube 21.34+ on Android 13+, for the users of an A/B test.
 */
@RequireAppVersion(minVersion = "21.34.000")
internal object PressLightComponentFingerprint : Fingerprint(
    name = "<init>",
    returnType = "V",
    parameters = listOf(),
    filters = listOf(
        string("Neon")
    )
)

/**
 * Called when the view of the light is mounted. Sets the touch listener that turns on the light.
 */
@RequireAppVersion(minVersion = "21.34.000")
internal object PressLightMountFingerprint : Fingerprint(
    classFingerprint = PressLightComponentFingerprint,
    returnType = "V",
    filters = listOf(
        methodCall(
            opcode = Opcode.INVOKE_DIRECT,
            name = "<init>",
            parameters = listOf("Ljava/lang/Object;", "I")
        ),
        methodCall(
            smali = $$"Landroid/view/View;->setOnTouchListener(Landroid/view/View$OnTouchListener;)V",
            location = MatchAfterImmediately()
        )
    )
)

// The second register of the listener constructor holds the light captured by the listener.
context(_: org.luckypray.dexkit.DexKitBridge)
private fun pressLightType(): String {
    val mount = PressLightMountFingerprint.match()
    val constructor = mount.instructionMatches.first()
    val light = constructor.instruction.registers[1]
    return mount.method.instructions.take(constructor.index).last {
        it.opcode == Opcode.IGET_OBJECT.opCode && it.registers[0] == light
    }.fieldRef!!.typeSign
}

@RequireAppVersion(minVersion = "21.34.000")
internal object PressLightTurnOffFingerprint : Fingerprint(
    definingClass = { pressLightType() },
    returnType = "V",
    parameters = listOf("Landroid/view/View;")
)

context(_: org.luckypray.dexkit.DexKitBridge)
private fun pressListenerClass() =
    PressLightMountFingerprint.instructionMatches.first().instruction.methodRef!!.declaredClass!!

@RequireAppVersion(minVersion = "21.34.000")
internal object PressLightTouchFingerprint : Fingerprint(
    definingClass = { pressListenerClass().descriptor },
    name = "onTouch",
    returnType = "Z",
    parameters = listOf("Landroid/view/View;", "Landroid/view/MotionEvent;")
)

@get:RequireAppVersion(minVersion = "21.34.000")
internal val pressListenerLight = findFieldDirect {
    pressListenerClass().fields.single {
        !java.lang.reflect.Modifier.isStatic(it.modifiers) && it.typeSign == "Ljava/lang/Object;"
    }
}
