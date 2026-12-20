package io.github.nexalloy.morphe.shared.misc.proto

import io.github.nexalloy.PatchExecutor

internal fun PatchExecutor.parseWithRegistry(): (Any, ByteArray) -> Any {
    val parseFrom = ProtobufClassParseByteArrayWithRegistryFingerprint.method
    val registry = GeneratedRegistryFingerprint.method.invoke(null)
    return { defaultInstance, bytes -> parseFrom.invoke(null, defaultInstance, bytes, registry)!! }
}
