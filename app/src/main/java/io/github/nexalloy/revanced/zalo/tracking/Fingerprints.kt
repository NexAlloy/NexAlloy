package io.github.nexalloy.revanced.zalo.tracking

import io.github.nexalloy.morphe.Fingerprint

object AdsTrackingReceiverFingerprint : Fingerprint(
    name = "onReceive",
    strings = listOf(
        "com.zing.zalo.ads.receiver.AdsTrackingManager.HitUrls",
        "com.zing.zalo.ads.receiver.AdsTrackingManager.SubmitBatch",
    ),
    parameters = listOf("Landroid/content/Context;", "Landroid/content/Intent;"),
    returnType = "V",
)
