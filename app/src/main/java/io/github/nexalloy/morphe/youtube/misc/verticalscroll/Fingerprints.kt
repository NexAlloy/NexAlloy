package io.github.nexalloy.morphe.youtube.misc.verticalscroll

import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.ResourceType
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.literal
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.opcode
import io.github.nexalloy.morphe.resourceLiteral
import io.github.nexalloy.morphe.string

internal object CanScrollVerticallyFingerprint : Fingerprint(
    definingClass = "Landroidx/swiperefreshlayout/widget/SwipeRefreshLayout;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Z",
    parameters = listOf(),
    filters = listOf(
        methodCall(smali = "Landroid/view/View;->canScrollVertically(I)Z"),
        opcode(Opcode.MOVE_RESULT, location = MatchAfterImmediately())
    )
)

val canScrollVerticallyMethod = findMethodDirect {
    CanScrollVerticallyFingerprint.instructionMatches.first().instruction.methodRef!!
}

@RequireAppVersion(minVersion = "21.33.000")
internal object ScrollToRelatedItemsOnVideoEndFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf(),
    filters = listOf(
        literal(45825801L),
        literal(45825802L),
        string("related-items")
    )
)

/**
 * Panel of the related videos of the fullscreen player.
 */
internal object RelatedEndScreenResultsFingerprint : Fingerprint(
    filters = listOf(
        resourceLiteral(ResourceType.LAYOUT, "app_related_endscreen_results")
    )
)

/**
 * Called when the height of the filter bar or of the list of the related videos panel changes.
 * Sets how much of the panel is shown while it peeks.
 */
internal object RelatedVideosPanelLayoutChangeFingerprint : Fingerprint(
    name = "onLayoutChange",
    returnType = "V",
    filters = listOf(
        // The last height of the view.
        fieldAccess(opcode = Opcode.IPUT, definingClass = "this", type = "I"),
        // Moves the panel to its current state.
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            definingClass = { RelatedEndScreenResultsFingerprint().declaredClass!!.descriptor },
            returnType = "V",
            parameters = listOf("I", "Z", "I")
        )
    )
)

/**
 * The second parameter is if the view of the listener is the filter bar.
 */
internal object RelatedVideosPanelLayoutListenerConstructorFingerprint : Fingerprint(
    classFingerprint = RelatedVideosPanelLayoutChangeFingerprint,
    name = "<init>",
    returnType = "V",
    parameters = listOf("L", "Z"),
    filters = listOf(
        fieldAccess(opcode = Opcode.IPUT_BOOLEAN, definingClass = "this")
    )
)

internal val relatedVideosPanelLastHeight = findFieldDirect {
    RelatedVideosPanelLayoutChangeFingerprint.instructionMatches.first().instruction.fieldRef!!
}

/**
 * Handles the "More videos" button of the fullscreen player.
 * Opens the related videos panel only if the panel peeks.
 */
internal object FullscreenMoreVideosButtonFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf("L", "Ljava/util/Map;"),
    filters = listOf(
        // The state of the panel.
        fieldAccess(
            opcode = Opcode.IGET_OBJECT,
            definingClass = { RelatedEndScreenResultsFingerprint().declaredClass!!.descriptor }
        ),
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            returnType = "Z",
            parameters = listOf(),
            location = MatchAfterImmediately()
        ),
        opcode(Opcode.MOVE_RESULT, location = MatchAfterImmediately()),
        // Opens the panel.
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            definingClass = { RelatedEndScreenResultsFingerprint().declaredClass!!.descriptor },
            returnType = "V",
            parameters = listOf("I", "I"),
            location = MatchAfterWithin(4)
        ),
        opcode(Opcode.RETURN_VOID, location = MatchAfterImmediately())
    )
)

val fullscreenMoreVideosPanelStateMethod = findMethodDirect {
    FullscreenMoreVideosButtonFingerprint.instructionMatches[1].instruction.methodRef!!
}
