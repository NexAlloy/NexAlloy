package io.github.nexalloy.revanced.zalo.ads

import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.findMethodListDirect
import io.github.nexalloy.revanced.zalo.ZaloFeedKeys
import org.luckypray.dexkit.query.enums.StringMatchType
import org.luckypray.dexkit.result.MethodData
import java.lang.reflect.Modifier

// 26.11 strips Kotlin null-check strings such as "zinstantMediaType", so match the bind by shape.
object FeedAdsBindFingerprint : Fingerprint(
    definingClass = "Lcom/zing/zalo/social/presentation/timeline/components/ads/FeedItemZInstantAds;",
    parameters = listOf("L", "I", "L", "I"),
    returnType = "V",
)

object FeedAdsLayoutHeightFingerprint : Fingerprint(
    classFingerprint = FeedAdsBindFingerprint,
    name = "getZInstantLayoutHeight",
    returnType = "I",
)

val feedItemPreCheckFingerprint = findMethodDirect {
    findMethod {
        matcher {
            usingStrings(listOf(ZaloFeedKeys.PRE_CHECK), StringMatchType.Equals)
            returnType = "boolean"
            paramTypes(listOf("org.json.JSONObject"))
        }
    }.filter { candidate ->
        candidate.invokes.any { it.className == "org.json.JSONArray" && it.name == "get" }
    }.single()
}

object StoryAdsBindFingerprint : Fingerprint(
    strings = listOf("click_story_ad_cta", "click_name_story_ad", "send_message_story_ad"),
    returnType = "V",
)

object OutstreamAdsLayoutFingerprint : Fingerprint(
    strings = listOf("outstream_ads_close", "outstream_ads_skip", "skip_ads_second"),
    returnType = "V",
)

object AdsTemplateLayoutFingerprint : Fingerprint(
    strings = listOf("cta_ad_show"),
    returnType = "V",
)

object AdsNativeLayoutFingerprint : Fingerprint(
    name = "getStartTimeShow",
    returnType = "J",
    parameters = emptyList(),
    custom = { declaredClass { className(".AdsNativeLayout", StringMatchType.EndsWith) } },
)

// The ad item views implement it; an interface only declares it.
val advertisingItemFingerprints = findMethodListDirect {
    findMethod {
        matcher {
            name = "getAdvertisingContent"
            returnType = "com.zing.zalo.shortvideo.domain.entity.content.Content"
            paramCount = 0
        }
    }.filter { !Modifier.isAbstract(it.modifiers) }
}

internal const val STORY_ADS_ENABLE_KEY = "social@story@story_ads@enable"
internal const val COMMUNITY_ADS_ENABLE_KEY = "community.community_ads.enable"

val remoteConfigIntGetterFingerprint = findMethodDirect {
    fun configGettersCalledBy(key: String): Set<String> =
        findMethod { matcher { usingEqStrings(key) } }
            .map { site ->
                site.invokes.filter { it.isStaticStringIntToInt() }.map { it.descriptor }.toSet()
            }
            .reduce { acc, next -> acc intersect next }

    val descriptor = (configGettersCalledBy(STORY_ADS_ENABLE_KEY) intersect
        configGettersCalledBy(COMMUNITY_ADS_ENABLE_KEY)).single()
    getMethodData(descriptor)!!
}

private fun MethodData.isStaticStringIntToInt() =
    isMethod && Modifier.isStatic(modifiers) &&
        paramTypeNames == listOf("java.lang.String", "int") && returnTypeName == "int"

internal const val ZINSTANT_AD_ITEM_VIEW_CLASS = "com.zing.zalo.ui.widget.ZinstantAdItemView"
private const val MESSAGES_VIEW_CLASS = "com.zing.zalo.ui.maintab.msg.MessagesView"

val zinstantAdItemBindFingerprint = findMethodDirect {
    findMethod {
        matcher {
            declaredClass = ZINSTANT_AD_ITEM_VIEW_CLASS
            returnType = "void"
            paramCount = 3
        }
    }.single { it.paramTypeNames.drop(1) == listOf(MESSAGES_VIEW_CLASS, "boolean") }
}
