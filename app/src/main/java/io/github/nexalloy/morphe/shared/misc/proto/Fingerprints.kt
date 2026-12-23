package io.github.nexalloy.morphe.shared.misc.proto

import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.TargetApp
import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.checkCast
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.opcode
import io.github.nexalloy.morphe.string
import java.lang.reflect.Modifier
import org.luckypray.dexkit.DexKitBridge
import org.luckypray.dexkit.result.ClassData

internal object NewElementProtoParserFingerprint : Fingerprint(
    classFingerprint = ProtoStuffReflectionFingerprint,
    isStatic = true,
    parameters = listOf("L"),
    returnType = "[B",
    filters = listOf(
        checkCast("[B")
    )
)

private object ProtoStuffReflectionFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PRIVATE, AccessFlags.STATIC),
    parameters = listOf(),
    returnType = "Ljava/lang/reflect/Field;",
    filters = listOf(
        string("buf"),
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            name = "getDeclaredField"
        ),
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            name = "setAccessible"
        )
    )
)

/** Bytes of an inline resource of a response, rather than a proto element. Added in YouTube 21.40. */
@RequireAppVersion(minVersion = "21.40.000")
internal object ResourceBytesFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PRIVATE, AccessFlags.STATIC),
    returnType = "[B",
    parameters = { listOf(NewElementProtoParserFingerprint().paramTypes.first().descriptor, "Z") },
    filters = listOf(
        methodCall(reference = { NewElementProtoParserFingerprint() }),
        opcode(Opcode.ARRAY_LENGTH)
    )
)

/**
 * Reads the bytes of an element of a list, such as the feed, and returns if RenderNext draws the element
 * instead of Litho. An element without bytes is drawn with Litho.
 */
@TargetApp("youtube")
internal object RenderNextEnablementCheckFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = "Z",
    filters = listOf(
        string("Failed to read Element proto passed in to RenderNextEnablementCheck: ")
    )
)

@TargetApp("youtube")
internal object ElementConverterFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "L",
    parameters = listOf("L"),
    filters = listOf(methodCall(returnType = "[B"), methodCall(reference = { RenderNextEnablementCheckFingerprint() }))
)

@TargetApp("youtube")
internal object EntityMutationPayloadFingerprint : Fingerprint(
    returnType = "[B",
    filters = listOf(
        string("There can be only one field in EntityMutationPayload"),
        // The malformed-tag error encodes the original message bytes as Base64.
        methodCall(parameters = emptyList(), returnType = "[B")
    )
)

@get:TargetApp("youtube")
internal val entityMutationBytesMethod = findMethodDirect {
    EntityMutationPayloadFingerprint.instructionMatches.last().instruction.methodRef!!
}

internal object ProtobufClassParseByteArrayFingerprint : Fingerprint(
    name = "parseFrom",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = "L",
    parameters = listOf("L", "[B"),
    filters = listOf(
        fieldAccess(
            opcode = Opcode.SGET_OBJECT,
            definingClass = "Lcom/google/protobuf/ExtensionRegistryLite;",
            type = "Lcom/google/protobuf/ExtensionRegistryLite;"
        )
    )
)

internal object ProtobufClassParseByteArrayWithRegistryFingerprint : Fingerprint(
    classFingerprint = ProtobufClassParseByteArrayFingerprint,
    name = "parseFrom",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = "L",
    parameters = listOf("L", "[B", "Lcom/google/protobuf/ExtensionRegistryLite;")
)

internal object GeneratedRegistryFingerprint : Fingerprint(
    definingClass = "Lcom/google/protobuf/ExtensionRegistryLite;",
    name = "getGeneratedRegistry",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = "Lcom/google/protobuf/ExtensionRegistryLite;",
    parameters = emptyList()
)

context(bridge: DexKitBridge)
internal fun defaultInstance(type: ClassData) = type.fields.single {
    Modifier.isStatic(it.modifiers) && Modifier.isFinal(it.modifiers) && it.type.descriptor == type.descriptor
}

/**
 * Encodes a parsed message, such as an element, as bytes.
 */
internal object ParsedMessageEncodeFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "[B",
    parameters = listOf(),
    filters = listOf(
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            smali = "Lcom/google/android/libraries/elements/adl/UpbMessage;->jniEncode(JJ)[B"
        )
    )
)
