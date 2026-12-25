/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.misc.fix.likebutton

import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.opcode

internal object LottieAnimationViewTagFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PROTECTED, AccessFlags.FINAL),
    returnType = "V",
    filters = listOf(
        methodCall(
            opcodes = listOf(
                Opcode.INVOKE_INTERFACE,
                Opcode.INVOKE_INTERFACE_RANGE
            ),
            parameters = listOf(),
            returnType = "Ljava/lang/String;"
        ),
        opcode(Opcode.MOVE_RESULT_OBJECT, location = MatchAfterImmediately()),
        methodCall(
            smali = "Lcom/airbnb/lottie/LottieAnimationView;->getTag(I)Ljava/lang/Object;",
            location = MatchAfterWithin(5)
        )
    )
)

private fun animationUrl(native: Boolean) = findMethodDirect {
    val getter = LottieAnimationViewTagFingerprint.instructionMatches.first().instruction.methodRef!!
    Fingerprint(
        interfaces = listOf(getter.declaredClass!!.descriptor),
        name = getter.name,
        accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
        returnType = "Ljava/lang/String;",
        parameters = emptyList(),
    ).matchAll().map { it.method }.single {
        if (native) it.instructions.size > 7 else it.instructions.size < 7
    }
}

internal val nativeAnimationUrl = animationUrl(true)

@get:RequireAppVersion(maxVersion = "21.46.000")
internal val protoAnimationUrl = animationUrl(false)
