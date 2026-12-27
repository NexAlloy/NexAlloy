package io.github.nexalloy.morphe.youtube.layout.sponsorblock

import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterLast
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.InstructionLocation.MatchBeforeImmediately
import io.github.nexalloy.morphe.InstructionLocation.MatchBeforeWithin
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.OpcodesFilter
import io.github.nexalloy.morphe.ResourceType
import io.github.nexalloy.morphe.checkCast
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.opcode
import io.github.nexalloy.morphe.resourceLiteral
import io.github.nexalloy.morphe.youtube.shared.LayoutConstructorFingerprint
import io.github.nexalloy.morphe.youtube.shared.SeekbarFingerprint

internal object AppendTimeFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf(
        "Ljava/lang/CharSequence;", "Ljava/lang/CharSequence;", "Ljava/lang/CharSequence;"
    ),
    filters = OpcodesFilter.opcodesToFilters(
        Opcode.INVOKE_VIRTUAL,
        Opcode.MOVE_RESULT_OBJECT,
        Opcode.IGET_OBJECT,
        Opcode.IGET_OBJECT,
        Opcode.CHECK_CAST,
        Opcode.INVOKE_VIRTUAL,
        Opcode.MOVE_RESULT_OBJECT,
        Opcode.INVOKE_STATIC,
        Opcode.MOVE_RESULT,
    ),
)

internal object ControlsOverlayFingerprint : Fingerprint(
    classFingerprint = LayoutConstructorFingerprint,
    returnType = "V",
    parameters = listOf(),
    filters = listOf(
        resourceLiteral(ResourceType.ID, "inset_overlay_view_layout"),
        checkCast("Landroid/widget/FrameLayout;", MatchAfterWithin(20))
    )
)

internal object RectangleFieldInvalidatorFingerprint : Fingerprint(
    classFingerprint = SeekbarFingerprint,
    returnType = "V",
    parameters = emptyList(),
    filters = listOf(
        methodCall(name = "invalidate"),
        fieldAccess(type = "Landroid/graphics/Rect;", location = MatchBeforeImmediately())
    )
)

val SponsorBarRect = findFieldDirect {
    RectangleFieldInvalidatorFingerprint.instructionMatches.last().instruction.fieldRef!!
}

val seekbarOnDrawFingerprint = findMethodDirect {
    SeekbarFingerprint().declaredClass!!.findMethod {
        matcher {
            name = "onDraw"
        }
    }.single()
}

// The first Rect.set in onDraw uses the rounded thickness as bottom - top.
// The next rectangle supplies the left and right edges, not the thickness.
internal val seekbarThicknessRect = findFieldDirect {
    Fingerprint(
        classFingerprint = SeekbarFingerprint,
        name = "onDraw",
        filters = listOf(
            methodCall(smali = "Ljava/lang/Math;->round(F)I"),
            methodCall(smali = "Landroid/graphics/Rect;->set(IIII)V"),
            fieldAccess(smali = "Landroid/graphics/Rect;->right:I", location = MatchBeforeImmediately()),
            fieldAccess(smali = "Landroid/graphics/Rect;->left:I", location = MatchBeforeImmediately()),
            fieldAccess(type = "Landroid/graphics/Rect;", location = MatchBeforeImmediately()),
            fieldAccess(definingClass = "this", type = "Landroid/graphics/Rect;", location = MatchBeforeImmediately())
        )
    ).instructionMatches.last().instruction.fieldRef!!
}

// NexAlloy: only the last drawCircle uses the seekbar's own thumb paint.
// Some versions insert a null check between the field read and the call.
internal val seekbarThumbPaint = findFieldDirect {
    Fingerprint(
        classFingerprint = SeekbarFingerprint,
        name = "onDraw",
        filters = listOf(
            methodCall(name = "drawCircle", location = MatchAfterLast()),
            fieldAccess(
                definingClass = "this", opcode = Opcode.IGET_OBJECT,
                type = "Landroid/graphics/Paint;", location = MatchBeforeWithin(1)
            )
        )
    ).instructionMatches.last().instruction.fieldRef!!
}

internal object AdProgressTextViewVisibilityFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("Z"),
    filters = listOf(
        fieldAccess(
            opcode = Opcode.IGET_OBJECT,
            type = "Ljava/lang/Object;"
        ),
        opcode(opcode = Opcode.CHECK_CAST, location = MatchAfterWithin(4)),
    ),
    custom = {
        addInvoke {
            descriptor =
                "Lcom/google/android/libraries/youtube/ads/player/ui/AdProgressTextView;->setVisibility(I)V"
        }
    }
)

val AdProgressTextField = findFieldDirect {
    AdProgressTextViewVisibilityFingerprint.instructionMatches[0].instruction.fieldRef!!
}
