package io.github.nexalloy.morphe.youtube.misc.proto

import com.google.protobuf.CodedInputStream
import io.github.nexalloy.morphe.shared.misc.proto.EntityMutationPayloadFingerprint
import io.github.nexalloy.morphe.shared.misc.proto.createElementProtoParserHookPatch
import io.github.nexalloy.morphe.shared.misc.proto.entityMutationBytesMethod
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_40_or_greater
import io.github.nexalloy.patch

val elementProtoParserHookPatch = createElementProtoParserHookPatch(
    { is_21_40_or_greater },
    VersionCheck,
    reusesHookedElements = true,
)

private val entityPayloadHooks = mutableListOf<(Int, ByteArray) -> ByteArray>()

internal val entityPayloadHookPatch = patch(
    description = "Hook to read and change the payloads of the entities sent by the server.",
) {
    val mutationBytes = ::entityMutationBytesMethod.method
    EntityMutationPayloadFingerprint.hookMethod {
        after {
            if (it.hasThrowable()) return@after
            val payload = it.result as ByteArray? ?: return@after
            // The host returns only the payload. Read the field number from the original message.
            val bytes = mutationBytes.invoke(it.args[0]) as ByteArray
            val entityType = CodedInputStream.newInstance(bytes).readTag() ushr 3
            it.result = entityPayloadHooks.fold(payload) { value, hook -> hook(entityType, value) }
        }
    }
}

/** Calls the method with the type of each entity and its payload, and uses the payload it returns. */
internal fun hookEntityPayload(hook: (Int, ByteArray) -> ByteArray) {
    entityPayloadHooks += hook
}
