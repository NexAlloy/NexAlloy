package io.github.nexalloy.morphe

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import org.luckypray.dexkit.wrap.DexField
import org.luckypray.dexkit.wrap.DexMethod
import org.luckypray.dexkit.wrap.ISerializable

// Store only the Dalvik descriptor. References can be used after the DexKit bridge closes.
internal typealias MethodReference = @Serializable(with = MethodSerializer::class) DexMethod
internal typealias FieldReference = @Serializable(with = FieldSerializer::class) DexField

internal abstract class ReferenceSerializer<T : ISerializable>(
    name: String,
    private val parse: (String) -> T,
) : KSerializer<T> {
    override val descriptor = PrimitiveSerialDescriptor(name, PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: T) = encoder.encodeString(value.serialize())
    override fun deserialize(decoder: Decoder): T = parse(decoder.decodeString())
}

internal object MethodSerializer : ReferenceSerializer<DexMethod>("DexMethod", ::DexMethod)
internal object FieldSerializer : ReferenceSerializer<DexField>("DexField", ::DexField)
