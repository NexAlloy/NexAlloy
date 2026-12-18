/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 */

package io.github.nexalloy.morphe.music.video.information

import io.github.nexalloy.AllowAbstract
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.parameters

// TODO: Add VideoEndFingerprint when a Music patch needs the player constructor or seek method.

/**
 * Matches the method called with the player response model when a new track loads.
 * Parameters are (playerResponseModel, videoId).
 */
internal object VideoIdFingerprint : Fingerprint(
    strings = listOf("Null initialPlayabilityStatus"),
    custom = {
        addAnyOf { parameters("L", "Ljava/lang/String;") }
        addAnyOf { parameters("L", "Ljava/lang/String;", "Z") } // 9.24 only
    },
    filters = listOf(
        // Find the interface call that retrieves the video ID string from the response model.
        methodCall(
            opcodes = listOf(Opcode.INVOKE_INTERFACE_RANGE, Opcode.INVOKE_INTERFACE),
            returnType = "Ljava/lang/String;",
            parameters = emptyList()
        )
    )
)

internal val playerResponseVideoIdGetter = findMethodDirect {
    // NexAlloy: hook the concrete getter after Music accepts the player response.
    val getter = VideoIdFingerprint.instructionMatches.first().instruction.methodRef!!
    Fingerprint(
        interfaces = listOf(getter.declaredClass!!.descriptor),
        name = getter.name,
        returnType = "Ljava/lang/String;",
        parameters = emptyList()
    )()
}

@get:AllowAbstract
internal val playerResponseVideoLengthMethod = findMethodDirect {
    // Find the video length method directly from the interface class definition.
    val getter = VideoIdFingerprint.instructionMatches.first().instruction.methodRef!!
    getter.declaredClass!!.methods.first {
        it.returnTypeName == "long" && it.paramCount == 0
    }
}
