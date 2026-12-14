package io.github.nexalloy.morphe.youtube.interaction.seekbar

import android.view.MotionEvent
import android.view.ViewGroup
import app.morphe.extension.youtube.patches.FeedThumbnailScrubPatch
import app.morphe.extension.youtube.patches.FeedVideoActionsPatch
import io.github.nexalloy.morphe.setExtensionIsPatchIncluded
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceScreenPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.youtube.interaction.copytext.ComponentHostDispatchTouchEventFingerprint
import io.github.nexalloy.morphe.youtube.misc.feedcards.feedVideoCardsHookPatch
import io.github.nexalloy.morphe.youtube.misc.litho.rendernext.hookRenderNextTouch
import io.github.nexalloy.morphe.youtube.misc.loadvideo.loadVideoHookPatch
import io.github.nexalloy.morphe.youtube.misc.settings.PreferenceScreen
import io.github.nexalloy.patch

@Suppress("unused")
val seekbarPatch = patch(
    name = "Seekbar",
    description = "Adds options to show old seekbar thumbnails, " +
            "disable precise seeking when swiping up on the seekbar, " +
            "slide to seek instead of playing at 2x speed when pressing and holding, " +
            "tapping the player seekbar to seek, " +
            "hiding the video player seekbar, " +
            "enabling seeking in live streams, " +
            "expanding the live stream DVR duration, " +
            "and scrubbing through feed video thumbnails to open a video at the selected time."
) {
    dependsOn(
        disablePreciseSeekingGesturePatch,
        enableSlideToSeekPatch,
        enableTapToSeekPatch,
        hideSeekbarPatch,
//        liveStreamDVRPatch,
        seekbarThumbnailPreviewPatch,
        feedVideoCardsHookPatch,
        loadVideoHookPatch,
    )

    PreferenceScreen.FEED_THUMBNAILS.addPreferences(
        PreferenceScreenPreference(
            key = "morphe_feed_thumbnail_scrub_screen",
            titleKey = "morphe_feed_thumbnail_scrub_title",
            summaryKey = "morphe_feed_thumbnail_scrub_summary",
            sorting = PreferenceScreenPreference.Sorting.UNSORTED,
            preferences = setOf(
                SwitchPreference("morphe_feed_thumbnail_scrub", summary = true),
                SwitchPreference("morphe_feed_thumbnail_scrub_open_on_release", summary = true),
            ),
        ),
    )
    setExtensionIsPatchIncluded(FeedThumbnailScrubPatch::class.java)

    // The touches of the root host are given to the extension, which starts the scrub.
    // When the extension handles the touch, it is not given to the children.
    ComponentHostDispatchTouchEventFingerprint.hookMethod {
        before {
            if (FeedVideoActionsPatch.onComponentHostTouch(
                    it.thisObject as ViewGroup, it.args[0] as MotionEvent
                )
            ) {
                it.result = true
            }
        }
    }

    // RenderNext draws the feed videos too, with a view group for each node of the element.
    hookRenderNextTouch(FeedVideoActionsPatch::onComponentHostTouch)
}
