/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.timeline

import app.morphe.extension.crimera.settings.SettingsRegistry
import io.github.nexalloy.Patch
import io.github.nexalloy.hookMethod
import io.github.nexalloy.morphe.newx.ads.FILTER_PROMOTED_POSTS
import io.github.nexalloy.morphe.newx.ads.RemoveAds
import io.github.nexalloy.morphe.newx.ads.promotedEntryMatcher
import io.github.nexalloy.patch

// NexAlloy: Filter nullable URT items at the entry and item converters.
internal val FilterTimelineEntries: Patch = patch {
    val isPromoted = if (isPatchEnabled(RemoveAds)) promotedEntryMatcher() else null
    val hideWhoToFollow = isPatchEnabled(HideWhoToFollow)
    val hideVideosForYou = isPatchEnabled(HideVideosForYou)
    val entryId = ::TimelineEntryId.method
    for (converter in listOf(ConvertTimelineEntry.method, ConvertTimelineItemFingerprint.method)) {
        converter.hookMethod {
            after {
                val entry = it.result ?: return@after
                val id = entryId.invoke(entry) as? String ?: return@after
                if ((hideWhoToFollow && id.startsWith("who-to-follow") &&
                        SettingsRegistry.getBooleanOrDefault(HIDE_WHO_TO_FOLLOW, false)) ||
                    (hideVideosForYou && id.startsWith("video-carousel-") &&
                        SettingsRegistry.getBooleanOrDefault(HIDE_VIDEOS_FOR_YOU, false))
                ) {
                    it.result = null
                } else if (isPromoted != null &&
                    SettingsRegistry.getBooleanOrDefault(FILTER_PROMOTED_POSTS, true) &&
                    isPromoted(entry, id)
                ) {
                    it.result = null
                }
            }
        }
    }
}
