/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.misc.fix.delayedping

import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.checkCast
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.literal
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.opcode
import io.github.nexalloy.morphe.string

/**
 * Listener of a response, which a delayed ping gets with a null result.
 * 21.28 - 21.31 check that the result is not null.
 */
@RequireAppVersion(minVersion = "21.28.000", maxVersion = "21.32.000")
internal object DelayedPingResponseListenerFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf("Ljava/lang/Object;"),
    filters = listOf(
        // NexAlloy: the other cases of this merged listener must still run.
        fieldAccess(opcode = Opcode.IGET, type = "I", definingClass = "this"),
        literal(2),
        opcode(Opcode.IF_EQ, location = MatchAfterImmediately()),
        checkCast("Ljava/lang/Void;"),
        methodCall(
            definingClass = "Ljava/lang/Object;",
            name = "getClass",
            location = MatchAfterImmediately()
        ),
        fieldAccess(opcode = Opcode.IGET_OBJECT, definingClass = "this", location = MatchAfterImmediately()),
        opcode(Opcode.CHECK_CAST, location = MatchAfterImmediately()),
        methodCall(opcode = Opcode.INVOKE_VIRTUAL, parameters = listOf("Ljava/lang/Object;"),
            returnType = "V", location = MatchAfterImmediately()),
        string("crash_report_id")
    )
)

@get:RequireAppVersion(minVersion = "21.28.000", maxVersion = "21.32.000")
internal val responseCase = findFieldDirect {
    DelayedPingResponseListenerFingerprint.instructionMatches[0].instruction.fieldRef!!
}

@get:RequireAppVersion(minVersion = "21.28.000", maxVersion = "21.32.000")
internal val responseCallback = findFieldDirect {
    DelayedPingResponseListenerFingerprint.instructionMatches[5].instruction.fieldRef!!
}

@get:RequireAppVersion(minVersion = "21.28.000", maxVersion = "21.32.000")
internal val deliverResponse = findMethodDirect {
    DelayedPingResponseListenerFingerprint.instructionMatches[7].instruction.methodRef!!
}
