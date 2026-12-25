/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/907
 *
 * Original hard forked code:
 * https://github.com/ReVanced/revanced-patches/commit/724e6d61b2ecd868c1a9a37d465a688e83a74799
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 */

package io.github.nexalloy.morphe.youtube.misc.fix.backtoexitgesture

import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.literal
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.opcode
import io.github.nexalloy.morphe.opcodeEnum
import io.github.nexalloy.morphe.string
import org.luckypray.dexkit.result.MethodData

/**
 * Sets the content of a feed, and restores its scroll position.
 * The last match is the call that scrolls to the top if there is no position to restore.
 */
@RequireAppVersion(minVersion = "21.51.000")
internal object ScrollPositionFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf("L", "L", "Landroid/os/Bundle;", "Z", "Z", "Z"),
    filters = listOf(
        string("scroll_position"),
        methodCall(opcode = Opcode.INVOKE_VIRTUAL, parameters = listOf(), returnType = "V")
    )
)

/**
 * 21.50 and older.
 */
@RequireAppVersion(maxVersion = "21.51.000")
internal object ScrollPositionLegacyFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PROTECTED, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("Landroid/os/Bundle;"),
    filters = listOf(
        opcode(Opcode.IF_NEZ),
        methodCall(opcode = Opcode.INVOKE_DIRECT, location = MatchAfterImmediately()),
        string("scroll_position")
    )
)

/**
 * Back pressed in the feed, when there is no pane left to go back to.
 * Scrolls the feed to the top, and returns whether back was handled.
 *
 * The first match is the call that scrolls. Its interface has several implementations
 * that do the same, but this method is the only caller.
 */
internal object RecyclerViewTopScrollingCallingMethodFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Z",
    parameters = listOf(),
    filters = listOf(
        methodCall(
            opcode = Opcode.INVOKE_INTERFACE,
            returnType = "V",
            parameters = listOf(),
        ),
        literal(45359224L, location = MatchAfterWithin(5))
    )
)

@get:RequireAppVersion(minVersion = "21.51.000")
internal val scrollToTop = findMethodDirect {
    ScrollPositionFingerprint.instructionMatches[1].instruction.methodRef!!
}

@get:RequireAppVersion(maxVersion = "21.51.000")
internal val scrollToTopLegacy = findMethodDirect {
    ScrollPositionLegacyFingerprint.instructionMatches[1].instruction.methodRef!!
}

private fun MethodData.recyclerCall() = instructions.first {
    it.opcodeEnum == Opcode.INVOKE_VIRTUAL &&
        it.methodRef?.declaredClass?.descriptor == "Landroid/support/v7/widget/RecyclerView;"
}.methodRef!!

@get:RequireAppVersion(minVersion = "21.51.000")
internal val scrollRecycler = findMethodDirect { scrollToTop().recyclerCall() }

@get:RequireAppVersion(maxVersion = "21.51.000")
internal val scrollRecyclerLegacy = findMethodDirect { scrollToTopLegacy().recyclerCall() }
