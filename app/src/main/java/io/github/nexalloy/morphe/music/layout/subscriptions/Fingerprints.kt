/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/7098
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.music.layout.subscriptions

import io.github.nexalloy.AllowAbstract
import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.music.misc.browse.BrowseRequestCallsFingerprint
import io.github.nexalloy.morphe.opcode

/**
 * Sends a request for other rows of an open page. The parameters are the request,
 * the reader of the rows ([ContinuationRowsReaderFingerprint]) and the callback.
 */
internal object ContinuationRequestFingerprint : Fingerprint(
    definingClass = {
        BrowseRequestCallsFingerprint.instructionMatches.first().instruction.methodRef!!.declaredClass!!.descriptor
    },
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("L", "L", "L"),
    filters = listOf(
        // The request.
        opcode(Opcode.CHECK_CAST),
        // Wraps the callback.
        opcode(Opcode.NEW_INSTANCE)
    )
)

/** Reads the rows of the response, and adds them to the response. */
internal object ContinuationRowsReaderFingerprint : Fingerprint(
    definingClass = { ContinuationRequestFingerprint().paramTypes[1].descriptor },
    isStatic = false,
    returnType = "V",
    parameters = listOf("Ljava/lang/Object;")
)

/**
 * Lets the list of the page read its rows, in the reader of the lists.
 * The first filter is the field with the list.
 */
internal object ListRowsReaderFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Ljava/lang/Object;",
    parameters = listOf("L"),
    filters = listOf(
        fieldAccess(opcode = Opcode.IGET_OBJECT, definingClass = "this"),
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            parameters = listOf("L"),
            returnType = "Ljava/lang/Object;",
            location = MatchAfterImmediately()
        )
    ),
    superclass = {
        ContinuationRowsReaderFingerprint().declaredClass!!.descriptor
    }
)

/** Refreshes the list like pulling it down, with its reload continuation. Does nothing if it has none. */
internal object RefreshListFingerprint : Fingerprint(
    definingClass = { ListRowsReaderFingerprint.instructionMatches.first().instruction.fieldRef!!.type.descriptor },
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = emptyList(),
    filters = listOf(
        fieldAccess(opcode = Opcode.IGET_OBJECT, definingClass = "this"),
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            definingClass = "this",
            parameters = listOf("L", "L"),
            returnType = "V",
            location = MatchAfterWithin(8)
        ),
        opcode(Opcode.RETURN_VOID, location = MatchAfterImmediately())
    )
)

/** Hands the response to the callback of the request. */
internal object ContinuationCallbackFingerprint : Fingerprint(
    definingClass = {
        ContinuationRequestFingerprint.instructionMatches.last().instruction.classRef!!.descriptor
    },
    returnType = "V",
    parameters = listOf("Ljava/lang/Object;"),
    filters = listOf(
        methodCall(
            opcode = Opcode.INVOKE_INTERFACE,
            parameters = listOf("Ljava/lang/Object;"),
            returnType = "V"
        )
    )
)

internal val rowsList = findFieldDirect {
    ListRowsReaderFingerprint.instructionMatches.first().instruction.fieldRef!!
}

@get:AllowAbstract
internal val deliverRows = findMethodDirect {
    ContinuationCallbackFingerprint.instructionMatches.single().instruction.methodRef!!
}
