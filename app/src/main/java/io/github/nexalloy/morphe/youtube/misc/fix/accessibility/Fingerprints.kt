package io.github.nexalloy.morphe.youtube.misc.fix.accessibility

import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.ResourceType
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.literal
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.opcode
import io.github.nexalloy.morphe.resourceLiteral

private const val BOTTOM_UI_CONTAINER =
    "Lcom/google/android/apps/youtube/app/common/ui/bottomui/BottomUiContainer;"

@RequireAppVersion(maxVersion = "21.23.000")
internal object CaptionTextViewConstructorFingerprint : Fingerprint(
    superclass = "Landroid/view/View;",
    name = "<init>",
    parameters = listOf("Landroid/content/Context;"),
    filters = listOf(
        resourceLiteral(ResourceType.ID, "subtitle_window_identifier"),
        opcode(Opcode.RETURN_VOID)
    )
)

@RequireAppVersion("20.51.00", "21.42.000")
internal object TouchDelegateConstructorFingerprint : Fingerprint(
    superclass = "Landroid/view/TouchDelegate;",
    name = "<init>",
    parameters = listOf("Lcom/facebook/litho/ComponentHost;")
)

/**
 * 21.30+
 */
@RequireAppVersion("21.30.000", "21.42.000")
internal object TouchExplorationHoverEventFingerprint : Fingerprint(
    classFingerprint = TouchDelegateConstructorFingerprint,
    name = "onTouchExplorationHoverEvent",
    returnType = "Z",
    parameters = listOf("Landroid/view/MotionEvent;")
)

@RequireAppVersion("20.51.00", "21.25.000")
internal object BottomUiKeyboardVisibilityFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf("L"),
    filters = listOf(
        literal(45731499L),
        opcode(Opcode.IGET_BOOLEAN, MatchAfterWithin(10)),
        opcode(Opcode.IF_EQ, MatchAfterWithin(2)),
        opcode(Opcode.MOVE, MatchAfterImmediately()),
        opcode(Opcode.GOTO, MatchAfterImmediately()),
        literal(8, opcodes = listOf(Opcode.CONST_16), MatchAfterImmediately()),
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            smali = "$BOTTOM_UI_CONTAINER->setVisibility(I)V",
            location = MatchAfterImmediately()
        )
    )
)

@RequireAppVersion("20.51.00", "21.25.000")
internal object BottomUiVisibilityGateFingerprint : Fingerprint(
    definingClass = BOTTOM_UI_CONTAINER,
    returnType = "V",
    parameters = listOf("Z"),
    filters = listOf(
        methodCall(smali = "$BOTTOM_UI_CONTAINER->setVisibility(I)V")
    )
)

@get:RequireAppVersion("20.51.00", "21.25.000")
internal val setBottomUiVisibility = findMethodDirect {
    BottomUiKeyboardVisibilityFingerprint.instructionMatches.last().instruction.methodRef!!
}
