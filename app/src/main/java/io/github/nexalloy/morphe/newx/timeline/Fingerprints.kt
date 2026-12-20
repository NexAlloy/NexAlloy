/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.timeline

import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.constructorParameterIndex
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findFieldFromToString
import io.github.nexalloy.morphe.findMethodListDirect
import io.github.nexalloy.morphe.string
import org.luckypray.dexkit.DexKitBridge

private object NewXTimelineSuccessClassFingerprint : Fingerprint(
    definingClass = "Lcom/x/urt/",
    filters = listOf(string("Success(timelineType="), string(", timelineItems=")),
)

internal object NewXTimelineSuccessFingerprint : Fingerprint(
    classFingerprint = NewXTimelineSuccessClassFingerprint,
    name = "<init>",
    parameters = listOf("L", "L", "L", "Z", "Z"),
    returnType = "V",
)

internal object ContextualPostModel : Fingerprint(
    definingClass = "Lcom/x/models/",
    name = "toString",
    strings = listOf("ContextualPost(canonicalPost=", ", tweetInterstitial=", ", mediaVisibilityResults="),
)

private fun DexKitBridge.guardedPostFields() = listOf(
    ContextualPostModel().findFieldFromToString(", tweetInterstitial="),
    ContextualPostModel().findFieldFromToString(", mediaVisibilityResults="),
)

internal val ContextualPostConstructors = findMethodListDirect {
    Fingerprint(
        classFingerprint = ContextualPostModel,
        name = "<init>",
        filters = guardedPostFields().map { field ->
            fieldAccess(opcode = Opcode.IPUT_OBJECT, reference = { field })
        }
    ).matchAll(2..2).map { it.method }.sortedBy { it.descriptor }
}

internal val ContextualPostGateIndices: DexKitBridge.() -> List<Int> = {
    val fields = guardedPostFields()
    ContextualPostConstructors().flatMap { constructor ->
        fields.map(constructor::constructorParameterIndex).also { check(it.distinct().size == fields.size) }
    }
}
