/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/7298
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.shared.misc.audio.focus

import io.github.nexalloy.SkipTest
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.string

/**
 * Listener of audio focus changes. If playback is casting, it gives up audio focus and ignores the change.
 */
internal object PlaybackAudioFocusChangeFingerprint : Fingerprint(
    name = "onAudioFocusChange",
    returnType = "V",
    parameters = listOf("I"),
    filters = listOf(
        // NexAlloy: capture the controller and its abandon call in the casting branch.
        fieldAccess(opcode = Opcode.IGET_OBJECT, definingClass = "this"),
        fieldAccess(opcode = Opcode.IGET_BOOLEAN),
        string("onAudioFocusChange: %d, since we are casting, abandon audio focus anyways."),
        methodCall(opcode = Opcode.INVOKE_VIRTUAL, parameters = listOf(), returnType = "V")
    )
)

internal val audioFocusController = findFieldDirect {
    PlaybackAudioFocusChangeFingerprint.instructionMatches.first().instruction.fieldRef!!
}

internal val abandonAudioFocus = findMethodDirect {
    PlaybackAudioFocusChangeFingerprint.instructionMatches.last().instruction.methodRef!!
}

/**
 * Requests audio focus, unless playback is casting. The first match reads if playback is casting.
 *
 * YouTube 21.51+ and YT Music 9.51+ have a second method that also accepts a delayed audio focus gain,
 * and a server flag selects which one is used. Use only with matchAll().
 */
@SkipTest
internal object PlaybackAudioFocusRequestFingerprint : Fingerprint(
    name = "run",
    returnType = "V",
    parameters = listOf(),
    filters = listOf(
        fieldAccess(
            reference = { PlaybackAudioFocusChangeFingerprint.instructionMatches[1].instruction.fieldRef!! },
            opcode = Opcode.IGET_BOOLEAN
        ),
        string("AudioFocus Requested")
    )
)

// NexAlloy: the same run() can dispatch unrelated tasks. Find the controller method that
// creates every audio focus request before it queues a task or records a delayed request.
internal val requestAudioFocus = findMethodDirect {
    val tasks = PlaybackAudioFocusRequestFingerprint.matchAll(1..2).map { it.method.declaredClassName }
    audioFocusController().type.methods.single { method ->
        method.paramCount == 0 && method.returnTypeName == "void" &&
                method.invokes.filter { it.name == "<init>" }.map { it.declaredClassName }.containsAll(tasks)
    }
}
