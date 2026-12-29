package io.github.nexalloy.morphe.music.layout.playlisttags

import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.literal
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.opcode
import io.github.nexalloy.morphe.string

internal object HandleMusicReloadShelfEventFingerprint : Fingerprint(
    name = "handleMusicReloadShelfEvent",
    accessFlags = listOf(AccessFlags.PUBLIC),
    returnType = "V",
    parameters = listOf("L")
)

/** Reads playlist, artist, and podcast renderers from the phone's GridRenderer container. */
internal object GridRendererItemsFingerprint : Fingerprint(
    classFingerprint = HandleMusicReloadShelfEventFingerprint,
    accessFlags = listOf(AccessFlags.PRIVATE, AccessFlags.STATIC),
    returnType = "Ljava/util/List;",
    parameters = listOf("L"),
    filters = listOf(
        literal(0x40000L),
        fieldAccess(opcode = Opcode.IGET_OBJECT, location = MatchAfterWithin(3))
    )
)

internal object LibraryGridItemsFingerprint : Fingerprint(
    returnType = "Ljava/util/List;",
    parameters = listOf("L"),
    filters = listOf(
        methodCall(opcode = Opcode.INVOKE_INTERFACE, parameters = listOf("L"), returnType = "L"),
        opcode(Opcode.MOVE_RESULT_OBJECT, location = MatchAfterImmediately()),
        string("Unsupported renderer in GridRenderer")
    )
)

context(_: org.luckypray.dexkit.DexKitBridge)
private val wrapperFactory
    get() = LibraryGridItemsFingerprint.instructionMatches.first().instruction.methodRef!!

internal object LibraryGridItemWrapperConstructorFingerprint : Fingerprint(
    definingClass = { wrapperFactory.returnType!!.descriptor },
    name = "<init>",
    returnType = { "V" },
    parameters = { listOf(wrapperFactory.paramTypes.first().descriptor) },
    filters = listOf(
        fieldAccess(
            opcode = Opcode.IPUT_OBJECT,
            definingClass = "this",
            type = { wrapperFactory.paramTypes.first().descriptor }
        )
    )
)

internal val libraryGridMessage = findFieldDirect {
    LibraryGridItemWrapperConstructorFingerprint.instructionMatches.first().instruction.fieldRef!!
}
