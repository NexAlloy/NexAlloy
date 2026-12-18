package io.github.nexalloy.morphe.youtube.ad

import android.view.View
import app.morphe.extension.shared.Logger
import app.morphe.extension.shared.ResourceUtils
import app.morphe.extension.youtube.patches.components.AdsFilter
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedHelpers
import io.github.nexalloy.morphe.shared.ad.HideFullscreenAds
import io.github.nexalloy.morphe.shared.misc.litho.filter.addLithoFilter
import io.github.nexalloy.morphe.shared.misc.proto.hookElement
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.setExtensionIsPatchIncluded
import io.github.nexalloy.morphe.youtube.layout.hide.shelves.HideHorizontalShelves
import io.github.nexalloy.morphe.youtube.misc.contexthook.Endpoint
import io.github.nexalloy.morphe.youtube.misc.contexthook.addOSNameHook
import io.github.nexalloy.morphe.youtube.misc.contexthook.clientContextHookPatch
import io.github.nexalloy.morphe.youtube.misc.engagement.EngagementPanelHook
import io.github.nexalloy.morphe.youtube.misc.engagement.addEngagementPanelIdHook
import io.github.nexalloy.morphe.youtube.misc.litho.filter.LithoFilter
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_25_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_43_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_49_or_greater
import io.github.nexalloy.morphe.youtube.misc.proto.elementProtoParserHookPatch
import io.github.nexalloy.morphe.youtube.misc.settings.PreferenceScreen
import io.github.nexalloy.morphe.youtube.shared.BuildClientContextBodyConstructorFingerprint
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook
import java.lang.reflect.Modifier

val HideAds = patch(
    name = "Hide ads",
    description = "Adds options to hide general ads, Premium promotions and video ads.",
) {
    dependsOn(
        LithoFilter,
        clientContextHookPatch,
        EngagementPanelHook,
        HideHorizontalShelves,
        elementProtoParserHookPatch,

        HideFullscreenAds(PreferenceScreen.ADS),
        VersionCheck,
    )

    PreferenceScreen.ADS.addPreferences(
        SwitchPreference("morphe_hide_creator_store_shelf"),
//        SwitchPreference("morphe_hide_end_screen_store_banner"),
        SwitchPreference("morphe_hide_general_ads"),
        SwitchPreference("morphe_hide_merchandise_banners"),
        SwitchPreference("morphe_hide_paid_promotion_labels"),
        SwitchPreference("morphe_hide_player_popup_ads"),
        SwitchPreference("morphe_hide_self_sponsor_ads"),
        SwitchPreference("morphe_hide_shopping_links"),
        SwitchPreference("morphe_hide_video_ads"),
        SwitchPreference("morphe_hide_youtube_premium_promotions"),
    )

    setExtensionIsPatchIncluded(AdsFilter::class.java)
    addLithoFilter(AdsFilter())
    addEngagementPanelIdHook(AdsFilter::hidePlayerPopupAds)

    // Hide video ads

    PlayerBytesAdLayoutFingerprint.hookMethod {
        before { if (AdsFilter.hideVideoAds()) it.result = null }
    }

    // Keep expiration triggers so suppressed ad slots can be released.
    val category = ::adTriggerCategoryField.field
    LoadVideoAdsFingerprint.hookMethod {
        before {
            if (AdsFilter.hideVideoAds()) {
                it.args[0] = (it.args[0] as List<*>).filter { trigger -> category.getInt(trigger) == 6 }
            }
        }
    }
    if (is_21_25_or_greater) {
        val empty = PlayerBytesAdSchedulingFingerprint.method.returnType.getDeclaredMethod("empty")
        PlayerBytesAdSchedulingFingerprint.hookMethod {
            before { if (AdsFilter.hideVideoAds()) it.result = empty.invoke(null) }
        }
    }

    BuildClientContextBodyConstructorFingerprint.hookMethod(scopedHook(::BuildClientContextIsAutomotive.method) {
        after {
            it.result = AdsFilter.hideAds(it.result as Boolean)
        }
    })

    // Hide YouTube Premium promotions

    hookElement(AdsFilter::hideStatementBanner)

    // TODO Hide the end screen store banner at the second List.add call without filtering unrelated entries.

    // Hide get premium
    // 21.49+ does not have the view.
    if (!is_21_49_or_greater) {
        GetPremiumViewFingerprint.hookMethod {
            after {
                if (AdsFilter.hideGetPremiumView()) {
                    val view = it.thisObject as View
                    // Override the internal measurement of the layout with zero values.
                    XposedHelpers.callMethod(view, "setMeasuredDimension", 0, 0)
                }
            }
        }
    }

    // Hide player overlay view. This can be hidden with a regular litho filter
    // but an empty space remains. The layouts of the timely shelf are skipped
    // where the timely shelf reads them, also when an A/B flag skips the layout id check.
    val timelyShelfLayoutFlag = ::playerOverlayTimelyShelfLayoutFlag.field
    val timelyShelfLayoutType = timelyShelfLayoutFlag.declaringClass
    val optionalClass = classLoader.loadClass("j\$.util.Optional")
    val optionalOrElse = optionalClass.getMethod("orElse", Any::class.java)
    PlayerOverlayTimelyShelfFingerprint.hookMethod {
        before {
            if (AdsFilter.allowAds(true)) return@before
            val argument = it.args[0]
            val layout = if (optionalClass.isInstance(argument)) {
                optionalOrElse.invoke(argument, null)
            } else {
                argument
            }
            if (timelyShelfLayoutType.isInstance(layout) && timelyShelfLayoutFlag.getBoolean(layout)) {
                it.result = null
            }
        }
    }

    if (is_21_43_or_greater) {
        val batchMethods = ::playerOverlayTimelyShelvesMethods.dexMethodList
        if (batchMethods.isNotEmpty()) {
            val layoutField = ::playerOverlayTimelyShelvesLayout.field
            val mapType = ::playerOverlayTimelyShelvesMap.clazz
            val copyOf = mapType.declaredMethods.single {
                Modifier.isStatic(it.modifiers) && it.returnType == mapType &&
                    it.parameterTypes.contentEquals(arrayOf(Map::class.java))
            }.apply { isAccessible = true }

            batchMethods.forEach { method ->
                method.hookMethod {
                    before {
                        if (AdsFilter.allowAds(true)) return@before
                        val layouts = it.args[0] as Map<*, *>
                        // Keep the batch callback and its cleanup when the last shelf is removed.
                        val visibleLayouts = layouts.filterValues { entry ->
                            entry == null || !timelyShelfLayoutFlag.getBoolean(layoutField.get(entry))
                        }
                        if (visibleLayouts.size != layouts.size) {
                            it.args[0] = copyOf.invoke(null, visibleLayouts)
                        }
                    }
                }
            }
        }
    }

    // Hide ad views
    val adAttributionId = ResourceUtils.getIdIdentifier("ad_attribution")

    XposedHelpers.findAndHookMethod(
        View::class.java.name,
        lpparam.classLoader,
        "findViewById",
        Int::class.java.name,
        object : XC_MethodHook() {
            override fun afterHookedMethod(param: MethodHookParam) {
                if (param.args[0] == adAttributionId) {
                    Logger.printDebug { "Hide Ad Attribution View" }
                    AdsFilter.hideAdAttributionView(param.result as? View ?: return)
                }
            }
        })

    // Hide paid promotion label in miniplayer
    val subtitleId = ResourceUtils.getIdIdentifier("modern_miniplayer_subtitle_text")
    val findViewById = View::class.java.getDeclaredMethod("findViewById", Int::class.javaPrimitiveType)
    MiniplayerPaidPromotionLabelFingerprint.hookMethod(scopedHook(findViewById) {
        after {
            if (it.args[0] == subtitleId) {
                AdsFilter.hideMiniplayerPaidPromotionLabelView(it.result as? View ?: return@after)
            }
        }
    })

    setOf(
        Endpoint.BROWSE,
        Endpoint.SEARCH,
        Endpoint.NEXT,
    ).forEach { endpoint ->
        addOSNameHook(
            endpoint,
            AdsFilter::hideAds
        )
    }

    setOf(
        Endpoint.GET_WATCH,
        Endpoint.PLAYER,
    ).forEach { endpoint ->
        addOSNameHook(
            endpoint,
            AdsFilter::hideVideoAds
        )
    }

    addOSNameHook(Endpoint.REEL, AdsFilter::hideShortsAds)

    addOSNameHook(
        Endpoint.GUIDE,
        AdsFilter::overrideGuideOSName
    )
}
