/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/5697
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.misc.sectionlist

import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterLast
import io.github.nexalloy.morphe.InstructionLocation.MatchFirst
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.anyInstruction
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.opcode
import io.github.nexalloy.morphe.string

/**
 * A method of the controller of a section list, such as the list of the comments panel.
 */
internal object SectionListControllerFingerprint : Fingerprint(
    filters = listOf(
        string("Number of sectionList models must be equal to the number of section states")
    )
)

/**
 * Creates the controller of a section list. The match is the write of the list view,
 * a View field in 21.49 and older and a RecyclerView field in 21.50+.
 */
internal object SectionListControllerConstructorFingerprint : Fingerprint(
    classFingerprint = SectionListControllerFingerprint,
    name = "<init>",
    filters = listOf(
        anyInstruction(
            fieldAccess(opcode = Opcode.IPUT_OBJECT, type = "Landroid/view/View;"),
            fieldAccess(opcode = Opcode.IPUT_OBJECT, type = "Landroid/support/v7/widget/RecyclerView;")
        ),
        opcode(Opcode.RETURN_VOID, MatchAfterLast())
    )
)

internal val listViewField = findFieldDirect {
    SectionListControllerConstructorFingerprint.instructionMatches.first().instruction.fieldRef!!
}

/**
 * Refreshes a section list. If the list has a reload continuation, as the comments have
 * for their sort order, the list is reloaded with it.
 * The first match reads the reload continuation type, the second checks that the list has
 * a continuation of the type, and the last reloads the list with it.
 */
internal object SectionListRefreshFingerprint : Fingerprint(
    classFingerprint = SectionListControllerFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC),
    returnType = "V",
    parameters = listOf(),
    filters = listOf(
        opcode(opcode = Opcode.SGET_OBJECT, location = MatchFirst()),
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            parameters = listOf("L"),
            returnType = "Z",
            location = MatchAfterImmediately()
        ),
        opcode(opcode = Opcode.MOVE_RESULT, location = MatchAfterImmediately()),
        opcode(opcode = Opcode.IF_EQZ, location = MatchAfterImmediately()),
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            parameters = listOf(),
            returnType = "V",
            location = MatchAfterImmediately()
        )
    )
)

internal val reloadContinuationType = findFieldDirect {
    SectionListRefreshFingerprint.instructionMatches.first().instruction.fieldRef!!
}

internal val hasContinuationMethod = findMethodDirect {
    SectionListRefreshFingerprint.instructionMatches[1].instruction.methodRef!!
}

internal val reloadMethod = findMethodDirect {
    SectionListRefreshFingerprint.instructionMatches.last().instruction.methodRef!!
}
