package io.github.nexalloy.hoodles.morphe.alltrails.pro

import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.methodCall
import org.luckypray.dexkit.DexKitBridge
import org.luckypray.dexkit.result.MethodData

private const val STRING = "Ljava/lang/String;"

object SubscriptionTierDomainFingerprint : Fingerprint(
    name = "getSubscriptionTierDomain",
    parameters = emptyList(),
    filters = listOf(methodCall(parameters = listOf(STRING, "Z"), opcode = Opcode.INVOKE_STATIC)),
)

private object LegacySubscriptionSnapshotFingerprint : Fingerprint(
    name = "getLegacySubscriptionSnapshot",
    parameters = emptyList(),
)

val subscriptionTierMapperFingerprint = findMethodDirect {
    SubscriptionTierDomainFingerprint.instructionMatches.single().instruction.methodRef!!
}

// NexAlloy: 26.12 moves the user model getters to a legacy subscription snapshot.
private fun DexKitBridge.subscriptionGetter(legacy: String, snapshot: String, returnType: String): MethodData {
    val user = SubscriptionTierDomainFingerprint().declaredClass!!
    val methods = user.methods.filter { it.name == legacy }
        .ifEmpty { LegacySubscriptionSnapshotFingerprint().returnType!!.methods.filter { it.name == snapshot } }
    return methods.single { it.paramCount == 0 && it.returnType!!.descriptor == returnType }
}

val proFingerprint = findMethodDirect { subscriptionGetter("isPro", "isPremium", "Z") }

val getSubscriptionTierFingerprint = findMethodDirect { subscriptionGetter("getSubscriptionTier", "getSerializedTier", STRING) }
