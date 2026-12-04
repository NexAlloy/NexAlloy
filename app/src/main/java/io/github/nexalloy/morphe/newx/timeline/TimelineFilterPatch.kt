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

// SexAlloy: Keep SexAlloy's broader recommendation filter on NewX's shared timeline hook without duplicating hooks.
internal val HideRecommendationItems: Patch = patch(
    name = "Hide recommendation items",
    description = "Hides \"Who to follow\", \"Today's news\", suggested communities, creators to subscribe, pinned-post and bookmark reminders, and similar recommendation items.",
) {
    dependsOn(FilterTimelineEntries)
}

private fun isRecommendationEntryId(entryId: String): Boolean {
    val head = entryId.substringBefore('-')
    if (head == "cursor" || head == "Guide" || head.startsWith("semantic_core")) return false
    return head.startsWith("tweetdetail") ||
        head == "bookmarked" ||
        head == "toptabsrpusermodule" ||
        entryId.startsWith("community-to-join") ||
        entryId.startsWith("who-to-follow") ||
        entryId.startsWith("who-to-subscribe") ||
        entryId.startsWith("pinned-tweets") ||
        entryId.startsWith("messageprompt-") ||
        entryId.startsWith("stories")
}

// NexAlloy: Filter nullable URT items at the entry and item converters.
internal val FilterTimelineEntries: Patch = patch {
    val isPromoted = if (isPatchEnabled(RemoveAds)) promotedEntryMatcher() else null
    val hideWhoToFollow = isPatchEnabled(HideWhoToFollow)
    val hideRecommendations = isPatchEnabled(HideRecommendationItems)
    val entryId = ::TimelineEntryId.method
    for (converter in listOf(ConvertTimelineEntry.method, ConvertTimelineItemFingerprint.method)) {
        converter.hookMethod {
            after {
                val entry = it.result ?: return@after
                val id = entryId.invoke(entry) as? String ?: return@after
                if (hideWhoToFollow && id.startsWith("who-to-follow") &&
                    SettingsRegistry.getBooleanOrDefault(HIDE_WHO_TO_FOLLOW, false)
                ) {
                    it.result = null
                } else if (hideRecommendations && isRecommendationEntryId(id)) {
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
