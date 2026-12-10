/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.timeline

import app.morphe.extension.crimera.settings.SettingsRegistry
import app.morphe.extension.shared.Logger
import io.github.nexalloy.Patch
import io.github.nexalloy.hookMethod
import io.github.nexalloy.morphe.newx.ads.FILTER_PROMOTED_POSTS
import io.github.nexalloy.patch

@Volatile
internal var promotedMatcher: ((Any, String) -> Boolean)? = null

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

private class DbFilterState(
    val filterWhoToFollow: Boolean,
    val filterVideosForYou: Boolean,
    val promotedMatcher: ((Any, String) -> Boolean)?,
) {
    val childFilteredStack = ArrayDeque<Boolean>()
}

// NexAlloy: Filter nullable URT items at the entry, item, and cached DB converters.
internal val FilterTimelineEntries: Patch = patch {
    val hideWhoToFollow = isPatchEnabled(HideWhoToFollow)
    val hideRecommendations = isPatchEnabled(HideRecommendationItems)
    val hideVideosForYou = isPatchEnabled(HideVideosForYou)
    val entryId = ::TimelineEntryId.method
    val networkConverters = listOf(
        ConvertTimelineEntry.method,
        ConvertTimelineItemFingerprint.method,
    )

    fun shouldFilter(
        entry: Any,
        filterWhoToFollow: Boolean,
        filterVideosForYou: Boolean,
        activePromotedMatcher: ((Any, String) -> Boolean)?,
    ): Boolean {
        val id = entryId.invoke(entry) as? String ?: return false
        if (filterWhoToFollow && id.startsWith("who-to-follow")) {
            return true
        }
        if (filterVideosForYou && id.startsWith("video-carousel-")) {
            return true
        }
        if (hideRecommendations && isRecommendationEntryId(id)) {
            return true
        }
        return activePromotedMatcher?.invoke(entry, id) == true
    }

    for (converter in networkConverters) {
        converter.hookMethod {
            after {
                val entry = it.result ?: return@after
                val filterWhoToFollow = hideWhoToFollow &&
                    SettingsRegistry.getBooleanOrDefault(HIDE_WHO_TO_FOLLOW, false)
                val filterVideosForYou = hideVideosForYou &&
                    SettingsRegistry.getBooleanOrDefault(HIDE_VIDEOS_FOR_YOU, false)
                val activePromotedMatcher = promotedMatcher?.takeIf {
                    SettingsRegistry.getBooleanOrDefault(FILTER_PROMOTED_POSTS, true)
                }
                if (shouldFilter(entry, filterWhoToFollow, filterVideosForYou, activePromotedMatcher)) {
                    it.result = null
                }
            }
        }
    }

    // SexAlloy: Filter cached DB rows independently so a DB mapper mismatch cannot disable network timeline filtering.
    runCatching {
        val dbMapper = ::DbTimelineEntryToItem.method
        val moduleItems = ::TimelineModuleItems.field.apply { isAccessible = true }

        // Snapshot filter config per outermost DB conversion so recursive passes agree on itemCount/myIndex, and drop emptied modules.
        val dbFilterState = ThreadLocal<DbFilterState>()
        dbMapper.hookMethod {
            before {
                val state = dbFilterState.get() ?: DbFilterState(
                    filterWhoToFollow = hideWhoToFollow &&
                        SettingsRegistry.getBooleanOrDefault(HIDE_WHO_TO_FOLLOW, false),
                    filterVideosForYou = hideVideosForYou &&
                        SettingsRegistry.getBooleanOrDefault(HIDE_VIDEOS_FOR_YOU, false),
                    promotedMatcher = promotedMatcher?.takeIf {
                        SettingsRegistry.getBooleanOrDefault(FILTER_PROMOTED_POSTS, true)
                    },
                ).also(dbFilterState::set)
                state.childFilteredStack.addLast(false)
            }
            after {
                val state = dbFilterState.get() ?: return@after
                val stack = state.childFilteredStack
                val hadFilteredChild = stack.removeLastOrNull() ?: false
                if (stack.isEmpty()) dbFilterState.remove()
                val entry = it.result ?: return@after
                val emptiedByFilter = hadFilteredChild &&
                    moduleItems.declaringClass.isInstance(entry) &&
                    (moduleItems.get(entry) as? List<*>)?.isEmpty() == true
                if (shouldFilter(entry, state.filterWhoToFollow, state.filterVideosForYou, state.promotedMatcher) || emptiedByFilter) {
                    it.result = null
                    if (stack.isNotEmpty()) {
                        stack[stack.lastIndex] = true
                    }
                }
            }
        }
    }.onFailure { err ->
        Logger.printException({ "FilterTimelineEntries: cached DB timeline filter unavailable" }, err)
    }
}
