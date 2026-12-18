package io.github.nexalloy.morphe.youtube.layout.shortsnoresume

import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.StringComparisonType
import io.github.nexalloy.morphe.checkCast
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findClassDirect
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.literal
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.opcode
import io.github.nexalloy.morphe.string

@RequireAppVersion("21.03.00")
internal object UserWasInShortsEvaluateAnchorFingerprint : Fingerprint(
    returnType = "Z",
    filters = listOf(
        literal(1073815471),
        literal(1073815469)
    )
)

/**
 * 21.41+
 */
@RequireAppVersion("21.41.000")
internal object UserWasInShortsEvaluateFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "L",
    parameters = listOf(
        "Ljava/util/function/Supplier;", "L", "Ljava/lang/String;"
    ),
    filters = listOf(
        methodCall(
            opcode = Opcode.INVOKE_DIRECT_RANGE,
            name = "<init>",
            parameters = listOf("L", "Z", "Z", "L", "Z")
        ),
        methodCall(
            opcode = Opcode.INVOKE_DIRECT_RANGE,
            name = "<init>",
            parameters = listOf("L", "L", "L", "L", "L", "Ljava/lang/String;"),
            location = InstructionLocation.MatchAfterWithin(50)
        )
    )
)

/**
 * 21.30 - 21.40
 */
@RequireAppVersion("21.30.000", "21.41.000")
internal object UserWasInShortsEvaluateLegacy2130Fingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "L",
    parameters = listOf(
        "Ljava/util/function/Supplier;", "L"
    ),
    filters = listOf(
        methodCall(
            opcode = Opcode.INVOKE_DIRECT_RANGE,
            name = "<init>",
            parameters = listOf("L", "Z", "Z", "L", "Z")
        ),
        methodCall(
            opcode = Opcode.INVOKE_DIRECT_RANGE,
            name = "<init>",
            parameters = listOf("L", "L", "L", "L", "L", "L", "Ljava/lang/String;"),
            location = InstructionLocation.MatchAfterWithin(50)
        )
    )
)

/**
 * 21.03 - 21.29
 */
@RequireAppVersion(minVersion = "21.03.00", maxVersion = "21.30.000")
internal object UserWasInShortsEvaluateLegacy2103Fingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "L",
    parameters = listOf("Ljava/util/function/Supplier;", "L"),
    filters = listOf(
        methodCall(
            opcode = Opcode.INVOKE_DIRECT_RANGE,
            name = "<init>",
            parameters = listOf("L", "Z", "Z", "L", "Z")
        ),
        methodCall(
            opcode = Opcode.INVOKE_DIRECT_RANGE,
            name = "<init>",
            parameters = listOf("L", "L", "L", "L", "L", "I"),
            location = InstructionLocation.MatchAfterWithin(50)
        )
    )
)

/**
 * 20.02+
 */
@RequireAppVersion("20.02.00", "21.03.00")
internal object UserWasInShortsListenerFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf("Ljava/lang/Object;"),
    filters = listOf(
        checkCast("Ljava/lang/Boolean;"),
        methodCall(smali = "Ljava/lang/Boolean;->booleanValue()Z", location = InstructionLocation.MatchAfterImmediately()),
        opcode(Opcode.MOVE_RESULT, InstructionLocation.MatchAfterImmediately()),
        string("ShortsStartup SetUserWasInShortsListener", StringComparisonType.CONTAINS, InstructionLocation.MatchAfterWithin(30)),
        // NexAlloy: the shared listener also accepts booleans for unrelated actions.
        // Identify the captured receiver cast only by the Shorts startup branch.
        fieldAccess(
            opcode = Opcode.IGET_OBJECT,
            definingClass = "this",
            location = InstructionLocation.MatchAfterWithin(5)
        ),
        checkCast("L", location = InstructionLocation.MatchAfterImmediately())
    )
)

@get:RequireAppVersion("20.02.00", "21.03.00")
internal val shortsListenerReceiverField = findFieldDirect {
    UserWasInShortsListenerFingerprint.instructionMatches[4].instruction.fieldRef!!
}

@get:RequireAppVersion("20.02.00", "21.03.00")
internal val shortsListenerReceiverClass = findClassDirect {
    UserWasInShortsListenerFingerprint.instructionMatches[5].instruction.classRef!!
}
