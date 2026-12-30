package io.github.nexalloy.morphe.youtube.layout.captions

import io.github.nexalloy.AllowAbstract
import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.InstructionLocation.MatchFirst
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.ResourceType
import io.github.nexalloy.morphe.newInstance
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findFieldListDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.findMethodListDirect
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.opcode
import io.github.nexalloy.morphe.opcodeEnum
import io.github.nexalloy.morphe.receiverFields
import io.github.nexalloy.morphe.parameters
import io.github.nexalloy.morphe.resourceLiteral
import io.github.nexalloy.morphe.string
import io.github.nexalloy.morphe.youtube.misc.playertype.PlayerTypeFingerprint
import io.github.nexalloy.morphe.youtube.shared.SeekbarFingerprint
import io.github.nexalloy.morphe.youtube.video.information.PlayerInitFingerprint
import java.lang.reflect.Modifier
import org.luckypray.dexkit.DexKitBridge
import org.luckypray.dexkit.result.ClassData
import org.luckypray.dexkit.result.MethodData

private object SubtitleManagerFingerprintClassFingerprint : Fingerprint(
    isStatic = true,
    returnType = "Z",
    parameters = listOf("L", "Landroid/view/accessibility/CaptioningManager;"),
    filters = listOf(
        fieldAccess("Ljava/util/concurrent/TimeUnit;->SECONDS:Ljava/util/concurrent/TimeUnit;"),
        methodCall("Landroid/view/accessibility/CaptioningManager;->isEnabled()Z"),
    )
)

internal object SubtitleManagerFingerprint : Fingerprint(
    classFingerprint = SubtitleManagerFingerprintClassFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("L"),
    filters = listOf(
        // Reason of the track selection: 2 when the caption tracks of a video are loaded
        // and YouTube selects the track itself, other values for the selections of the user.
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

/**
 * Same method as [SubtitleManagerFingerprint]. If no track is selected, the track that the audio track
 * of the video marks as forced is shown anyway: `if (audioTrack.hasForcedTrack && audioTrack.forcedTrackIndex >= 0)`.
 */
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
    match.method.receiverFields(match.instructionMatches.first().instruction)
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
private object PlayerOverlayVisibilityFingerprint : Fingerprint(
    filters = listOf(
        methodCall(
            opcode = Opcode.INVOKE_DIRECT,
            definingClass = { PlayerOverlayStateToStringFingerprint().declaredClass!!.descriptor },
            name = "<init>",
            parameters = listOf("L", "Z", "Z", "Z")
        ),
        methodCall(
            opcode = Opcode.INVOKE_INTERFACE,
            parameters = { listOf(PlayerOverlayStateToStringFingerprint().declaredClass!!.descriptor) },
            returnType = "Z",
            location = MatchAfterImmediately()
        ),
        opcode(Opcode.MOVE_RESULT, location = MatchAfterImmediately())
    )
)

@get:RequireAppVersion("20.29.000")
internal val overlayStateGates = findMethodListDirect {
    PlayerOverlayVisibilityFingerprint.matchAll().map { it.method }
}

// Every overlay layout must pass the same state type. Follow the constructor arguments to
// their respective fields even when the constructor uses locals or moves.
private fun overlayStateField(argument: Int, opcode: Opcode) = findFieldDirect {
    val constructor = PlayerOverlayVisibilityFingerprint.matchAll()
        .map { it.instructionMatches.first().instruction.methodRef!! }.distinct().single()
    check(constructor.paramTypes.first().superClass?.descriptor == "Ljava/lang/Enum;")
    val flow = constructor.registerFlow
    constructor.instructions.single {
        it.opcodeEnum == opcode && flow.isReceiverAt(it, it.register(1)) &&
            flow.parameterIndexAt(it, it.register(0)) == argument
    }.fieldRef!!
}

@get:RequireAppVersion("20.29.000")
internal val overlayLayout = overlayStateField(0, Opcode.IPUT_OBJECT)

@get:RequireAppVersion("20.29.000")
internal val overlayVrActive = overlayStateField(1, Opcode.IPUT_BOOLEAN)

@get:RequireAppVersion("20.29.000")
internal val overlayInlineActive = overlayStateField(2, Opcode.IPUT_BOOLEAN)

@get:RequireAppVersion("20.29.000")
internal val overlayPipActive = overlayStateField(3, Opcode.IPUT_BOOLEAN)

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

// The auto captions hook already resolves the track class on both sides of 21.02.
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
    // The field kept by the setter disambiguates presenters with multiple tracks.
    val setter = setCaptionTrack()
    Fingerprint(filters = listOf(
        fieldAccess(opcode = Opcode.IPUT_OBJECT, definingClass = "this", type = setter.parameters.single())
    )).matchOrNull(setter)!!.instructionMatches.first().instruction.fieldRef!!
}

internal val setCaptionTrack = findMethodDirect {
    CaptionTrackEventFingerprint.instructionMatches.last().instruction.methodRef!!
}

/** Creates a caption selection event with the nonce of its playback. */
internal object CaptionSelectionEventConstructorFingerprint : Fingerprint(
    definingClass = { SubtitleManagerFingerprint().parameters.single() },
    name = "<init>",
    parameters = { listOf(subtitleTrackIsDisableOptionMethod().declaredClass!!.descriptor, "L", "I", "Ljava/lang/String;") },
    filters = listOf(
        fieldAccess(opcode = Opcode.IPUT_OBJECT, definingClass = "this", type = { captionTrackType }),
        fieldAccess(opcode = Opcode.IPUT_OBJECT, definingClass = "this",
            type = "L", location = MatchAfterImmediately()),
        fieldAccess(opcode = Opcode.IPUT_OBJECT, definingClass = "this", type = "Ljava/lang/String;")
    )
)

/**
 * Entry of the caption track selections, which creates the event with the playback nonce
 * of the subtitle manager.
 */
@RequireAppVersion("21.30.000")
internal object CaptionSelectionEventCreatorFingerprint : Fingerprint(
    classFingerprint = SubtitleManagerFingerprintClassFingerprint,
    parameters = { listOf(subtitleTrackIsDisableOptionMethod().declaredClass!!.descriptor, "L", "I") },
    filters = listOf(
        methodCall(definingClass = "this", parameters = emptyList(), returnType = "Ljava/lang/String;"),
        opcode(Opcode.MOVE_RESULT_OBJECT, location = MatchAfterImmediately()),
        methodCall(
            definingClass = { SubtitleManagerFingerprint().parameters.single() },
            name = "<init>",
            location = MatchAfterImmediately()
        )
    )
)

internal val captionEventNonce = findFieldDirect {
    CaptionSelectionEventConstructorFingerprint.instructionMatches.last().instruction.fieldRef!!
}

@get:RequireAppVersion("21.30.000")
internal val captionManagerNonce = findMethodDirect {
    CaptionSelectionEventCreatorFingerprint.instructionMatches.first().instruction.methodRef!!
}

@get:RequireAppVersion("21.30.000")
internal val captionManagerSession = findFieldDirect {
    Fingerprint(filters = listOf(fieldAccess(opcode = Opcode.IGET_OBJECT, definingClass = "this")))
        .matchOrNull(captionManagerNonce())!!.instructionMatches.first().instruction.fieldRef!!
}

@RequireAppVersion("21.30.000")
internal object CaptionCurrentSessionFingerprint : Fingerprint(
    classFingerprint = PlayerInitFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = { captionManagerSession().typeSign },
    parameters = emptyList()
)

/** 21.42+ unwraps a playback session wrapper to the session it wraps. */
@get:RequireAppVersion("21.42.000")
internal val unwrapCaptionSession = findMethodDirect {
    val session = captionManagerSession().typeSign
    Fingerprint(
        isStatic = true,
        returnType = session,
        parameters = listOf(session),
        filters = listOf(
            opcode(Opcode.INSTANCE_OF),
            opcode(Opcode.IF_EQZ, location = MatchAfterImmediately()),
            opcode(Opcode.CHECK_CAST, location = MatchAfterImmediately()),
            methodCall(parameters = emptyList(), returnType = session, location = MatchAfterImmediately())
        )
    ).match().method
}

// A session keeps its controller in fields of the callback interfaces of the controller.
@get:RequireAppVersion("21.30.000")
internal val captionSessionOwners = findFieldListDirect {
    val interfaces = PlayerInitFingerprint().declaredClass!!.interfaces.map { it.descriptor }
    Fingerprint(name = "<init>", interfaces = listOf(captionManagerSession().typeSign))
        .matchAllClasses().flatMap { session ->
            session.fields.filter {
                it.typeSign in interfaces && Modifier.isPublic(it.modifiers) && !Modifier.isStatic(it.modifiers)
            }
        }
}

/**
 * Playback modality of a player. The matched field is the surface of the player view,
 * which is null if no view shows the video.
 */
@RequireAppVersion("21.30.000")
internal object PlaybackModalitySurfaceFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("Z"),
    filters = listOf(
        fieldAccess(opcode = Opcode.IGET_OBJECT, definingClass = "this"),
        opcode(Opcode.IF_EQZ, location = MatchAfterImmediately()),
        string("Error: no UI elements available to display video")
    )
)

@AllowAbstract
@RequireAppVersion("21.30.000")
internal object PlaybackModalitySurfaceViewFingerprint : Fingerprint(
    definingClass = { PlaybackModalitySurfaceFingerprint.instructionMatches.first().instruction.fieldRef!!.typeSign },
    returnType = "Landroid/view/ViewGroup;",
    parameters = emptyList()
)

@RequireAppVersion("21.30.000")
internal object PlayerControllerModalityFingerprint : Fingerprint(
    classFingerprint = PlayerInitFingerprint,
    name = "<init>",
    filters = listOf(
        fieldAccess(
            opcode = Opcode.IPUT_OBJECT,
            definingClass = "this",
            type = { PlaybackModalitySurfaceFingerprint().declaredClass!!.descriptor }
        )
    )
)

@get:RequireAppVersion("21.30.000")
internal val captionPlayerModality = findFieldDirect {
    PlayerControllerModalityFingerprint.instructionMatches.first().instruction.fieldRef!!
}

@get:RequireAppVersion("21.30.000")
internal val captionPlayerSurface = findFieldDirect {
    PlaybackModalitySurfaceFingerprint.instructionMatches.first().instruction.fieldRef!!
}

private val DexKitBridge.captionTrackType
    get() = subtitleTrackIsDisableOptionMethod().declaredClass!!.descriptor

internal val captionEventTrack = findFieldDirect {
    CaptionSelectionEventConstructorFingerprint.instructionMatches[0].instruction.fieldRef!!
}

internal val captionEventSelectionType = findFieldDirect {
    CaptionSelectionEventConstructorFingerprint.instructionMatches[1].instruction.fieldRef!!
}

// NexAlloy: the event constructor gives us the two selection parameters on both sides
// of 20.51, when the manager started forwarding them to a setter with a third argument.
internal object CaptionSelectionFingerprint : Fingerprint(
    classFingerprint = SubtitleManagerFingerprintClassFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = { CaptionSelectionEventConstructorFingerprint().parameters.take(2) }
)

/** Forwards a track and selection reason to the subtitle manager, for the captions menu and button. */
internal object CaptionSelectionFacadeFingerprint : Fingerprint(
    returnType = "V",
    parameters = { CaptionSelectionFingerprint().parameters },
    filters = listOf(
        fieldAccess(opcode = Opcode.IGET_OBJECT, type = { CaptionSelectionFingerprint().declaredClass!!.descriptor }),
        methodCall(reference = { CaptionSelectionFingerprint() }, location = MatchAfterImmediately()),
        opcode(Opcode.RETURN_VOID, location = MatchAfterImmediately())
    )
)

internal val captionSelectionManager = findFieldDirect {
    CaptionSelectionFacadeFingerprint.instructionMatches.first().instruction.fieldRef!!
}

private fun captionSelectionType(name: String) = Fingerprint(
    definingClass = { CaptionSelectionFingerprint().parameters[1] },
    name = "<clinit>",
    filters = listOf(
        string(name),
        methodCall(name = "<init>", location = MatchAfterWithin(5)),
        fieldAccess(opcode = Opcode.SPUT_OBJECT, definingClass = "this",
            type = { CaptionSelectionFingerprint().parameters[1] }, location = MatchAfterImmediately())
    )
)

private val defaultSelection = captionSelectionType("DEFAULT")
private val preferredSelection = captionSelectionType("PREFERRED_TRACK")

/** Selects the track of the captions menu. */
internal object CaptionMenuSelectionFingerprint : Fingerprint(
    classFingerprint = CaptionSelectionFacadeFingerprint,
    returnType = "V",
    parameters = { listOf(captionTrackType) },
    filters = listOf(
        fieldAccess(reference = { preferredSelection.instructionMatches.last().instruction.fieldRef!! }),
        methodCall(reference = { CaptionSelectionFacadeFingerprint() }, location = MatchAfterImmediately()),
        opcode(Opcode.RETURN_VOID, location = MatchAfterImmediately())
    )
)

/**
 * Toggle callback of the captions button. Accepts the native catalog,
 * and selects either its OFF row or a displayable row.
 */
internal object CaptionButtonSelectionFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf("Ljava/util/List;"),
    filters = listOf(
        methodCall(definingClass = "Ljava/util/List;", name = "size"),
        methodCall(definingClass = "Ljava/util/List;", name = "get"),
        fieldAccess(reference = { defaultSelection.instructionMatches.last().instruction.fieldRef!! }),
        methodCall(reference = { CaptionSelectionFacadeFingerprint() }, location = MatchAfterImmediately()),
        fieldAccess(reference = { defaultSelection.instructionMatches.last().instruction.fieldRef!! }),
        methodCall(reference = { CaptionSelectionFacadeFingerprint() }, location = MatchAfterImmediately())
    )
)

/** The native catalog includes the disable and auto-translate pseudo options. */
internal object CaptionTracksManagerDirectTracksFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Ljava/util/List;",
    parameters = emptyList(),
    filters = listOf(string("AUTO_TRANSLATE_CAPTIONS_OPTION"))
)

/** The track manager's default source, without subtitle preference or CC state overrides. */
internal object CaptionTracksManagerDefaultSourceFingerprint : Fingerprint(
    classFingerprint = CaptionTracksManagerDirectTracksFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = { captionTrackType },
    parameters = emptyList()
)

internal val captionCatalog = findFieldDirect {
    // The forced track lookup starts at the same catalog.
    forcedCaptionOwnerFields().first().also {
        check(it.typeSign == CaptionTracksManagerDirectTracksFingerprint().declaredClass!!.descriptor)
    }
}

internal val selectedCaptionTrack = findFieldDirect {
    Fingerprint(filters = listOf(
        fieldAccess(reference = { captionEventTrack() }),
        fieldAccess(opcode = Opcode.IPUT_OBJECT, definingClass = "this", type = { captionTrackType },
            location = MatchAfterWithin(3))
    )).matchOrNull(SubtitleManagerFingerprint())!!.instructionMatches.last().instruction.fieldRef!!
}

private fun DexKitBridge.captionLanguageAccess(legacy: Boolean) = Fingerprint(
    filters = listOf(
        string("DISABLE_CAPTIONS_OPTION"),
        if (legacy) methodCall(definingClass = "this", parameters = emptyList(),
            returnType = "Ljava/lang/String;", location = MatchAfterImmediately())
        else fieldAccess(opcode = Opcode.IGET_OBJECT, definingClass = "this",
            type = "Ljava/lang/String;", location = MatchAfterImmediately())
    )
).matchOrNull(subtitleTrackIsDisableOptionMethod())!!.instructionMatches.last().instruction

private fun DexKitBridge.captionVssAccess(legacy: Boolean) = Fingerprint(
    definingClass = captionTrackType,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Z",
    parameters = emptyList(),
    filters = listOf(
        if (legacy) methodCall(definingClass = "this", parameters = emptyList(), returnType = "Ljava/lang/String;")
        else fieldAccess(opcode = Opcode.IGET_OBJECT, definingClass = "this", type = "Ljava/lang/String;"),
        string("t", location = if (legacy) MatchAfterWithin(1) else MatchAfterImmediately()),
        methodCall(smali = "Ljava/lang/String;->startsWith(Ljava/lang/String;)Z", location = MatchAfterImmediately())
    )
).match().instructionMatches.first().instruction

// Before 21.02 the class is abstract and uses getters.
@get:RequireAppVersion(maxVersion = "21.02.000")
@get:AllowAbstract
internal val captionLanguageLegacy = findMethodDirect { captionLanguageAccess(true).methodRef!! }

@get:RequireAppVersion(maxVersion = "21.02.000")
@get:AllowAbstract
internal val captionVssLegacy = findMethodDirect { captionVssAccess(true).methodRef!! }

@get:RequireAppVersion("21.02.000")
internal val captionLanguage = findFieldDirect { captionLanguageAccess(false).fieldRef!! }

@get:RequireAppVersion("21.02.000")
internal val captionVss = findFieldDirect { captionVssAccess(false).fieldRef!! }

internal object DefaultCaptionTrackFingerprint : Fingerprint(
    classFingerprint = SubtitleManagerFingerprintClassFingerprint,
    returnType = { captionTrackType },
    parameters = emptyList(),
    filters = listOf(methodCall("Landroid/view/accessibility/CaptioningManager;->isEnabled()Z"))
)

/** When a video loads and captions are enabled, the default track is selected. */
internal object SubtitleManagerDefaultTrackGateFingerprint : Fingerprint(
    classFingerprint = SubtitleManagerFingerprintClassFingerprint,
    returnType = "V",
    filters = listOf(
        methodCall(reference = { SubtitleManagerFingerprintClassFingerprint() }),
        opcode(Opcode.MOVE_RESULT, MatchAfterImmediately()),
        opcode(Opcode.IF_EQZ, MatchAfterWithin(5)),
        opcode(Opcode.NEW_INSTANCE, MatchAfterImmediately()),
        methodCall(reference = { DefaultCaptionTrackFingerprint() }, location = MatchAfterImmediately())
    )
)

internal val captionEnabled = findMethodDirect {
    SubtitleManagerDefaultTrackGateFingerprint.instructionMatches.first().instruction.methodRef!!
}

/** Caption tracks of the current playback. */
internal val captionPlayback = findFieldDirect {
    Fingerprint(
        classFingerprint = SubtitleManagerFingerprintClassFingerprint,
        returnType = "Ljava/util/List;",
        parameters = emptyList(),
        filters = listOf(
            fieldAccess(opcode = Opcode.IGET_OBJECT, definingClass = "this",
                type = { SubtitleManagerDefaultTrackGateFingerprint().parameters.first() })
        )
    ).match().instructionMatches.first().instruction.fieldRef!!
}

internal object EngagementPanelHeaderFingerprint : Fingerprint(
    isStatic = true,
    returnType = "V",
    parameters = listOf("Landroid/view/ViewGroup;", "L"),
    filters = listOf(
        resourceLiteral(ResourceType.ID, "panel_header"),
        resourceLiteral(ResourceType.ID, "close_button"),
        resourceLiteral(ResourceType.ID, "panel_subheader"),
    )
)

internal object SeekbarOnLayoutFingerprint : Fingerprint(
    classFingerprint = SeekbarFingerprint,
    name = "onLayout",
    returnType = "V",
    parameters = listOf("Z", "I", "I", "I", "I"),
)

internal object SeekbarOnTouchEventFingerprint : Fingerprint(
    classFingerprint = SeekbarFingerprint,
    name = "onTouchEvent",
    returnType = "Z",
    parameters = listOf("Landroid/view/MotionEvent;"),
)

internal object PreferredCaptionsTrackFingerprint : Fingerprint(
    classFingerprint = DefaultCaptionTrackFingerprint,
    // 21.23+ also has a method without parameters that returns the default track.
    // 21.49+ adds a parameter.
    returnType = "V",
    filters = listOf(
        methodCall(reference = { DefaultCaptionTrackFingerprint() }),
        opcode(Opcode.MOVE_RESULT_OBJECT, location = MatchAfterImmediately())
    )
)

internal object SetSubtitleTrackFingerprint : Fingerprint(
    classFingerprint = SubtitleManagerFingerprintClassFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    filters = listOf(
        // 21.40+ removed the "setSubtitleTrack name:%s languageCode:%s ..." log string,
        // but the Throwable used for the log statement remains.
        newInstance("Ljava/lang/Throwable;")
    )
)

internal object CaptionTracksManagerAutoTranslateTracksFingerprint : Fingerprint(
    classFingerprint = CaptionTracksManagerDirectTracksFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Ljava/util/List;",
    parameters = listOf(),
    filters = listOf(
        // Url of the source caption track.
        fieldAccess(
            opcode = Opcode.IGET_OBJECT,
            type = "Ljava/lang/String;"
        ),
        methodCall(
            smali = "Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;",
            location = MatchAfterImmediately()
        ),
        string("&tlang=", location = MatchAfterImmediately())
    )
)

internal val captionTrackUrl = findFieldDirect {
    CaptionTracksManagerAutoTranslateTracksFingerprint.instructionMatches[0].instruction.fieldRef!!
}

internal object CaptionTrackBuilderBuildFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "L",
    parameters = listOf(),
    filters = listOf(
        // Display name.
        fieldAccess(
            opcode = Opcode.IGET_OBJECT,
            definingClass = "this",
            type = "Ljava/lang/CharSequence;"
        ),
        string(" languageCode"),
        string(" vssId"),
        string(" url")
    )
)

internal val captionBuilderLabel = findFieldDirect {
    CaptionTrackBuilderBuildFingerprint.instructionMatches[0].instruction.fieldRef!!
}

internal object CaptionTrackBuilderCopyConstructorFingerprint : Fingerprint(
    classFingerprint = CaptionTrackBuilderBuildFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR),
    parameters = listOf("L"),
    filters = listOf(
        fieldAccess(
            opcode = Opcode.IPUT_OBJECT,
            definingClass = "this",
            type = "Ljava/lang/CharSequence;"
        )
    )
)

internal class CaptionTrackBuilderSetterFingerprint(nullValueMessage: String) : Fingerprint(
    classFingerprint = CaptionTrackBuilderBuildFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("Ljava/lang/String;"),
    filters = listOf(
        string(nullValueMessage)
    )
)

internal val captionSetLanguage = CaptionTrackBuilderSetterFingerprint("Null languageCode")
internal val captionSetUrl = CaptionTrackBuilderSetterFingerprint("Null url")
internal val captionSetVss = CaptionTrackBuilderSetterFingerprint("Null vssId")

internal object CaptionTracksManagerTranslationSourceFingerprint : Fingerprint(
    classFingerprint = CaptionTracksManagerDirectTracksFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Ljava/util/List;",
    parameters = listOf(),
    filters = listOf(
        // Caption metadata.
        fieldAccess(opcode = Opcode.IGET_OBJECT, definingClass = "this"),
        // Current audio track.
        fieldAccess(opcode = Opcode.IGET_OBJECT, definingClass = "this"),
        opcode(Opcode.IF_EQZ, location = MatchAfterImmediately()),
        // Source of the translation language.
        methodCall(opcode = Opcode.INVOKE_DIRECT, definingClass = "this", parameters = listOf("L")),
        opcode(Opcode.MOVE_RESULT_OBJECT, location = MatchAfterImmediately()),
        // Indices of the general translation sources.
        fieldAccess(opcode = Opcode.IGET_OBJECT, location = MatchAfterWithin(4)),
        methodCall(smali = "Ljava/util/List;->iterator()Ljava/util/Iterator;", location = MatchAfterImmediately()),
        methodCall(smali = "Ljava/lang/Integer;->intValue()I", location = MatchAfterWithin(7)),
        // Caption track indices of the current audio track.
        fieldAccess(opcode = Opcode.IGET_OBJECT, location = MatchAfterWithin(1)),
        methodCall(smali = "Ljava/util/List;->contains(Ljava/lang/Object;)Z", location = MatchAfterImmediately()),
        // Caption tracks.
        fieldAccess(opcode = Opcode.IGET_OBJECT, location = MatchAfterWithin(2)),
        methodCall(name = "get", parameters = listOf("I"), returnType = "Ljava/lang/Object;",
            location = MatchAfterImmediately()),
        // Converts the caption track metadata to a caption track.
        methodCall(opcode = Opcode.INVOKE_DIRECT, definingClass = "this", parameters = listOf("L"),
            location = MatchAfterWithin(2))
    )
)

internal val captionMetadata = findFieldDirect {
    CaptionTracksManagerTranslationSourceFingerprint.instructionMatches[0].instruction.fieldRef!!
}

internal val captionCurrentAudio = findFieldDirect {
    CaptionTracksManagerTranslationSourceFingerprint.instructionMatches[1].instruction.fieldRef!!
}

internal val captionSourceIndices = findFieldDirect {
    CaptionTracksManagerTranslationSourceFingerprint.instructionMatches[5].instruction.fieldRef!!
}

internal val captionAudioIndices = findFieldDirect {
    CaptionTracksManagerTranslationSourceFingerprint.instructionMatches[8].instruction.fieldRef!!
}

internal val captionTracks = findFieldDirect {
    CaptionTracksManagerTranslationSourceFingerprint.instructionMatches[10].instruction.fieldRef!!
}

internal val convertCaptionTrack = findMethodDirect {
    CaptionTracksManagerTranslationSourceFingerprint.instructionMatches[12].instruction.methodRef!!
}

/** Identifies the audio list checked by the direct-caption getter. */
@get:RequireAppVersion("21.23.000")
internal val captionAudioCatalog = findFieldDirect {
    val metadata = captionMetadata()
    Fingerprint(filters = listOf(
        fieldAccess(reference = metadata),
        fieldAccess(reference = captionTracks(), location = MatchAfterImmediately()),
        methodCall(name = "size", parameters = emptyList(), returnType = "I", location = MatchAfterImmediately()),
        opcode(Opcode.MOVE_RESULT, location = MatchAfterImmediately()),
        opcode(Opcode.IF_EQZ, location = MatchAfterImmediately()),
        fieldAccess(opcode = Opcode.IGET_OBJECT, definingClass = metadata.typeSign, location = MatchAfterImmediately()),
        methodCall(name = "size", parameters = emptyList(), returnType = "I", location = MatchAfterImmediately()),
        fieldAccess(reference = captionCurrentAudio(), location = MatchAfterWithin(4)),
    )).matchOrNull(CaptionTracksManagerDirectTracksFingerprint())!!.instructionMatches[5].instruction.fieldRef!!
}

@RequireAppVersion("21.23.000")
internal object CaptionAudioTrackConstructorFingerprint : Fingerprint(
    definingClass = { CaptionTracksManagerTranslationSourceFingerprint.instructionMatches[1].instruction.fieldRef!!.typeSign },
    name = "<init>",
    filters = listOf(
        fieldAccess(opcode = Opcode.IPUT_OBJECT, definingClass = "this", type = "Ljava/lang/String;"),
    )
)

@get:RequireAppVersion("21.23.000")
internal val captionAudioId = findFieldDirect {
    CaptionAudioTrackConstructorFingerprint.instructionMatches[0].instruction.fieldRef!!
}

/** The native Auto-translate option follows the translation count and a playback restriction. */
private object CaptionTranslationOptionFingerprint : Fingerprint(
    classFingerprint = CaptionTracksManagerDirectTracksFingerprint,
    parameters = emptyList(),
    returnType = "Ljava/util/List;",
    filters = listOf(
        opcode(Opcode.IF_LEZ),
        fieldAccess(opcode = Opcode.IGET_BOOLEAN, definingClass = "this", location = MatchAfterImmediately()),
        opcode(Opcode.IF_NEZ, location = MatchAfterImmediately()),
        fieldAccess(opcode = Opcode.IGET_OBJECT, definingClass = "this", type = "Ljava/lang/String;"),
        fieldAccess(opcode = Opcode.IGET_OBJECT, definingClass = "this", type = "Ljava/lang/String;"),
        string("AUTO_TRANSLATE_CAPTIONS_OPTION"),
        methodCall(reference = { captionSetLanguage() }, location = MatchAfterImmediately()),
        methodCall(parameters = listOf("Ljava/lang/String;"), returnType = "V", location = MatchAfterImmediately())
    )
)

internal val captionOptionBlocked = findFieldDirect {
    CaptionTranslationOptionFingerprint.instructionMatches[1].instruction.fieldRef!!
}

internal val captionOptionVideo = findFieldDirect {
    CaptionTranslationOptionFingerprint.instructionMatches[3].instruction.fieldRef!!
}

internal val captionOptionLabel = findFieldDirect {
    CaptionTranslationOptionFingerprint.instructionMatches[4].instruction.fieldRef!!
}

internal val captionSetVideo = findMethodDirect {
    CaptionTranslationOptionFingerprint.instructionMatches[7].instruction.methodRef!!
}

@RequireAppVersion("21.30.000")
private object CaptionTrackBuilderVideoIdFingerprint : Fingerprint(
    classFingerprint = CaptionTrackBuilderBuildFingerprint,
    returnType = "V",
    parameters = listOf("Ljava/lang/String;"),
    filters = listOf(
        fieldAccess(opcode = Opcode.IPUT_OBJECT, definingClass = "this", type = "Ljava/lang/String;"),
        string("Null videoId"),
    )
)

@RequireAppVersion("21.30.000")
internal object CaptionTrackVideoIdFingerprint : Fingerprint(
    classFingerprint = CaptionTrackBuilderBuildFingerprint,
    name = "<init>",
    parameters = { listOf(captionTrackType) },
    filters = listOf(
        fieldAccess(opcode = Opcode.IGET_OBJECT, definingClass = { captionTrackType }, type = "Ljava/lang/String;"),
        fieldAccess(
            reference = { CaptionTrackBuilderVideoIdFingerprint.instructionMatches[0].instruction.fieldRef!! },
            opcode = Opcode.IPUT_OBJECT,
            location = MatchAfterImmediately()
        ),
    )
)

@get:RequireAppVersion("21.30.000")
internal val captionTrackVideoId = findFieldDirect {
    CaptionTrackVideoIdFingerprint.instructionMatches.first().instruction.fieldRef!!
}
