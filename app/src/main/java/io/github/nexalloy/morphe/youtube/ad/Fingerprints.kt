package io.github.nexalloy.morphe.youtube.ad

import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.SkipTest
import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.OpcodesFilter
import io.github.nexalloy.morphe.ResourceType
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findClassDirect
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.findMethodListDirect
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.opcode
import io.github.nexalloy.morphe.resourceLiteral
import io.github.nexalloy.morphe.string
import io.github.nexalloy.morphe.youtube.shared.BuildClientContextBodyConstructorFingerprint

private val ADD_METHOD_CALL = methodCall(
    opcode = Opcode.INVOKE_VIRTUAL,
    name = "add",
    parameters = listOf("Ljava/lang/Object;"),
    returnType = "Z",
)

@SkipTest /*unused*/
internal object FullScreenEngagementAdContainerFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf(),
    filters = listOf(
        resourceLiteral(ResourceType.ID, "fullscreen_engagement_ad_container"),
        opcode(Opcode.IGET_BOOLEAN),
        ADD_METHOD_CALL,
        ADD_METHOD_CALL,
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            name = "size",
            parameters = listOf(),
            returnType = "I"
        )
    )
)

/**
 * 21.48 and older.
 */
@RequireAppVersion(maxVersion = "21.49.000")
internal object GetPremiumViewFingerprint : Fingerprint(
    definingClass = "Lcom/google/android/apps/youtube/app/red/presenter/CompactYpcOfferModuleView;",
    name = "onMeasure",
    accessFlags = listOf(AccessFlags.PROTECTED, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("I", "I"),
    filters = listOf(
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            definingClass = "this",
            name = "setMeasuredDimension",
            parameters = listOf("I", "I"),
            returnType = "V"
        ),
        opcode(Opcode.RETURN_VOID, MatchAfterImmediately())
    )
)

/**
 * Shows the timely shelf of the player overlay for a single overlay layout.
 * The last match reads the layout field that marks it as a timely shelf layout,
 * which is also read when an A/B flag (21.38+) skips the layout id check.
 */
internal object PlayerOverlayTimelyShelfFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("Ljava/lang/Object;"),
    filters = listOf(
        string("player_overlay_timely_shelf"),
        methodCall(smali = "Ljava/lang/String;->equals(Ljava/lang/Object;)Z", location = MatchAfterWithin(5)),
        opcode(Opcode.MOVE_RESULT, location = MatchAfterImmediately()),
        fieldAccess(opcode = Opcode.IGET_BOOLEAN, type = "Z", location = MatchAfterWithin(5))
    )
)

val playerOverlayTimelyShelfLayoutFlag = findFieldDirect {
    PlayerOverlayTimelyShelfFingerprint.instructionMatches.last().instruction.fieldRef!!
}

/**
 * 21.43+ Shows the timely shelves of the player overlay for all their layouts at once.
 */
@SkipTest
private object PlayerOverlayTimelyShelvesFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("Ljava/lang/Object;"),
    filters = listOf(
        opcode(Opcode.CHECK_CAST),
        fieldAccess(
            type = { playerOverlayTimelyShelfLayoutFlag().declaredClass.descriptor },
            opcodes = listOf(Opcode.IGET_OBJECT)
        ),
        fieldAccess(
            reference = { playerOverlayTimelyShelfLayoutFlag() },
            opcodes = listOf(Opcode.IGET_BOOLEAN),
            location = MatchAfterImmediately()
        )
    )
)

// The batch callback is absent from some APK variants with the single-shelf callback.
@get:RequireAppVersion(minVersion = "21.47.000")
val playerOverlayTimelyShelvesMethods = findMethodListDirect {
    PlayerOverlayTimelyShelvesFingerprint.matchAllOrNull().orEmpty().map { it.method }
}

@get:RequireAppVersion(minVersion = "21.47.000")
val playerOverlayTimelyShelvesMap = findClassDirect {
    PlayerOverlayTimelyShelvesFingerprint.instructionMatches[0].instruction.classRef!!
}

@get:RequireAppVersion(minVersion = "21.47.000")
val playerOverlayTimelyShelvesLayout = findFieldDirect {
    PlayerOverlayTimelyShelvesFingerprint.instructionMatches[1].instruction.fieldRef!!
}

internal object MiniplayerPaidPromotionLabelFingerprint : Fingerprint(
    filters = listOf(
        resourceLiteral(ResourceType.ID, "modern_miniplayer_subtitle_text"),
        methodCall(opcode = Opcode.INVOKE_VIRTUAL, name = "findViewById", location = MatchAfterImmediately()),
        opcode(Opcode.MOVE_RESULT_OBJECT, MatchAfterImmediately())
    )
)

internal object LoadVideoAdsFingerprint : Fingerprint(
    strings = listOf(
        "TriggerBundle doesn't have the required metadata specified by the trigger ",
        "Ping migration no associated ping bindings for activated trigger: ",
    ),
    filters = listOf(
        fieldAccess(opcode = Opcode.IGET, type = "I"),
        methodCall(smali = "Landroid/util/SparseArray;->get(I)Ljava/lang/Object;", location = MatchAfterImmediately())
    )
)

internal object PlayerBytesAdLayoutFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf("L"),
    strings = listOf(
        "Bootstrapped layout construction resulted in non PlayerBytesLayout. PlayerAds count: ",
    )
)

val BuildClientContextIsAutomotive = findMethodDirect {
    BuildClientContextBodyConstructorFingerprint.instructionMatches[1].instruction.methodRef!!
}
@RequireAppVersion(minVersion = "21.25.000")
internal object PlayerBytesAdSchedulingFingerprint : Fingerprint(
    classFingerprint = PlayerBytesAdLayoutFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC),
    returnType = "Lj$/util/Optional;",
    parameters = listOf("L", "L", "Ljava/lang/String;"),
)

val adTriggerCategoryField = findFieldDirect {
    LoadVideoAdsFingerprint.instructionMatches.first().instruction.fieldRef!!
}
