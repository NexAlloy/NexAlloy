package io.github.nexalloy.morphe.shared.misc.audio.tracks

import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.TargetApp
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.findClassDirect
import io.github.nexalloy.morphe.findMethodListDirect
import io.github.nexalloy.morphe.literal
import io.github.nexalloy.morphe.shared.FormatStreamModelToStringFingerprint

val formatStringModelClass = findClassDirect {
    FormatStreamModelToStringFingerprint().declaredClass!!
}

/*
* isDefaultAudioTrack
* audioTrackId
* audioTrackDisplayName
* */
val getFormatStreamModelGetter = findMethodListDirect {
    val formatStringModelClass = formatStringModelClass().name
    FormatStreamModelToStringFingerprint().invokes.windowed(3).first {
        it[0].returnTypeName == "boolean" &&
                it[1].returnTypeName == "java.lang.String" &&
                it[2].returnTypeName == "java.lang.String"
    }.also {
        it.forEach { m ->
            require(m.paramCount == 0) { "Expected no parameters for FormatStreamModel getter methods" }
            require(m.declaredClassName == formatStringModelClass) { "Expected FormatStreamModel instance method" }
        }
    }
}

internal const val AUDIO_STREAM_IGNORE_DEFAULT_FEATURE_FLAG = 45666189L
internal const val VIDEO_FORMATS_MAX_FRAME_RATE_FLAG = 45673827L

/**
 * Flag that limits video formats to the max frame rate of the format filter config.
 * Removed in YT 21.45+ and YTM 9.46+, where the limit is always used.
 */
@TargetApp("youtube")
@RequireAppVersion(maxVersion = "21.45.000")
internal object VideoFormatsMaxFrameRateFlagFingerprint : Fingerprint(
    filters = listOf(literal(VIDEO_FORMATS_MAX_FRAME_RATE_FLAG))
)
