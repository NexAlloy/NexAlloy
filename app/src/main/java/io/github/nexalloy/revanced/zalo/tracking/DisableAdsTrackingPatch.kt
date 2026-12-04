package io.github.nexalloy.revanced.zalo.tracking

import io.github.nexalloy.patch
import io.github.nexalloy.revanced.zalo.adtima.ZAdsTrackingCheckInventoryFingerprint
import io.github.nexalloy.revanced.zalo.adtima.ZAdsTrackingCheckInventoryListFingerprint
import io.github.nexalloy.revanced.zalo.adtima.blockAdtimaEntryPoints

val DisableAdsTracking = patch(
    name = "Disable ads tracking",
    description = "Blocks Adtima impression/click reporting and the Zalo ads tracking receiver.",
) {
    blockAdtimaEntryPoints(
        "Zalo ads tracking",
        listOf(
            "inventoryCheck" to ZAdsTrackingCheckInventoryFingerprint,
            "inventoryCheckBatch" to ZAdsTrackingCheckInventoryListFingerprint,
            "trackingReceiver" to AdsTrackingReceiverFingerprint,
        ),
    )
}
