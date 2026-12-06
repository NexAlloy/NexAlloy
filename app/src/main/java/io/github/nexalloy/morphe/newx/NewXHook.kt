package io.github.nexalloy.morphe.newx

import io.github.nexalloy.morphe.newx.ads.RemoveAds
import io.github.nexalloy.morphe.newx.misc.canonicalurls.UseCanonicalUrls
import io.github.nexalloy.morphe.newx.misc.customsharingdomain.ClearTrackingParams
import io.github.nexalloy.morphe.newx.misc.customsharingdomain.CustomSharingDomain
import io.github.nexalloy.morphe.newx.misc.drawer.CustomizeDrawer
import io.github.nexalloy.morphe.newx.misc.mediatab.DefaultMediaTab
import io.github.nexalloy.morphe.newx.misc.mediatab.ProfilePhotosGrid
import io.github.nexalloy.morphe.newx.premium.RemovePremiumUpsell
import io.github.nexalloy.morphe.newx.settings.PikoSettings
import io.github.nexalloy.morphe.newx.timeline.HideVideosForYou
import io.github.nexalloy.morphe.newx.timeline.HideWhoToFollow
import io.github.nexalloy.morphe.newx.timeline.ShowSensitiveMedia

val NewXPatches = arrayOf(
    PikoSettings,
    RemoveAds,
    HideWhoToFollow,
    HideVideosForYou,
    ClearTrackingParams,
    CustomSharingDomain,
    CustomizeDrawer,
    DefaultMediaTab,
    ProfilePhotosGrid,
    ShowSensitiveMedia,
    UseCanonicalUrls,
    RemovePremiumUpsell,
)
