package io.github.nexalloy.morphe.youtube.layout.returnyoutubedislike

import app.morphe.extension.youtube.patches.ReturnYouTubeDislikePatch
import app.morphe.extension.youtube.patches.ReturnYouTubeDislikeVideoDetailsPatch
import io.github.nexalloy.morphe.shared.layout.returnyoutubedislike.hookLikeDislikeButtons
import io.github.nexalloy.morphe.shared.layout.returnyoutubedislike.hookVoteRequests
import io.github.nexalloy.morphe.shared.layout.returnyoutubedislike.returnYouTubeDislikePreferences
import io.github.nexalloy.morphe.shared.misc.proto.hookElement
import io.github.nexalloy.morphe.shared.misc.settings.preference.ListPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.shared.misc.textcomponent.hookLithoSpannableString
import io.github.nexalloy.morphe.shared.misc.textcomponent.lithoSpannableStringPatch
import io.github.nexalloy.morphe.shared.misc.textcomponent.textComponentPatch
import io.github.nexalloy.morphe.youtube.misc.feedcards.feedVideoCardsHookPatch
import io.github.nexalloy.morphe.youtube.misc.fix.videoactionbar.restoreOldVideoActionBarPatch
import io.github.nexalloy.morphe.youtube.misc.litho.rendernext.hookRenderNextLayout
import io.github.nexalloy.morphe.youtube.misc.litho.rendernext.renderNextHookPatch
import io.github.nexalloy.morphe.youtube.misc.playertype.PlayerTypeHook
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_23_or_greater
import io.github.nexalloy.morphe.youtube.misc.proto.elementProtoParserHookPatch
import io.github.nexalloy.morphe.youtube.misc.proto.entityPayloadHookPatch
import io.github.nexalloy.morphe.youtube.misc.proto.hookEntityPayload
import io.github.nexalloy.morphe.youtube.misc.settings.PreferenceScreen
import io.github.nexalloy.morphe.youtube.video.information.VideoInformationPatch
import io.github.nexalloy.morphe.youtube.video.videoid.VideoId
import io.github.nexalloy.morphe.youtube.video.videoid.hookPlayerResponseVideoId
import io.github.nexalloy.morphe.youtube.video.videoid.hookVideoId
import io.github.nexalloy.patch

val returnYouTubeDislikePatch = patch(
    name = "Return YouTube Dislike",
    description = "Adds an option to show the dislike count of videos with Return YouTube Dislike, " +
            "and the like count and like ratio on the thumbnails of feed videos."
) {
    dependsOn(
        textComponentPatch,
        lithoSpannableStringPatch,
        VideoId,
        VideoInformationPatch,
        PlayerTypeHook,
        // Finds the feed video cards for the like counts on their thumbnails.
        feedVideoCardsHookPatch,
        elementProtoParserHookPatch,
        entityPayloadHookPatch,
        // Finds the like and dislike buttons drawn by RenderNext.
        renderNextHookPatch,
        VersionCheck,
        restoreOldVideoActionBarPatch
    )

    PreferenceScreen.RETURN_YOUTUBE_DISLIKE.addPreferences(
        *returnYouTubeDislikePreferences(
            SwitchPreference("morphe_ryd_feed_like_count"),
            SwitchPreference("morphe_ryd_feed_like_ratio"),
            ListPreference("morphe_ryd_feed_counts_position")
        )
    )

    // region Inject newVideoLoaded event handler to update dislikes when a new video is loaded.

    hookVideoId(ReturnYouTubeDislikePatch::newVideoLoaded)

    // Hook the player response video ID, to start loading RYD sooner in the background.
    hookPlayerResponseVideoId(ReturnYouTubeDislikePatch::preloadVideoId)

    // endregion

    // Send the votes of the like, dislike and remove like button clicks to the API.
    hookVoteRequests(ReturnYouTubeDislikePatch::sendVote)

    hookLithoSpannableString(ReturnYouTubeDislikePatch::onLithoTextLoaded)

    hookLikeDislikeButtons(
        ReturnYouTubeDislikePatch::onComponentHostContentDescription,
        ReturnYouTubeDislikePatch::onYogaSetWidth
    )

    // The buttons drawn by RenderNext are found by the element keys of their views.
    if (is_21_23_or_greater) {
        hookRenderNextLayout(ReturnYouTubeDislikePatch::onRenderNextLayout)
    }

    // Adds the dislikes to the like count entities of the like and dislike buttons of the player,
    // when Force RenderNext draws them with RenderNext.
    hookEntityPayload(ReturnYouTubeDislikePatch::addDislikesToLikeCount)

    // Adds a dislikes row to the 'Video details' section of the description.
    hookElement(ReturnYouTubeDislikeVideoDetailsPatch::addDislikesRow)
}
