package io.github.nexalloy.morphe.newx.settings

import app.morphe.extension.crimera.settings.SettingsNode
import app.morphe.extension.crimera.settings.SettingsRegistry
import io.github.nexalloy.PatchExecutor
import io.github.nexalloy.morphe.newx.ads.FILTER_PROMOTED_POSTS
import io.github.nexalloy.morphe.newx.ads.RemoveAds
import io.github.nexalloy.morphe.newx.misc.canonicalurls.USE_CANONICAL_URLS
import io.github.nexalloy.morphe.newx.misc.canonicalurls.UseCanonicalUrls
import io.github.nexalloy.morphe.newx.misc.customsharingdomain.CUSTOM_SHARING_DOMAIN
import io.github.nexalloy.morphe.newx.misc.customsharingdomain.ClearTrackingParams
import io.github.nexalloy.morphe.newx.misc.customsharingdomain.CustomSharingDomain
import io.github.nexalloy.morphe.newx.misc.customsharingdomain.REMOVE_SHARE_TRACKING
import io.github.nexalloy.morphe.newx.misc.drawer.CustomizeDrawer
import io.github.nexalloy.morphe.newx.misc.drawer.registerDrawerSettings
import io.github.nexalloy.morphe.newx.misc.mediatab.DefaultMediaTab
import io.github.nexalloy.morphe.newx.misc.mediatab.ProfilePhotosGrid
import io.github.nexalloy.morphe.newx.misc.mediatab.registerProfileMediaSettings
import io.github.nexalloy.morphe.newx.premium.HIDE_PREMIUM_UPSELL
import io.github.nexalloy.morphe.newx.premium.RemovePremiumUpsell
import io.github.nexalloy.morphe.newx.timeline.HIDE_VIDEOS_FOR_YOU
import io.github.nexalloy.morphe.newx.timeline.HIDE_WHO_TO_FOLLOW
import io.github.nexalloy.morphe.newx.timeline.HideVideosForYou
import io.github.nexalloy.morphe.newx.timeline.HideWhoToFollow
import io.github.nexalloy.morphe.newx.timeline.SHOW_SENSITIVE_MEDIA
import io.github.nexalloy.morphe.newx.timeline.ShowSensitiveMedia

private const val CONTENT = "newx.content"
private const val LINKS = "newx.links"

internal fun PatchExecutor.registerNewXSettings() {
    if (listOf(
            RemoveAds, HideWhoToFollow, HideVideosForYou, RemovePremiumUpsell, ShowSensitiveMedia, UseCanonicalUrls
        ).any(::isPatchEnabled)
    ) {
        SettingsRegistry.registerCategory(
            CONTENT, "piko_newx_category_content_title", "piko_newx_category_content_summary",
            "ic_vector_bulleted_list", 200,
        )
        if (isPatchEnabled(RemoveAds)) {
            newXToggle(CONTENT, FILTER_PROMOTED_POSTS, "piko_newx_filter_promoted_posts", 100, true)
        }
        if (isPatchEnabled(HideWhoToFollow)) {
            newXToggle(CONTENT, HIDE_WHO_TO_FOLLOW, "piko_newx_hide_who_to_follow", 200, false)
        }
        if (isPatchEnabled(HideVideosForYou)) {
            newXToggle(CONTENT, HIDE_VIDEOS_FOR_YOU, "piko_newx_hide_videos_for_you", 260, false)
        }
        if (isPatchEnabled(RemovePremiumUpsell)) {
            newXToggle(CONTENT, HIDE_PREMIUM_UPSELL, "piko_newx_hide_premium_upsell", 200, true, reboot = true)
        }
        if (isPatchEnabled(ShowSensitiveMedia)) {
            newXToggle(CONTENT, SHOW_SENSITIVE_MEDIA, "piko_newx_show_sensitive_media", 300, true)
        }
        if (isPatchEnabled(UseCanonicalUrls)) {
            newXToggle(CONTENT, USE_CANONICAL_URLS, "piko_newx_canonical_urls", 400, true)
        }
    }
    if (isPatchEnabled(CustomSharingDomain) || isPatchEnabled(ClearTrackingParams)) {
        SettingsRegistry.registerCategory(
            LINKS, "piko_newx_category_links_title", "piko_newx_category_links_summary",
            "ic_vector_globe_stroke", 450,
        )
        if (isPatchEnabled(CustomSharingDomain)) {
            SettingsRegistry.registerTextInput(
                LINKS, CUSTOM_SHARING_DOMAIN,
                "piko_newx_custom_sharing_domain_title", "piko_newx_custom_sharing_domain_summary", 500,
            )
            SettingsRegistry.configureTextInput(
                CUSTOM_SHARING_DOMAIN, "", SettingsNode.InputKind.TEXT.ordinal, false,
                "Lapp/morphe/extension/newx/misc/CustomSharingDomainValidator;",
            )
        }
        if (isPatchEnabled(ClearTrackingParams)) {
            newXToggle(LINKS, REMOVE_SHARE_TRACKING, "piko_newx_remove_share_tracking_query", 520, true)
        }
    }
    val photosGrid = isPatchEnabled(ProfilePhotosGrid)
    if (photosGrid || isPatchEnabled(DefaultMediaTab)) registerProfileMediaSettings(photosGrid)
    if (isPatchEnabled(CustomizeDrawer)) registerDrawerSettings(appContext)
}

internal fun newXToggle(
    category: String,
    id: String,
    resource: String,
    order: Int,
    default: Boolean,
    reboot: Boolean = false,
    visible: Boolean = true,
) {
    SettingsRegistry.registerToggle(category, id, "${resource}_title", "${resource}_summary", order, visible)
    SettingsRegistry.configureToggle(id, default, reboot)
}
