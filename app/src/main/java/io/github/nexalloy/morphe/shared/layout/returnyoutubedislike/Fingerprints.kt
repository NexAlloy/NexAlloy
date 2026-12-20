/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3075
 *
 * Original hard forked code:
 * https://github.com/ReVanced/revanced-patches/commit/724e6d61b2ecd868c1a9a37d465a688e83a74799
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 */

package io.github.nexalloy.morphe.shared.layout.returnyoutubedislike

import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchFirst
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.shared.misc.litho.relayout.COMPONENT_HOST_CLASS
import io.github.nexalloy.morphe.string

internal const val YOGA_NATIVE_CLASS = "Lcom/facebook/yoga/YogaNative;"

internal object EndpointServiceNameFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PROTECTED, AccessFlags.FINAL),
    parameters = listOf(),
    returnType = "L",
    filters = listOf(
        string("serviceName"),
        fieldAccess(
            opcode = Opcode.IGET_OBJECT,
            definingClass = "this",
            type = "Ljava/lang/String;"
        )
    )
)

internal object DislikeFingerprint : Fingerprint(
    name = "<init>", // Public or protected constructor depending on the app version.
    returnType = "V",
    filters = listOf(
        string("like/dislike")
    )
)

internal object RequestParameterCheckFingerprint : Fingerprint(
    definingClass = { DislikeFingerprint().declaredClass!!.superClass!!.descriptor },
    accessFlags = listOf(AccessFlags.PROTECTED, AccessFlags.FINAL),
    parameters = listOf(),
    filters = listOf(
        // playlistId
        fieldAccess(
            opcode = Opcode.IGET_OBJECT,
            type = "Ljava/lang/String;"
        ),
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            smali = "Ljava/lang/String;->isEmpty()Z"
        ),
        // videoId
        fieldAccess(
            opcode = Opcode.IGET_OBJECT,
            type = "Ljava/lang/String;"
        )
    )
)

internal object LikeEndpointParserFingerprint : Fingerprint(
    definingClass = { DislikeFingerprint().declaredClass!!.superClass!!.descriptor },
    returnType = "V",
    filters = listOf(
        fieldAccess(
            opcode = Opcode.SGET_OBJECT,
            location = MatchFirst()
        ),
        fieldAccess(
            opcode = Opcode.IPUT_OBJECT,
            definingClass = "this"
        ),
        string("")
    )
)

internal object ComponentHostSetContentDescriptionFingerprint : Fingerprint(
    definingClass = COMPONENT_HOST_CLASS,
    name = "setContentDescription",
    returnType = "V",
    parameters = listOf("Ljava/lang/CharSequence;")
)

internal object YogaSetWidthFingerprint : Fingerprint(
    definingClass = "Lcom/facebook/yoga/YogaNodeJNIBase;",
    returnType = "V",
    parameters = listOf("F"),
    filters = listOf(
        fieldAccess(
            opcode = Opcode.IGET_WIDE,
            definingClass = "this",
            type = "J"
        ),
        methodCall(
            definingClass = YOGA_NATIVE_CLASS,
            name = "jni_YGNodeStyleSetWidthJNI",
        )
    )
)

internal val endpointServiceNameField = findFieldDirect {
    EndpointServiceNameFingerprint.instructionMatches.last().instruction.fieldRef!!
}

internal val voteVideoIdField = findFieldDirect {
    RequestParameterCheckFingerprint.instructionMatches.last().instruction.fieldRef!!
}

internal val voteTargetField = findFieldDirect {
    LikeEndpointParserFingerprint.instructionMatches[1].instruction.fieldRef!!
}

internal val yogaNodePointerField = findFieldDirect {
    YogaSetWidthFingerprint.instructionMatches.first().instruction.fieldRef!!
}
