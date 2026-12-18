package io.github.nexalloy.morphe.youtube.video.audio

import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.InstructionLocation.MatchFirst
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.opcode
import io.github.nexalloy.morphe.shared.misc.audio.tracks.VideoFormatsMaxFrameRateFlagFingerprint
import io.github.nexalloy.morphe.string
import io.github.nexalloy.morphe.youtube.shared.YOUTUBE_MAIN_ACTIVITY_CLASS_TYPE

/**
 * Media3 DefaultAudioSink, where the audio session id of a newly created AudioTrack is read.
 */
@RequireAppVersion(minVersion = "21.51.000")
internal object AudioTrackSessionIdFingerprint : Fingerprint(
    classFingerprint = Fingerprint(
        filters = listOf(
            string("Invalid output channel config (isOffload=")
        )
    ),
    filters = listOf(
        methodCall(smali = "Landroid/media/AudioTrack;->getAudioSessionId()I"),
        opcode(Opcode.MOVE_RESULT, location = MatchAfterImmediately())
    )
)

/** 21.50 and older. */
@RequireAppVersion(maxVersion = "21.51.000")
internal object AudioTrackSessionIdLegacyFingerprint : Fingerprint(
    classFingerprint = Fingerprint(
        filters = listOf(
            string("ExoPlayer:AudioTrackReleaseThread")
        )
    ),
    filters = listOf(
        methodCall(smali = "Landroid/media/AudioTrack;->getAudioSessionId()I"),
        opcode(Opcode.MOVE_RESULT, location = MatchAfterImmediately())
    )
)

@RequireAppVersion(maxVersion = "21.45.000")
internal object MainActivityOnStopFingerprint : Fingerprint(
    definingClass = YOUTUBE_MAIN_ACTIVITY_CLASS_TYPE,
    name = "onStop",
    returnType = "V",
    parameters = listOf()
)

/**
 * YT 20.51 - 21.44
 * Getter of the frame rate the decoder operating rate is set for, in the class the method of
 * [VideoFormatsMaxFrameRateFlagFingerprint] creates. It returns 0 when the flag is off.
 * The first instruction match reads the flag.
 */
@RequireAppVersion(minVersion = "20.51.000", maxVersion = "21.45.000")
internal object VideoFormatsMaxFrameRateGetterFingerprint : Fingerprint(
    definingClass = { VideoFormatsMaxFrameRateFlagFingerprint().returnType!!.descriptor },
    returnType = "F",
    parameters = listOf(),
    filters = listOf(
        fieldAccess(opcode = Opcode.IGET_BOOLEAN, definingClass = "this", location = MatchFirst()),
        opcode(Opcode.IF_EQZ, location = MatchAfterImmediately()),
        fieldAccess(
            opcode = Opcode.IGET,
            definingClass = "this",
            type = "F",
            location = MatchAfterImmediately()
        )
    )
)
