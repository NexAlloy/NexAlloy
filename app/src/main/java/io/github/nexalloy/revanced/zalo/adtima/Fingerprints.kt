package io.github.nexalloy.revanced.zalo.adtima

import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findMethodDirect
import java.lang.reflect.Modifier
import io.github.nexalloy.revanced.zalo.AdtimaClasses

object ZAdsNativeLoadAdsFingerprint : Fingerprint(
    definingClass = AdtimaClasses.ZADS_NATIVE,
    name = "loadAds",
    parameters = listOf("Ljava/lang/String;"),
)

object ZAdsBundlePreloadFingerprint : Fingerprint(
    definingClass = AdtimaClasses.ZADS_BUNDLE,
    name = "preloadAds",
    parameters = listOf("Ljava/lang/String;"),
)

object ZAdsBannerLoadAdsFingerprint : Fingerprint(
    definingClass = AdtimaClasses.ZADS_BANNER,
    name = "loadAds",
    parameters = listOf("Ljava/lang/String;", "Ljava/lang/String;"),
)

object ZAdsInterstitialLoadAdsFingerprint : Fingerprint(
    definingClass = AdtimaClasses.ZADS_INTERSTITIAL,
    name = "loadAds",
    parameters = listOf("Ljava/lang/String;", "Ljava/lang/String;"),
)

object ZAdsIncentivizedLoadAdsFingerprint : Fingerprint(
    definingClass = AdtimaClasses.ZADS_INCENTIVIZED,
    name = "loadAds",
    parameters = listOf("Ljava/lang/String;"),
)

object ZAdsVideoLoadAdsFingerprint : Fingerprint(
    definingClass = AdtimaClasses.ZADS_VIDEO,
    name = "loadAds",
    parameters = listOf("Ljava/lang/String;"),
)

object ZAdsAudioLoadAdsFingerprint : Fingerprint(
    definingClass = AdtimaClasses.ZADS_AUDIO,
    name = "loadAds",
    parameters = listOf("Ljava/lang/String;"),
)

object ZAdsVideoRollOneLoadAdsFingerprint : Fingerprint(
    definingClass = AdtimaClasses.ZADS_VIDEO_ROLL_ONE,
    name = "loadAds",
    parameters = listOf("Ljava/lang/String;"),
)

object ZAdsVideoRollLoadAdsFingerprint : Fingerprint(
    definingClass = AdtimaClasses.ZADS_VIDEO_ROLL,
    name = "loadAds",
    parameters = emptyList(),
)

object ZAdsVideoSuiteLoadAdsFingerprint : Fingerprint(
    definingClass = AdtimaClasses.ZADS_VIDEO_SUITE,
    name = "loadAds",
    parameters = emptyList(),
)

object ZAdsTrackingCheckInventoryFingerprint : Fingerprint(
    definingClass = AdtimaClasses.ZADS_TRACKING,
    name = "checkIfHaveInventory",
    parameters = listOf("Ljava/lang/String;"),
)

object ZAdsTrackingCheckInventoryListFingerprint : Fingerprint(
    definingClass = AdtimaClasses.ZADS_TRACKING,
    name = "checkIfHaveInventory",
    parameters = listOf("Ljava/util/ArrayList;"),
)

private const val ADTIMA_CLASS = "com.adtima.Adtima"
private const val LAT_CHECK =
    "Lcom/google/android/gms/ads/identifier/AdvertisingIdClient\$Info;->isLimitAdTrackingEnabled()Z"

val adtimaLimitAdTrackingField = findFieldDirect {
    findField {
        matcher {
            declaredClass = ADTIMA_CLASS
            name = "mIsLat"
            type = "int"
        }
    }.single()
}

val adtimaLimitAdTrackingTaskFingerprint = findMethodDirect {
    val isLat = adtimaLimitAdTrackingField()
    findMethod {
        matcher {
            paramCount = 0
            addInvoke(LAT_CHECK)
            addUsingField(isLat.descriptor)
        }
    }.single()
}

val adtimaSupportNetworkField = findFieldDirect {
    findField {
        matcher {
            declaredClass = ADTIMA_CLASS
            name = "SDK_SUPPORT_NETWORK"
        }
    }.single()
}

val adtimaUpdateSupportNetworkFingerprint = findMethodDirect {
    findMethod {
        matcher {
            declaredClass = ADTIMA_CLASS
            name = "updateSupportNetwork"
            paramCount = 0
            returnType = "void"
        }
    }.single()
}

val adtimaOfflineWindowFingerprint = findMethodDirect {
    findMethod {
        matcher {
            modifiers = Modifier.STATIC
            paramCount = 0
            returnType = "boolean"
            usingEqStrings("n")
            addInvoke { declaredClass(ADTIMA_CLASS) }
            addInvoke("Ljava/lang/System;->currentTimeMillis()J")
            addInvoke("Ljava/lang/Long;->longValue()J")
        }
    }.single()
}

val adtimaTrackingGateFingerprint = findMethodDirect {
    val window = adtimaOfflineWindowFingerprint()
    findMethod {
        matcher {
            modifiers = Modifier.STATIC
            paramCount = 0
            returnType = "boolean"
            addInvoke(window.descriptor)
        }
    }.single { it.descriptor != window.descriptor }
}
