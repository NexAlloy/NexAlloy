/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/5080
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.misc.fix.location

import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.findMethodListDirect
import io.github.nexalloy.morphe.literal
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.opcode
import org.luckypray.dexkit.result.ClassData

/**
 * Country of the requests, which is the stored country if the server enables it,
 * and otherwise the Location setting, the country of the SIM card or the country of the language.
 * 21.16 and newer.
 */
@RequireAppVersion(minVersion = "21.16.000")
internal object RequestCountryFingerprint : Fingerprint(
    returnType = "Ljava/lang/String;",
    filters = listOf(
        // If the stored country is used.
        literal(0x40017fdb),
        // Stored country.
        literal(0x107fcb, location = MatchAfterWithin(5)),
        methodCall(
            parameters = listOf("I"),
            returnType = "I",
            location = MatchAfterImmediately()
        ),
        opcode(Opcode.MOVE_RESULT, location = MatchAfterImmediately())
    )
)

@get:RequireAppVersion(minVersion = "21.16.000")
internal val requestCountryMethods = findMethodListDirect {
    val called = RequestCountryFingerprint.instructionMatches[2].instruction.methodRef!!
    val owner = called.declaredClass!!.descriptor
    fun implementsOwner(type: ClassData): Boolean =
        type.descriptor == owner || type.interfaces.any(::implementsOwner) ||
            type.superClass?.let(::implementsOwner) == true
    findMethod {
        matcher {
            name = called.name
            paramTypes("int")
            returnType = "int"
            not { accessFlags(AccessFlags.ABSTRACT.modifier) }
        }
    }.filter { implementsOwner(it.declaredClass!!) }.also { check(it.isNotEmpty()) }
}
