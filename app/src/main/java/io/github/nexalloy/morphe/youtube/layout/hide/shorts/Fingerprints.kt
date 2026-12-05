package io.github.nexalloy.morphe.youtube.layout.hide.shorts

import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.ResourceType
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.literal
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.opcode
import io.github.nexalloy.morphe.resourceLiteral
import io.github.nexalloy.morphe.string

internal object ShortsBottomBarContainerFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("Landroid/view/View;", "Landroid/os/Bundle;"),
    filters = listOf(
        string("r_pfvc"),
        resourceLiteral(ResourceType.ID, "bottom_bar_container"),
        methodCall(name = "getHeight"),
        opcode(Opcode.MOVE_RESULT)
    )
)

internal object ShortsExperimentalPlayerFeatureFlagFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Z",
    parameters = listOf(),
    filters = listOf(
        literal(45677719L)
    )
)


internal object RenderNextUIFeatureFlagFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Z",
    parameters = listOf(),
    filters = listOf(
        literal(45649743L)
    )
)

internal object DoubleTapToLikeLogicFingerprint : Fingerprint(
    returnType = "Z",
    parameters = listOf("Landroid/view/MotionEvent;"),
    filters = listOf(
        literal(255),
        methodCall("Landroid/view/MotionEvent;->getEventTime()J"),
        methodCall("Ljava/lang/Math;->hypot(DD)D"),
        fieldAccess(
            opcode = Opcode.IGET_BOOLEAN,
            definingClass = "this",
            location = MatchAfterWithin(25)
        ),
        opcode(Opcode.IF_EQZ, location = MatchAfterWithin(5))
    )
)

val isDoubleTapField = findFieldDirect {
    DoubleTapToLikeLogicFingerprint.instructionMatches[3].instruction.fieldRef!!
}

/**
 * 21.23+
 */
@RequireAppVersion(minVersion = "21.23.000")
internal object ReelSequenceControllerClassFingerprint : Fingerprint(
    filters = listOf(
        string("Request is already in flight")
    )
)

/**
 * 21.23+
 *
 * Handles a ReelWatchSequenceResponse, the first parameter, before the Shorts are added.
 * Runs the commands of the response, then adds the Shorts on the executor.
 * 21.42+ has an additional boolean parameter.
 */
@RequireAppVersion(minVersion = "21.23.000")
internal object ReelSequenceResponseFingerprint : Fingerprint(
    classFingerprint = ReelSequenceControllerClassFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    filters = listOf(
        methodCall(
            definingClass = "Ljava/util/Iterator;",
            name = "hasNext"
        ),
        methodCall(
            definingClass = "Ljava/util/concurrent/Executor;",
            name = "execute"
        )
    )
)

/**
 * 20.26 - 21.22
 */
@RequireAppVersion(maxVersion = "21.23.000")
internal object ReelSequenceResponseLegacyFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf(
        "L",
        "J",
        $$"Lcom/google/android/libraries/youtube/reel/internal/pager/ReelSequenceController$PendingContinuation;"
    ),
    filters = listOf(
        methodCall(
            definingClass = "Ljava/util/Iterator;",
            name = "hasNext"
        ),
        methodCall(
            definingClass = "Ljava/util/concurrent/Executor;",
            name = "execute"
        )
    )
)
