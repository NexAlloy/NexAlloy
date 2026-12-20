/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.timeline

import app.morphe.extension.crimera.settings.SettingsRegistry
import app.morphe.extension.newx.timeline.NewXTimelineFilter
import app.morphe.extension.shared.Logger
import io.github.nexalloy.Patch
import io.github.nexalloy.hookMethod
import io.github.nexalloy.morphe.newx.ads.FILTER_PROMOTED_POSTS
import io.github.nexalloy.morphe.newx.models.TimelineModelAdapter
import io.github.nexalloy.morphe.newx.models.TimelineModuleChildren
import io.github.nexalloy.patch

/** Installs the shared single-pass timeline filter hook used by individual features. */
internal val FilterTimelineEntries: Patch = patch {
    dependsOn(TimelineModelAdapter)

    NewXTimelineSuccessFingerprint.hookMethod {
        // p2 follows the receiver and timeline type in the Success constructor.
        before { it.args[1] = NewXTimelineFilter.filterTimelineItems(it.args[1]) }
    }
}

// SexAlloy: Promoted entries Piko's model filter does not cover, such as promoted users.
@Volatile
internal var promotedMatcher: ((Any, String) -> Boolean)? = null

// SexAlloy: Keep SexAlloy's broader recommendation filter on its own converter hooks.
internal val HideRecommendationItems: Patch = patch(
    name = "Hide recommendation items",
    description = "Hides \"Who to follow\", \"Today's news\", suggested communities, creators to subscribe, pinned-post and bookmark reminders, and similar recommendation items.",
) {
    dependsOn(FilterConvertedEntries)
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

private class DbFilterState(val promotedMatcher: ((Any, String) -> Boolean)?) {
    val childFilteredStack = ArrayDeque<Boolean>()
}

// SexAlloy: Filter nullable URT items at the entry, item, and cached DB converters.
internal val FilterConvertedEntries: Patch = patch {
    val hideRecommendations = isPatchEnabled(HideRecommendationItems)
    val entryId = ::TimelineEntryId.method
    val networkConverters = listOf(
        ConvertTimelineEntry.method,
        ConvertTimelineItemFingerprint.method,
    )

    fun activePromotedMatcher() = promotedMatcher?.takeIf {
        SettingsRegistry.getBooleanOrDefault(FILTER_PROMOTED_POSTS, true)
    }

    fun shouldFilter(entry: Any, matcher: ((Any, String) -> Boolean)?): Boolean {
        val id = entryId.invoke(entry) as? String ?: return false
        if (hideRecommendations && isRecommendationEntryId(id)) {
            return true
        }
        return matcher?.invoke(entry, id) == true
    }

    for (converter in networkConverters) {
        converter.hookMethod {
            after {
                val entry = it.result ?: return@after
                if (shouldFilter(entry, activePromotedMatcher())) {
                    it.result = null
                }
            }
        }
    }

    // SexAlloy: Filter cached DB rows independently so a DB mapper mismatch cannot disable network timeline filtering.
    runCatching {
        val dbMapper = ::DbTimelineEntryToItem.method
        val moduleItems = ::TimelineModuleChildren.field.apply { isAccessible = true }

        // Snapshot filter config per outermost DB conversion so recursive passes agree on itemCount/myIndex, and drop emptied modules.
        val dbFilterState = ThreadLocal<DbFilterState>()
        dbMapper.hookMethod {
            before {
                val state = dbFilterState.get() ?: DbFilterState(activePromotedMatcher()).also(dbFilterState::set)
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
                if (shouldFilter(entry, state.promotedMatcher) || emptiedByFilter) {
                    it.result = null
                    if (stack.isNotEmpty()) {
                        stack[stack.lastIndex] = true
                    }
                }
            }
        }
    }.onFailure { err ->
        Logger.printException({ "FilterConvertedEntries: cached DB timeline filter unavailable" }, err)
    }
}
