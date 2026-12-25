/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * Original hard forked code:
 * https://github.com/ReVanced/revanced-patches/commit/724e6d61b2ecd868c1a9a37d465a688e83a74799
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 */

package io.github.nexalloy.morphe.youtube.misc.fix.playbackspeed

import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterLast
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.literal
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.opcode

/**
 * This method is usually used to set the initial speed (1.0x) when playback starts from the feed.
 * For some reason, in the latest YouTube, it is invoked even after the video has already started.
 */
internal object PlaybackSpeedInFeedsFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("L"),
    filters = listOf(
        opcode(Opcode.IGET),
        literal(1000, opcodes = listOf(Opcode.MUL_INT_LIT16), MatchAfterImmediately()),
        fieldAccess(
            opcode = Opcode.IGET_WIDE,
            definingClass = "this",
            type = "J",
            location = MatchAfterImmediately()
        ),
        literal(-1, opcodes = listOf(Opcode.CONST_WIDE_16), MatchAfterImmediately()),
        opcode(Opcode.CMP_LONG, MatchAfterImmediately()),
        opcode(Opcode.IF_EQZ, MatchAfterImmediately()),
        opcode(Opcode.IF_LEZ, MatchAfterImmediately()),
        opcode(Opcode.SUB_LONG_2ADDR, MatchAfterImmediately()),
        fieldAccess(
            opcode = Opcode.IGET,
            type = "F",
            location = MatchAfterLast()
        ),
        methodCall(parameters = listOf("F"), returnType = "V", location = MatchAfterImmediately())
    )
)

internal val applyFeedPlaybackSpeed = findMethodDirect {
    PlaybackSpeedInFeedsFingerprint.instructionMatches.last().instruction.methodRef!!
}
