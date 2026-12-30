/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.misc.fix.mediasession

import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.anyInstruction
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.findMethodListDirect
import io.github.nexalloy.morphe.literal
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.opcode
import io.github.nexalloy.morphe.string
import io.github.nexalloy.morphe.youtube.shared.YOUTUBE_MAIN_ACTIVITY_CLASS_TYPE
import org.luckypray.dexkit.DexKitBridge

private const val MEDIA_SESSION_OWNER_FEATURE_FLAG = 45857115L

@RequireAppVersion(minVersion = "21.42.000")
internal object MediaSessionOwnerFeatureFlagFingerprint : Fingerprint(
    returnType = "Z",
    parameters = listOf(),
    filters = listOf(literal(MEDIA_SESSION_OWNER_FEATURE_FLAG))
)

/**
 * 21.42+
 *
 * Method of the player that sets the player as the owner of the media session, and starts the session.
 */
@RequireAppVersion(minVersion = "21.42.000")
internal object MediaSessionOwnerChangedFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf(),
    filters = listOf(
        string("MediaSession owner changed: %s -> %s"),
        // Owner of the session.
        fieldAccess(opcode = Opcode.IPUT_OBJECT, type = "Ljava/lang/Object;")
    )
)

/**
 * Starts the media session shared by all players. Does nothing if the session is active.
 */
internal object MediaSessionStartFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf(),
    filters = listOf(
        // Session.
        fieldAccess(opcode = Opcode.IGET_OBJECT, definingClass = "this"),
        // Session is active.
        methodCall(returnType = "Z", parameters = listOf()),
        string("MediaSession setActive(true)")
    )
)

/**
 * Constructor of the class of [MediaSessionStartFingerprint].
 */
internal object MediaSessionConstructorFingerprint : Fingerprint(
    classFingerprint = MediaSessionStartFingerprint,
    name = "<init>",
    filters = listOf(
        // Super constructor.
        methodCall(opcode = Opcode.INVOKE_DIRECT, definingClass = "Ljava/lang/Object;", name = "<init>")
    )
)

/**
 * Stops the media session shared by all players (the parameter is true if the playback is destroyed).
 */
@RequireAppVersion(maxVersion = "21.42.000")
internal object MediaSessionStopFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf("Z"),
    filters = listOf(
        string("MediaSession setActive(false)")
    )
)

/**
 * Stops the background playback: removes the media notification and stops the background player service.
 * Reads the state of the transition of the playback to the background first.
 */
internal object BackgroundPlaybackStopFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf(),
    filters = listOf(
        // State of the transition.
        fieldAccess(opcode = Opcode.IGET, definingClass = "this", type = "I"),
        opcode(Opcode.IF_NE, location = MatchAfterWithin(4)),
        anyInstruction(
            string("About to stop background service while in a pending state."),
            string("%s: About to stop background service while in a pending state.") // 21.04+
        )
    )
)

/**
 * Method of the player that starts the media session.
 */
internal object PlayerMediaSessionStartFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf(),
    filters = listOf(
        methodCall(reference = { MediaSessionStartFingerprint() })
    )
)

/**
 * Binds the background player service, and moves it to the foreground with the media notification
 * if the video is playing and the app is in the background.
 */
internal object BackgroundPlaybackToForegroundFingerprint : Fingerprint(
    classFingerprint = BackgroundPlaybackStopFingerprint,
    returnType = "V",
    parameters = listOf(),
    filters = listOf(
        methodCall(smali = "Landroid/content/Context;->bindService(Landroid/content/Intent;Landroid/content/ServiceConnection;I)Z"),
        // NexAlloy: bracket the direct field read with the calls on either side of it.
        methodCall(definingClass = "this", returnType = "Z", parameters = listOf()),
        opcode(Opcode.MOVE_RESULT, location = MatchAfterImmediately()),
        opcode(Opcode.IF_EQZ, location = MatchAfterImmediately()),
        // Video is playing.
        fieldAccess(opcode = Opcode.IGET_BOOLEAN, definingClass = "this", type = "Z", location = MatchAfterImmediately()),
        opcode(Opcode.IF_EQZ, location = MatchAfterImmediately()),
        // App is in the background.
        fieldAccess(opcode = Opcode.IGET_OBJECT, definingClass = "this", location = MatchAfterImmediately()),
        fieldAccess(opcode = Opcode.IGET_BOOLEAN, type = "Z", location = MatchAfterImmediately()),
        opcode(Opcode.IF_EQZ, location = MatchAfterImmediately()),
        // Moves the service to the foreground.
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            definingClass = "this",
            parameters = listOf(),
            location = MatchAfterImmediately()
        )
    )
)

/**
 * Prepares the background playback when the video starts playing, if the video can play in the background:
 * binds the background player service and moves it to the foreground with the media notification.
 */
internal object BackgroundPlaybackPrepareFingerprint : Fingerprint(
    classFingerprint = BackgroundPlaybackStopFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf(),
    filters = listOf(
        // If the video can play in the background.
        methodCall(definingClass = "this", returnType = "Z", parameters = listOf()),
        methodCall(
            reference = { BackgroundPlaybackToForegroundFingerprint() },
            location = MatchAfterWithin(3)
        )
    )
)

/**
 * Constructor of the class of [BackgroundPlaybackStopFingerprint]. Sets the state of the transition
 * of the playback to the background to idle.
 */
internal object BackgroundPlaybackConstructorFingerprint : Fingerprint(
    classFingerprint = BackgroundPlaybackStopFingerprint,
    name = "<init>",
    filters = listOf(
        // Super constructor.
        methodCall(opcode = Opcode.INVOKE_DIRECT, definingClass = "Ljava/lang/Object;", name = "<init>"),
        // Idle.
        opcode(Opcode.CONST_4),
        fieldAccess(opcode = Opcode.IPUT, reference = { BackgroundPlaybackStopFingerprint.instructionMatches.first().instruction.fieldRef!! }, location = MatchAfterImmediately())
    )
)

@RequireAppVersion("21.51.000")
internal object MainActivityOnStartFingerprint : Fingerprint(
    definingClass = YOUTUBE_MAIN_ACTIVITY_CLASS_TYPE,
    name = "onStart",
    returnType = "V",
    parameters = listOf()
)

internal object MainActivityOnResumeFingerprint : Fingerprint(
    definingClass = YOUTUBE_MAIN_ACTIVITY_CLASS_TYPE,
    name = "onResume",
    returnType = "V",
    parameters = listOf()
)

internal object MainActivityOnPauseFingerprint : Fingerprint(
    definingClass = YOUTUBE_MAIN_ACTIVITY_CLASS_TYPE,
    name = "onPause",
    returnType = "V",
    parameters = listOf()
)

internal object MainActivityOnStopFingerprint : Fingerprint(
    definingClass = YOUTUBE_MAIN_ACTIVITY_CLASS_TYPE,
    name = "onStop",
    returnType = "V",
    parameters = listOf()
)

@get:RequireAppVersion(minVersion = "21.42.000")
internal val sessionOwner = findFieldDirect {
    MediaSessionOwnerChangedFingerprint.instructionMatches[1].instruction.fieldRef!!
}

internal val session = findFieldDirect {
    MediaSessionStartFingerprint.instructionMatches[0].instruction.fieldRef!!
}

internal val sessionActive = findMethodDirect {
    MediaSessionStartFingerprint.instructionMatches[1].instruction.methodRef!!
}

internal val transitionState = findFieldDirect {
    BackgroundPlaybackStopFingerprint.instructionMatches[0].instruction.fieldRef!!
}

internal val foregroundAllowed = findMethodDirect {
    BackgroundPlaybackToForegroundFingerprint.instructionMatches[1].instruction.methodRef!!
}

internal val foregroundDispatch = findMethodDirect {
    BackgroundPlaybackToForegroundFingerprint.instructionMatches.last().instruction.methodRef!!
}

internal val playing = findFieldDirect {
    BackgroundPlaybackToForegroundFingerprint.instructionMatches[4].instruction.fieldRef!!
}

internal val appState = findFieldDirect {
    BackgroundPlaybackToForegroundFingerprint.instructionMatches[6].instruction.fieldRef!!
}

internal val inBackground = findFieldDirect {
    BackgroundPlaybackToForegroundFingerprint.instructionMatches[7].instruction.fieldRef!!
}

internal val transitionIdleState: DexKitBridge.() -> Int = {
    BackgroundPlaybackConstructorFingerprint.instructionMatches[1].instruction.literal!!.toInt()
}

private fun playerCalls(target: Fingerprint) = findMethodListDirect {
    val player = PlayerMediaSessionStartFingerprint().declaredClass!!.descriptor
    val method = target()
    Fingerprint(filters = listOf(
        fieldAccess(opcode = Opcode.IGET_OBJECT, definingClass = player, type = method.declaredClass!!.descriptor),
        methodCall(reference = { method })
    )).matchAll().map { it.method }
}

internal val sessionStartCallers = playerCalls(MediaSessionStartFingerprint)
internal val backgroundStopCallers = playerCalls(BackgroundPlaybackStopFingerprint)

@get:RequireAppVersion(maxVersion = "21.42.000")
internal val sessionStopCallers = playerCalls(MediaSessionStopFingerprint)

// Before 21.42 a second caller is a listener capturing the player as Object.
@get:RequireAppVersion(maxVersion = "21.42.000")
internal val sessionStartPlayer = findFieldDirect {
    val player = PlayerMediaSessionStartFingerprint().declaredClass!!.descriptor
    val listener = sessionStartCallers().single { it.declaredClass!!.descriptor != player }
    val cast = listener.instructions.indexOfFirst { it.classRef?.descriptor == player }
    listener.instructions[cast - 1].fieldRef!!
}
