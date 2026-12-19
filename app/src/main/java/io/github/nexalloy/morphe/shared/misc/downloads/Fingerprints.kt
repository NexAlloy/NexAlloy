package io.github.nexalloy.morphe.shared.misc.downloads

import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.anyInstruction
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.findMethodFromToString
import io.github.nexalloy.morphe.parameters
import io.github.nexalloy.morphe.shared.FormatStreamModelToStringFingerprint
import io.github.nexalloy.morphe.shared.misc.proto.defaultInstance
import io.github.nexalloy.morphe.string
import java.lang.reflect.Modifier
import org.luckypray.dexkit.DexKitBridge
import org.luckypray.dexkit.result.MethodData

internal object FormatStreamModelConstructorFingerprint : Fingerprint(
    classFingerprint = FormatStreamModelToStringFingerprint,
    name = "<init>",
    parameters = listOf("L", "Ljava/lang/String;", "Z", "L"),
    filters = listOf(fieldAccess(opcode = Opcode.IPUT_OBJECT, definingClass = "this", type = "Ljava/lang/String;"))
)

internal val formatStreamVideoIdField = findFieldDirect {
    FormatStreamModelConstructorFingerprint.instructionMatches.first().instruction.fieldRef!!
}
internal val formatStreamItagMethod = findMethodDirect { FormatStreamModelToStringFingerprint().findMethodFromToString("itag") }
internal val formatStreamWidthMethod = findMethodDirect { FormatStreamModelToStringFingerprint().findMethodFromToString("width") }
internal val formatStreamHeightMethod = findMethodDirect { FormatStreamModelToStringFingerprint().findMethodFromToString("height") }
internal val formatStreamMimeTypeMethod = findMethodDirect { FormatStreamModelToStringFingerprint().findMethodFromToString("mimeType") }
internal val formatStreamXtagsMethod = findMethodDirect { FormatStreamModelToStringFingerprint().findMethodFromToString("xtags=") }

/**
 * Resolves a command with the first command mapping that supports it.
 */
internal object ResolveCommandFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("L", "Ljava/util/Map;"),
    filters = listOf(
        anyInstruction(
            string("Unknown command not resolved"), // 20.x
            string("Unknown command not resolved %s") // 21.x
        )
    ),
    custom = {
        addAnyOf { addEqString("Unknown command not resolved") }
        addAnyOf { addEqString("Unknown command not resolved %s") }
    }
)

internal val offlineCommandDefaultInstance = findFieldDirect {
    defaultInstance(ResolveCommandFingerprint().paramTypes.first())
}

// NexAlloy: the endpoint can call a concrete save method or an interface with the same signature.
context(_: DexKitBridge)
internal fun Fingerprint.offlineSaveMethods(): List<MethodData> {
    val save = instructionMatches.first().instruction.methodRef!!
    if (!Modifier.isAbstract(save.modifiers)) return listOf(save)

    return Fingerprint(
        interfaces = listOf(save.declaredClass!!.descriptor),
        name = save.name,
        parameters = save.parameters,
        returnType = "V",
        custom = { not { accessFlags(AccessFlags.ABSTRACT.modifier) } }
    ).matchAll().map { it.method }
}
