/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/7228
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.misc.fix.offlinestartup

import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.literal
import io.github.nexalloy.morphe.methodCall

/**
 * Gives what the last group of startup tasks waits for: the first video that plays, or a timeout.
 * Only some kinds of first pages are waited for. For all others an already completed result is returned.
 */
internal object StartupTasksWaitFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "L",
    parameters = listOf("L"),
    filters = listOf(
        // Kind of the first page, from the startup state.
        methodCall(parameters = listOf("I"), returnType = "I"),
        literal(3, location = MatchAfterWithin(5)),
        // Timeout.
        fieldAccess(smali = "Ljava/util/concurrent/TimeUnit;->SECONDS:Ljava/util/concurrent/TimeUnit;"),
        methodCall(
            parameters = listOf("J", "Ljava/util/concurrent/TimeUnit;", "L", "L"),
            returnType = "L"
        )
    )
)

internal val firstPageMethod = findMethodDirect {
    StartupTasksWaitFingerprint.instructionMatches.first().instruction.methodRef!!
}
