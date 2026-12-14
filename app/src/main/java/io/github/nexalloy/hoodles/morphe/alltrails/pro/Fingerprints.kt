package io.github.nexalloy.hoodles.morphe.alltrails.pro

import io.github.nexalloy.morphe.Fingerprint

object IsProFingerprint : Fingerprint(
    name = "isPro",
    returnType = "Z",
)

object GetSubscriptionTierFingerprint : Fingerprint(
    classFingerprint = IsProFingerprint,
    name = "getSubscriptionTier",
    returnType = "Ljava/lang/String;",
)

object SubscriptionTierFactoryFingerprint : Fingerprint(
    isStatic = true,
    parameters = listOf("Ljava/lang/String;", "Z"),
    strings = listOf("base", "plus", "peak"),
)

object SubscriptionTierDomainFingerprint : Fingerprint(
    name = "getSubscriptionTierDomain",
    parameters = emptyList(),
)

object LegacySubscriptionSnapshotFingerprint : Fingerprint(
    classFingerprint = SubscriptionTierDomainFingerprint,
    name = "getLegacySubscriptionSnapshot",
    parameters = emptyList(),
)

object SerializedSubscriptionTierFingerprint : Fingerprint(
    classFingerprint = SubscriptionTierDomainFingerprint,
    name = "hasSerializedSubscriptionTier",
    parameters = emptyList(),
)
