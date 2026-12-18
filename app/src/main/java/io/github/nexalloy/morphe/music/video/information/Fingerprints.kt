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

/** Called with the player response model when a new track loads. */
internal object VideoIdFingerprint : Fingerprint(
    strings = listOf("Null initialPlayabilityStatus"),
    custom = {
        addAnyOf { parameters("L", "Ljava/lang/String;") }
        addAnyOf { parameters("L", "Ljava/lang/String;", "Z") } // 9.24 only
    },
    filters = listOf(
        methodCall(
            opcodes = listOf(Opcode.INVOKE_INTERFACE_RANGE, Opcode.INVOKE_INTERFACE),
            returnType = "Ljava/lang/String;",
            parameters = emptyList()
        )
    )
)

@get:AllowAbstract
internal val playerResponseVideoIdMethod = findMethodDirect {
    VideoIdFingerprint.instructionMatches.first().instruction.methodRef!!
}
