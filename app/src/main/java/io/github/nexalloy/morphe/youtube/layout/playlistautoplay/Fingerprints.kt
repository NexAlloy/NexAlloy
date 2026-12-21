/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/2628
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.layout.playlistautoplay

import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.findMethodListDirect
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.opcode
import io.github.nexalloy.morphe.string
import org.luckypray.dexkit.DexKitBridge
import org.luckypray.dexkit.result.MethodData
import java.lang.reflect.Modifier

internal object NavigationIntentEnumFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.STATIC, AccessFlags.CONSTRUCTOR),
    filters = listOf(
        string("NEXT"),
        string("PREVIOUS"),
        string("AUTOPLAY"),
        string("AUTONAV"),
        string("JUMP"),
        opcode(Opcode.RETURN_VOID),
    ),
    custom = {
        declaredClass { addMethod { name = "<init>"; paramCount(min = 3) } }
    }
)

internal object NavigationIntentWrapperConstructorFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR),
    parameters = { listOf(NavigationIntentEnumFingerprint().declaredClass!!.descriptor, "L", "L") }
)

val navigationIntentField = findFieldDirect {
    val enumType = NavigationIntentEnumFingerprint().declaredClass!!
    NavigationIntentWrapperConstructorFingerprint().declaredClass!!.fields.first { it.type == enumType }
}

val navigationIntentMethods = findMethodListDirect {
    val wrapperType = NavigationIntentWrapperConstructorFingerprint().declaredClass!!.descriptor
    Fingerprint(
        accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
        returnType = "V",
        parameters = listOf(wrapperType)
    ).matchAll().map { it.method }
        .filterNot { Modifier.isAbstract(it.modifiers) }
        .also { require(it.isNotEmpty()) }
}

internal object NavigationPlayerButtonsFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PRIVATE, AccessFlags.FINAL),
    returnType = "V",
    parameters = { listOf(NavigationIntentWrapperConstructorFingerprint().declaredClass!!.descriptor, "Ljava/lang/Runnable;") },
    filters = listOf(
        methodCall(parameters = { listOf(NavigationIntentWrapperConstructorFingerprint().declaredClass!!.descriptor) }, returnType = "Z"),
        methodCall(smali = "Ljava/lang/Runnable;->run()V", location = MatchAfterWithin(3)),
        methodCall(parameters = { listOf(NavigationIntentWrapperConstructorFingerprint().declaredClass!!.descriptor) }, returnType = "V", location = MatchAfterWithin(3))
    )
)

// Follow each intent to its singleton request. Both the history delegate and the
// ordinary navigator are reached from this press handler.
context(_: DexKitBridge)
private fun playerControlPress(intent: String): MethodData {
    val enumType = NavigationIntentEnumFingerprint().declaredClass!!.descriptor
    val wrapper = NavigationIntentWrapperConstructorFingerprint().declaredClass!!
    val enumField = Fingerprint(
        classFingerprint = NavigationIntentEnumFingerprint,
        name = "<clinit>",
        filters = listOf(
            string(intent),
            fieldAccess(type = enumType, opcode = Opcode.SPUT_OBJECT, location = MatchAfterWithin(3))
        )
    ).instructionMatches.last().instruction.fieldRef!!
    val request = Fingerprint(
        definingClass = wrapper.descriptor,
        name = "<clinit>",
        filters = listOf(
            fieldAccess(reference = enumField, opcode = Opcode.SGET_OBJECT),
            methodCall(definingClass = wrapper.descriptor, name = "<init>", location = MatchAfterWithin(1)),
            fieldAccess(type = wrapper.descriptor, opcode = Opcode.SPUT_OBJECT, location = MatchAfterImmediately())
        )
    ).instructionMatches.last().instruction.fieldRef!!
    val navigate = NavigationPlayerButtonsFingerprint.instructionMatches.last().instruction.methodRef!!
    return Fingerprint(
        returnType = "V",
        parameters = emptyList(),
        filters = listOf(
            methodCall(opcode = Opcode.INVOKE_INTERFACE, parameters = emptyList(), returnType = "V"),
            fieldAccess(definingClass = "this", opcode = Opcode.IGET_OBJECT, location = MatchAfterImmediately()),
            fieldAccess(reference = request, opcode = Opcode.SGET_OBJECT),
            // Previous may check availability and seek to the start before invoking the navigator.
            methodCall(reference = navigate)
        ),
        custom = { addUsingField { type = wrapper.name } }
    )()
}

@get:RequireAppVersion(minVersion = "21.15.000")
internal val nextPlayerControl = findMethodDirect { playerControlPress("NEXT") }

@get:RequireAppVersion(minVersion = "21.15.000")
internal val previousPlayerControl = findMethodDirect { playerControlPress("PREVIOUS") }
