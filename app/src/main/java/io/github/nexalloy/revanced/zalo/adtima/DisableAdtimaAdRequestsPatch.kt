package io.github.nexalloy.revanced.zalo.adtima

import app.morphe.extension.shared.Logger
import io.github.nexalloy.PatchExecutor
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.patch

internal fun PatchExecutor.blockAdtimaEntryPoints(
    context: String,
    entryPoints: List<Pair<String, Fingerprint>>,
) {
    entryPoints.forEach { (_, fingerprint) ->
        fingerprint.hookMethod {
            before { param -> param.result = null }
        }
    }
    Logger.printInfo { "[Zalo] $context, blocked: ${entryPoints.joinToString { it.first }}" }
}

val DisableAdtimaAdRequests = patch(
    name = "Block Adtima ad requests",
    description = "Stops the bundled Adtima SDK from fetching ad creatives " +
            "(api.adtimaserver.vn/mobad/*) for native, bundle, banner, interstitial and " +
            "rewarded placements.",
) {
    blockAdtimaEntryPoints(
        "Adtima display ads",
        listOf(
            "native" to ZAdsNativeLoadAdsFingerprint,
            "bundle" to ZAdsBundlePreloadFingerprint,
            "banner" to ZAdsBannerLoadAdsFingerprint,
            "interstitial" to ZAdsInterstitialLoadAdsFingerprint,
            "incentivized" to ZAdsIncentivizedLoadAdsFingerprint,
        ),
    )
}

val DisableAdtimaVideoAdRequests = patch(
    name = "Block Adtima video ad requests",
    description = "Also blocks pre-roll, mid-roll and audio ad requests. May delay or stall " +
            "playback if Zalo waits for an ad result — turn this off first if video stops starting.",
    use = true,
) {
    blockAdtimaEntryPoints(
        "Adtima video ads",
        listOf(
            "video" to ZAdsVideoLoadAdsFingerprint,
            "audio" to ZAdsAudioLoadAdsFingerprint,
            "videoSuite" to ZAdsVideoSuiteLoadAdsFingerprint,
            "videoRoll" to ZAdsVideoRollLoadAdsFingerprint,
            "videoRollOne" to ZAdsVideoRollOneLoadAdsFingerprint,
        ),
    )
}
