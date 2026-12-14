package io.github.nexalloy.hoodles.morphe.alltrails.pro

import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.morphe.Fingerprint

// NexAlloy: 26.12 moves these getters to the legacy subscription snapshot.
@RequireAppVersion(maxVersion = "26.11.99")
object IsProFingerprint : Fingerprint(
    name = "isPro",
    returnType = "Z",
)

@RequireAppVersion(maxVersion = "26.11.99")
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

@RequireAppVersion(minVersion = "26.12.00")
object LegacySubscriptionSnapshotFingerprint : Fingerprint(
    classFingerprint = SubscriptionTierDomainFingerprint,
    name = "getLegacySubscriptionSnapshot",
    parameters = emptyList(),
)

@RequireAppVersion(minVersion = "26.12.00")
object SerializedSubscriptionTierFingerprint : Fingerprint(
    classFingerprint = SubscriptionTierDomainFingerprint,
    name = "hasSerializedSubscriptionTier",
    parameters = emptyList(),
)
