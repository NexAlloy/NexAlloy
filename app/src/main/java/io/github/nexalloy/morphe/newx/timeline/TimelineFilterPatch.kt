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

// NexAlloy: Filter nullable URT items at the entry, item, and cached DB converters.
internal val FilterTimelineEntries: Patch = patch {
    val hideWhoToFollow = isPatchEnabled(HideWhoToFollow)
    val hideRecommendations = isPatchEnabled(HideRecommendationItems)
    val entryId = ::TimelineEntryId.method
    val networkConverters = listOf(
        ConvertTimelineEntry.method,
        ConvertTimelineItemFingerprint.method,
    )

    fun shouldFilter(entry: Any): Boolean {
        val id = entryId.invoke(entry) as? String ?: return false
        if (hideWhoToFollow && id.startsWith("who-to-follow") &&
            SettingsRegistry.getBooleanOrDefault(HIDE_WHO_TO_FOLLOW, false)
        ) {
            return true
        }
        if (hideRecommendations && isRecommendationEntryId(id)) {
            return true
        }
        return promotedMatcher?.let { isPromoted ->
            SettingsRegistry.getBooleanOrDefault(FILTER_PROMOTED_POSTS, true) &&
                isPromoted(entry, id)
        } == true
    }

    for (converter in networkConverters) {
        converter.hookMethod {
            after {
                val entry = it.result ?: return@after
                if (shouldFilter(entry)) {
                    it.result = null
                }
            }
        }
    }

    // SexAlloy: Filter cached DB rows independently so a DB mapper mismatch cannot disable network timeline filtering.
    runCatching {
        val dbMapper = ::DbTimelineEntryToItem.method
        val moduleItems = ::TimelineModuleItems.field.apply { isAccessible = true }
        val moduleItemEntry = ::TimelineModuleItemEntry.field.apply { isAccessible = true }

        fun filterModuleChildren(entry: Any): Boolean {
            if (!moduleItems.declaringClass.isInstance(entry)) return false
            val children = moduleItems.get(entry) as? List<*> ?: return false
            if (children.isEmpty()) return false
            var changed = false
            val kept = ArrayList<Any?>(children.size)
            for (wrapper in children) {
                val child = if (wrapper != null && moduleItemEntry.declaringClass.isInstance(wrapper)) {
                    moduleItemEntry.get(wrapper)
                } else {
                    null
                }
                if (child != null && (shouldFilter(child) || filterModuleChildren(child))) {
                    changed = true
                    continue
                }
                kept.add(wrapper)
            }
            if (!changed) return false
            if (kept.isEmpty()) return true
            moduleItems.set(entry, kept)
            return false
        }

        // Only filter on the outermost recursive DB mapper return so emptied modules are distinguished from originally-empty ones.
        val depth = ThreadLocal<Int>()
        dbMapper.hookMethod {
            before {
                depth.set((depth.get() ?: 0) + 1)
            }
            after {
                val remaining = (depth.get() ?: 0) - 1
                if (remaining > 0) {
                    depth.set(remaining)
                    return@after
                }
                depth.remove()
                val entry = it.result ?: return@after
                if (shouldFilter(entry) || filterModuleChildren(entry)) {
                    it.result = null
                }
            }
        }
    }.onFailure { err ->
        Logger.printException({ "FilterTimelineEntries: cached DB timeline filter unavailable" }, err)
    }
}
