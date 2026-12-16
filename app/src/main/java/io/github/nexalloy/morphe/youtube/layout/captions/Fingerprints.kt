package io.github.nexalloy.morphe.youtube.layout.captions

import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.StrictQuery
import io.github.nexalloy.morphe.accessFlags
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.findMethodListDirect
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findFieldListDirect
import io.github.nexalloy.morphe.InstructionLocation.MatchFirst
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.opcode
import io.github.nexalloy.morphe.parameters
import io.github.nexalloy.morphe.string
import io.github.nexalloy.morphe.youtube.misc.playertype.PlayerTypeFingerprint
import org.luckypray.dexkit.DexKitBridge
import org.luckypray.dexkit.result.ClassData
import org.luckypray.dexkit.result.FieldData
import org.luckypray.dexkit.result.MethodData

private object SubtitleManagerFingerprintClassFingerprint : Fingerprint(
    returnType = "Z",
    parameters = listOf("L", "Landroid/view/accessibility/CaptioningManager;"),
    filters = listOf(
        fieldAccess("Ljava/util/concurrent/TimeUnit;->SECONDS:Ljava/util/concurrent/TimeUnit;"),
        methodCall("Landroid/view/accessibility/CaptioningManager;->isEnabled()Z"),
    ),
    custom = {
        accessFlags(AccessFlags.STATIC)
    }
)

internal object SubtitleManagerFingerprint : Fingerprint(
    classFingerprint = SubtitleManagerFingerprintClassFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("L"),
    filters = listOf(
        fieldAccess(opcode = Opcode.IGET, type = "I", location = MatchFirst()),
        string(""),
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            parameters = listOf(),
            returnType = "Z"
        ),
        opcode(opcode = Opcode.IF_EQZ, location = MatchAfterWithin(3))
    )
)

val subtitleTrackIsDisableOptionMethod = findMethodDirect {
    SubtitleManagerFingerprint.instructionMatches[2].instruction.methodRef!!
}

internal object SubtitleManagerForcedTrackFingerprint : Fingerprint(
    classFingerprint = SubtitleManagerFingerprintClassFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("L"),
    filters = listOf(
        fieldAccess(opcode = Opcode.IGET_BOOLEAN, type = "Z"),
        opcode(Opcode.IF_EQZ, location = MatchAfterImmediately()),
        fieldAccess(opcode = Opcode.IGET, type = "I", location = MatchAfterImmediately()),
        opcode(Opcode.IF_LTZ, location = MatchAfterImmediately())
    )
)
val captionSelectionReasonField = findFieldDirect {
    SubtitleManagerFingerprint.instructionMatches[0].instruction.fieldRef!!
}
val forcedCaptionTrackField = findFieldDirect {
    SubtitleManagerForcedTrackFingerprint.instructionMatches[0].instruction.fieldRef!!
}
val forcedCaptionOwnerFields = findFieldListDirect {
    val match = SubtitleManagerForcedTrackFingerprint.match()
    val forced = match.instructionMatches[0]
    var receiver = forced.instruction.registers[1]
    val thisRegister = SubtitleManagerFingerprint.instructionMatches[0].instruction.registers[1] - 1
    val fields = mutableListOf<FieldData>()
    var before = forced.index
    while (receiver != thisRegister) {
        val producer = match.method.instructions.take(before).last {
            it.opcode == Opcode.IGET_OBJECT.ordinal && it.registers[0] == receiver
        }
        fields += producer.fieldRef!!
        receiver = producer.registers[1]
        before = producer.index
    }
    fields.reversed()
}

/** Name of the captions overlay. */
internal object CaptionsOverlayNameFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Ljava/lang/String;",
    parameters = emptyList(),
    filters = listOf(string("player_overlay_caption"))
)

/** Player state given to each player overlay to decide if it is shown. */
@RequireAppVersion("20.29.000")
internal object PlayerOverlayStateToStringFingerprint : Fingerprint(
    name = "toString",
    returnType = "Ljava/lang/String;",
    filters = listOf(string("watchDynamicLayoutState;isVrActive;isInlineActive;isPipActive"))
)

/** Creates the player state and asks an overlay if it is shown. More than one overlay layout does this. */
@StrictQuery
private object PlayerOverlayVisibilityFingerprint : Fingerprint(
    filters = listOf(
        methodCall(definingClass = { PlayerOverlayStateToStringFingerprint().declaredClass!!.descriptor }, name = "<init>"),
        methodCall(
            opcode = Opcode.INVOKE_INTERFACE,
            parameters = { listOf(PlayerOverlayStateToStringFingerprint().declaredClass!!.descriptor) },
            returnType = "Z",
            location = MatchAfterImmediately()
        )
    )
)

@get:RequireAppVersion("20.29.000")
internal val overlayStateGates = findMethodListDirect {
    PlayerOverlayVisibilityFingerprint.matchAll().map { it.method }
}

@get:RequireAppVersion("20.29.000")
internal val overlayPipActive = findFieldDirect {
    val constructor = PlayerOverlayVisibilityFingerprint.matchAll().first()
        .instructionMatches.first().instruction.methodRef!!
    // The state lists isPipActive last, after isVrActive and isInlineActive.
    check(constructor.parameters.drop(1) == listOf("Z", "Z", "Z"))
    constructor.instructions.filter { it.opcode == Opcode.IPUT_BOOLEAN.opCode }
        .single { it.registers[0] == it.registers[1] + 4 }.fieldRef!!
}

/** Asks an overlay if it is shown for the player type, which can be picture-in-picture. */
@RequireAppVersion(maxVersion = "21.41.000")
internal object PlayerTypeOverlayVisibilityFingerprint : Fingerprint(
    definingClass = "Lcom/google/android/apps/youtube/app/common/player/overlay/YouTubePlayerOverlaysLayout;",
    returnType = "Z",
    filters = listOf(
        methodCall(
            opcode = Opcode.INVOKE_INTERFACE,
            parameters = { listOf(PlayerTypeFingerprint().parameters.single()) },
            returnType = "Z"
        ),
        opcode(Opcode.MOVE_RESULT, location = MatchAfterImmediately())
    )
)

// NexAlloy: the overlay can be wrapped. Hook the concrete implementations of the interface call
// and consult the overlay name on the receiver, as the captions view is not the receiver itself.
private fun DexKitBridge.overlayImplementations(call: MethodData): List<MethodData> {
    val owner = call.declaredClass!!.descriptor
    fun implementsOverlay(type: ClassData): Boolean = type.descriptor == owner ||
            type.interfaces.any(::implementsOverlay) || type.superClass?.let(::implementsOverlay) == true
    return findMethod {
        matcher {
            name = call.name
            paramTypes(call.paramTypes.single().name)
            returnType = "boolean"
            not { accessFlags(AccessFlags.ABSTRACT.modifier) }
        }
    }.filter { implementsOverlay(it.declaredClass!!) }.also { check(it.isNotEmpty()) }
}

@get:RequireAppVersion("20.29.000")
internal val overlayStateChecks = findMethodListDirect {
    val call = PlayerOverlayVisibilityFingerprint.matchAll()
        .map { it.instructionMatches[1].instruction.methodRef!! }.distinctBy { it.descriptor }.single()
    overlayImplementations(call)
}

@get:RequireAppVersion(maxVersion = "21.41.000")
internal val overlayPlayerTypeChecks = findMethodListDirect {
    overlayImplementations(PlayerTypeOverlayVisibilityFingerprint.instructionMatches.first().instruction.methodRef!!)
}

/** Attaches an overlay view if the player type gate allows the overlay. YouTube 21.28 to 21.40. */
private fun overlayAttachFingerprint(indexed: Boolean) = Fingerprint(
    classFingerprint = PlayerTypeOverlayVisibilityFingerprint,
    returnType = if (indexed) "I" else "V",
    parameters = {
        val overlay = PlayerTypeOverlayVisibilityFingerprint().parameters.single()
        if (indexed) listOf(overlay, "Landroid/view/View;", "Landroid/view/View;", "I")
        else listOf(overlay, "Landroid/view/View;")
    },
    filters = listOf(
        methodCall(reference = { PlayerTypeOverlayVisibilityFingerprint() }),
        methodCall(name = "removeView", parameters = listOf("Landroid/view/View;")),
        methodCall(name = "addView", parameters = buildList {
            add("Landroid/view/View;")
            if (indexed) add("I")
            add("Landroid/view/ViewGroup\$LayoutParams;")
        })
    )
)

@get:RequireAppVersion("21.28.000", "21.41.000")
internal val overlayAttachMethods = findMethodListDirect {
    listOf(false, true).map { overlayAttachFingerprint(it).match().method }
}

// The auto captions hook already resolves the track class on both sides of 21.02.
@StrictQuery
internal object CaptionTrackEventFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf("L"),
    filters = listOf(
        fieldAccess(opcode = Opcode.IGET_OBJECT, type = { subtitleTrackIsDisableOptionMethod().declaredClass!!.descriptor }),
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            definingClass = "this",
            parameters = { listOf(subtitleTrackIsDisableOptionMethod().declaredClass!!.descriptor) },
            returnType = "V",
            location = MatchAfterImmediately()
        )
    )
)

internal val currentCaptionTrack = findFieldDirect {
    val type = subtitleTrackIsDisableOptionMethod().declaredClass!!.descriptor
    CaptionTrackEventFingerprint().declaredClass!!.fields.single { it.typeSign == type }
}

internal val setCaptionTrack = findMethodDirect {
    CaptionTrackEventFingerprint.instructionMatches.last().instruction.methodRef!!
}
