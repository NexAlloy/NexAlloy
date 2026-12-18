/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/5877
 * https://github.com/MorpheApp/morphe-patches/pull/6375
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.misc.litho.filter

import io.github.nexalloy.FingerprintNotApplicableException
import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.Match
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.findMethodListDirect
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.shared.misc.proto.RenderNextEnablementCheckFingerprint
import io.github.nexalloy.morphe.string
import org.luckypray.dexkit.DexKitBridge

/**
 * toString of the spacing above and below a list item, which the lists add with an item decoration.
 * Not available on 20.29 and older.
 */
@RequireAppVersion(minVersion = "20.30.000")
internal object DividerInfoToStringFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Ljava/lang/String;",
    parameters = listOf(),
    filters = listOf(string("DividerInfo(topPadding="))
)

/**
 * Returns the spacing of a list item, or null if the item has no spacing.
 */
@RequireAppVersion(minVersion = "20.30.000")
internal object DividerInfoLookupFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = { DividerInfoToStringFingerprint().declaredClass!!.descriptor },
    parameters = listOf("Ljava/lang/Object;"),
    filters = listOf(methodCall(definingClass = "Ljava/util/HashMap;", name = "get"))
)

/**
 * Passes the bytes of an element to the RenderNext enablement check.
 *
 * @param checkClass The class of the method of [RenderNextEnablementCheckFingerprint].
 * @param checkName The name of the method of [RenderNextEnablementCheckFingerprint].
 */
internal fun renderNextEnablementCheckCallFingerprint(checkClass: String, checkName: String) = Fingerprint(
    filters = listOf(
        // The input stream of the bytes of the element.
        methodCall(
            opcode = Opcode.INVOKE_STATIC,
            parameters = listOf("[B", "I", "I", "Z")
        ),
        methodCall(
            opcode = Opcode.INVOKE_STATIC,
            definingClass = checkClass,
            name = checkName,
            returnType = "Z",
            location = MatchAfterWithin(2)
        )
    )
)

context(_: DexKitBridge)
private fun renderNextStreamCalls(): List<Match> {
    val check = RenderNextEnablementCheckFingerprint()
    if (check.paramTypes.first().descriptor == "[B") {
        throw FingerprintNotApplicableException("RenderNext checks the element bytes directly")
    }
    return renderNextEnablementCheckCallFingerprint(check.declaredClass!!.descriptor, check.name).matchAll()
}

internal val renderNextCheckCallers = findMethodListDirect {
    renderNextStreamCalls().map { it.method }
}

internal val renderNextInputStream = findMethodDirect {
    renderNextStreamCalls().map { it.instructionMatches.first().instruction.methodRef!! }.distinct().single()
}
