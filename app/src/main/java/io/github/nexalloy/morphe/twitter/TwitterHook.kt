package io.github.nexalloy.morphe.twitter

import io.github.nexalloy.Patch
import io.github.nexalloy.morphe.newx.timeline.HideRecommendationItems
import io.github.nexalloy.morphe.twitter.misc.blur.DisableBlur
import io.github.nexalloy.morphe.twitter.premium.downloads.UnlockDownloads
import io.github.nexalloy.morphe.twitter.timeline.banner.HideBanner
import io.github.nexalloy.morphe.twitter.timeline.forceTranslate.ForceTranslate
import io.github.nexalloy.morphe.twitter.timeline.showpollresults.ShowPollResults

// Fork-specific X patches that complement upstream Piko NewXPatches without overlapping them.
val TwitterExtraPatches: Array<Patch> = arrayOf(
    HideRecommendationItems,
    UnlockDownloads,
    ForceTranslate,
    ShowPollResults,
    HideBanner,
    DisableBlur,
)
