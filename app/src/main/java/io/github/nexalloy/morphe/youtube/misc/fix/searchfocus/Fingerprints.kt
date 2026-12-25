/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/5895
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.misc.fix.searchfocus

import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.literal
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.opcode

/**
 * Constructor of the toolbar controller, which reads if the server delays the updates of the toolbar,
 * and then the delay of the updates.
 * 20.51 and newer.
 */
@RequireAppVersion(minVersion = "20.51.000")
internal object ToolbarDelayedUpdatesFingerprint : Fingerprint(
    name = "<init>",
    returnType = "V",
    filters = listOf(
        // If the updates of the toolbar are delayed.
        literal(0x40011b6b),
        methodCall(
            parameters = listOf("I"),
            returnType = "Z",
            location = MatchAfterWithin(2)
        ),
        opcode(Opcode.MOVE_RESULT, location = MatchAfterImmediately()),
        // NexAlloy: the controller stores the result before reading the delay.
        fieldAccess(
            definingClass = "this",
            type = "Z",
            opcode = Opcode.IPUT_BOOLEAN,
            location = MatchAfterImmediately()
        ),
        // Delay of the updates.
        literal(0x40041b6c, location = MatchAfterImmediately())
    )
)

@get:RequireAppVersion(minVersion = "20.51.000")
internal val toolbarDelayedUpdatesField = findFieldDirect {
    ToolbarDelayedUpdatesFingerprint.instructionMatches[3].instruction.fieldRef!!
}
