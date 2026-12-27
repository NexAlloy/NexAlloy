package io.github.nexalloy.morphe.youtube.misc.verticalscroll

import io.github.nexalloy.morphe.youtube.insertLiteralOverride
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_18_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_33_or_greater
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook

val fixVerticalScrollPatch = patch(
    description = "Fixes issues with refreshing the feed when the first component is of type EmptyComponent, " +
            "stops the watch page from scrolling to the related videos when the video ends, " +
            "makes the \"More videos\" button of the fullscreen player always open the related videos, " +
            "and stops the related videos from covering the seekbar of the fullscreen player.",
) {
    dependsOn(VersionCheck)

    if (is_21_18_or_greater) {
        // Can cause issues with scrolling.
        insertLiteralOverride(45782902L)
    }

    if (is_21_33_or_greater) {
        // A/B test: when the video ends, the list below the player scrolls down to the
        // related videos and hides the title, the action buttons and the comments.
        ScrollToRelatedItemsOnVideoEndFingerprint.hookMethod {
            before { it.result = null }
        }
    }

    // The "More videos" button of the fullscreen player opens the related videos only if their panel peeks.
    // The panel can be left in another state, such as hidden while the time bar is scrubbed,
    // and the button then does nothing until the device is rotated. The panel is opened from any state.
    FullscreenMoreVideosButtonFingerprint.hookMethod(scopedHook(::fullscreenMoreVideosPanelStateMethod.method) {
        after { it.result = true }
    })

    // The panel sets how much of it peeks after the height of its filter bar changes. Without filters the height
    // stays at the initial value of zero, and the panel is shown half open over the seekbar (#5871).
    // The height of the filter bar starts from -1 instead, so the layout of an empty filter bar is not ignored.
    val lastHeight = ::relatedVideosPanelLastHeight.field
    RelatedVideosPanelLayoutListenerConstructorFingerprint.hookMethod {
        after {
            if (!it.hasThrowable() && it.args[1] == true) lastHeight.setInt(it.thisObject, -1)
        }
    }

    CanScrollVerticallyFingerprint.hookMethod(scopedHook(::canScrollVerticallyMethod.method) {
        after { it.result = false }
    })
}
