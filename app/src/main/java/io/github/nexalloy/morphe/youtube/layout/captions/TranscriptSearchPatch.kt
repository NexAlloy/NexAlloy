/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/5226
 * https://github.com/MorpheApp/morphe-patches/pull/6567
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.layout.captions

import android.graphics.Rect
import android.view.MotionEvent
import android.view.View
import app.morphe.extension.youtube.patches.captions.CopyTranscriptPatch
import app.morphe.extension.youtube.patches.captions.TranscriptSearchPatch
import io.github.nexalloy.morphe.setExtensionIsPatchIncluded
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceCategory
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceScreenPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceScreenPreference.Sorting
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.youtube.layout.flyout.flyoutPatch
import io.github.nexalloy.morphe.youtube.layout.sponsorblock.SponsorBarRect
import io.github.nexalloy.morphe.youtube.layout.sponsorblock.controlsOverlayHookPatch
import io.github.nexalloy.morphe.youtube.layout.sponsorblock.onControlsOverlayCreated
import io.github.nexalloy.morphe.youtube.misc.chapters.chaptersHookPatch
import io.github.nexalloy.morphe.youtube.misc.engagement.EngagementPanelHook
import io.github.nexalloy.morphe.youtube.misc.playercontrols.PlayerControlsOverlayVisibility
import io.github.nexalloy.morphe.youtube.misc.playertype.PlayerTypeHook
import io.github.nexalloy.morphe.youtube.misc.settings.PreferenceScreen
import io.github.nexalloy.morphe.youtube.video.information.VideoInformationPatch
import io.github.nexalloy.patch

private val copyTranscriptPatch = patch(
    description = "Adds transcript copying and file export to the transcript panel and Shorts menus.",
) {
    dependsOn(EngagementPanelHook, VideoInformationPatch, chaptersHookPatch, flyoutPatch)

    setExtensionIsPatchIncluded(CopyTranscriptPatch::class.java)
    EngagementPanelHeaderFingerprint.hookMethod {
        before { CopyTranscriptPatch.onPanelHeaderSetUp(it.args[0] as View?) }
    }
}

internal val transcriptSearchPatch = patch(
    description = "Adds spoken word search to the video transcript panel and player menu.",
) {
    dependsOn(
        captionsPatch,
        PlayerTypeHook,
        PlayerControlsOverlayVisibility,
        controlsOverlayHookPatch,
        // Hooks the header of the transcript panel.
        copyTranscriptPatch,
    )

    PreferenceScreen.CAPTIONS.addPreferences(
        PreferenceScreenPreference(
            key = "morphe_captions_advanced",
            dependency = CAPTIONS_ENABLED,
            sorting = Sorting.UNSORTED,
            preferences = setOf(
                PreferenceCategory(
                    key = "morphe_copy_transcript_category",
                    titleKey = "morphe_copy_transcript_title",
                    sorting = Sorting.UNSORTED,
                    preferences = setOf(
                        SwitchPreference("morphe_copy_transcript", summary = true),
                        SwitchPreference("morphe_copy_transcript_timestamps", summary = true),
                        SwitchPreference("morphe_copy_transcript_chapters", summary = true),
                        SwitchPreference("morphe_copy_transcript_shorts_flyout", summary = true),
                    )
                ),
                PreferenceCategory(
                    key = "morphe_transcript_search_category",
                    sorting = Sorting.UNSORTED,
                    preferences = setOf(
                        SwitchPreference("morphe_transcript_search", summary = true),
                        SwitchPreference("morphe_transcript_search_flyout", summary = true),
                    )
                )
            )
        )
    )

    setExtensionIsPatchIncluded(TranscriptSearchPatch::class.java)
    onControlsOverlayCreated(TranscriptSearchPatch::initializeOverlay)

    // Not hooked while drawing, so a seekbar without matches has no extra work for each frame.
    val rectangleField = ::SponsorBarRect.field
    SeekbarOnLayoutFingerprint.hookMethod {
        after {
            if (!it.hasThrowable()) {
                TranscriptSearchPatch.onSeekbarLayout(it.thisObject as View, rectangleField.get(it.thisObject) as Rect)
            }
        }
    }
    SeekbarOnTouchEventFingerprint.hookMethod {
        before { TranscriptSearchPatch.onSeekbarTouchEvent(it.thisObject as View, it.args[0] as MotionEvent) }
    }
}
