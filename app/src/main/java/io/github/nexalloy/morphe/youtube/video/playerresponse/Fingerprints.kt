package io.github.nexalloy.morphe.youtube.video.playerresponse

import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.string

/**
 * For targets 20.46 and later.
 */
@RequireAppVersion("20.46.000")
internal object PlayerParameterBuilderFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "L",
    parameters = listOf(
        "Ljava/lang/String;",  // VideoId.
        "[B",
        "Ljava/lang/String;",  // Player parameters = listOf( proto buffer.),
        "Ljava/lang/String;",
        "I",
        "Z",
        "I",
        "L",
        "Ljava/util/Set;",
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "L",
        "Z", // Appears to indicate if the video ID is being opened or is currently playing.
        "Z",
        "Z",
        "Lj$/time/Duration;"
    )
)

/**
 * For targets 20.26 and later.
 */
@RequireAppVersion(maxVersion = "20.46.000")
internal object PlayerParameterBuilder2026Fingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "L",
    parameters = listOf(
        "Ljava/lang/String;",  // VideoId.
        "[B",
        "Ljava/lang/String;",  // Player parameters = listOf( proto buffer.),
        "Ljava/lang/String;",
        "I",
        "Z",
        "I",
        "L",
        "Ljava/util/Set;",
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "L",
        "Z", // Appears to indicate if the video ID is being opened or is currently playing.
        "Z",
        "Z",
        "Lj$/time/Duration;"
    ),
    filters = listOf(
        string("psps")
    )
)
