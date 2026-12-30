package io.github.nexalloy.morphe.youtube.misc.feedcards

import android.view.ViewGroup
import app.morphe.extension.youtube.patches.utils.FeedVideoCardsPatch
import io.github.nexalloy.PatchExecutor
import io.github.nexalloy.morphe.shared.misc.proto.hookElement
import io.github.nexalloy.morphe.youtube.layout.originaltitles.hookCompactVideoTitle
import io.github.nexalloy.morphe.youtube.misc.litho.rendernext.hookRenderNextLayout
import io.github.nexalloy.morphe.youtube.misc.litho.rendernext.renderNextHookPatch
import io.github.nexalloy.morphe.youtube.misc.litho.text.lithoTextDrawablePatch
import io.github.nexalloy.morphe.youtube.misc.playertype.PlayerTypeHook
import io.github.nexalloy.morphe.youtube.misc.proto.elementProtoParserHookPatch
import io.github.nexalloy.morphe.youtube.video.information.VideoInformationPatch
import io.github.nexalloy.morphe.youtube.video.videoid.VideoId
import io.github.nexalloy.morphe.youtube.video.videoid.hookVideoId
import io.github.nexalloy.patch

/**
 * Finds the full width video cards of the feeds and the video of each card,
 * for the patches that draw on the thumbnails of feed videos.
 */
internal val feedVideoCardsHookPatch = patch(
    description = "Hooks the video cards of the feeds and finds their video ids.",
) {
    dependsOn(
        elementProtoParserHookPatch,
        // What is drawn on a thumbnail is hidden while its video plays in the feed.
        PlayerTypeHook,
        VideoInformationPatch,
        VideoId,
        // Reads the texts of the cards, drawn by Litho or RenderNext.
        renderNextHookPatch,
        // Finds where Litho draws a text of a card.
        lithoTextDrawablePatch,
    )

    // The elements of the videos include the thumbnail url with the video id,
    // and the texts of the video, which are matched to the texts of the laid out cards.
    hookElement(FeedVideoCardsPatch::onElementLoaded)

    // The next video that plays in the feed redraws the cards.
    hookVideoId(FeedVideoCardsPatch::onVideoLoaded)

    // Feed videos are Litho components and have no views of their own,
    // so the root host of each video is found when it is laid out.
    hookComponentHostLayout(FeedVideoCardsPatch::onComponentHostLayout)

    // Compact videos are not drawn by Litho, such as the videos of the watch history.
    hookCompactVideoTitle(FeedVideoCardsPatch::onCompactVideoBound)
}

private val layoutHooks = mutableListOf<(ViewGroup) -> Unit>()

// Both feed cards and portrait buttons are drawn by Litho or RenderNext.
internal fun PatchExecutor.hookComponentHostLayout(hook: (ViewGroup) -> Unit) {
    hookRenderNextLayout(hook)
    layoutHooks.add(hook)
    if (layoutHooks.size > 1) return
    FeedCardComponentHostLayoutFingerprint.hookMethod {
        after { param ->
            if (!param.hasThrowable()) layoutHooks.forEach { it(param.thisObject as ViewGroup) }
        }
    }
}
