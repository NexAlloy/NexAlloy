/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.ads

import io.github.nexalloy.PatchExecutor

internal fun PatchExecutor.promotedEntryMatcher(): (Any, String) -> Boolean {
    val promotedFields = listOf(::PromotedPostMetadata.field, ::PromotedUserMetadata.field)
    val nestedPromotedFields = listOf(
        ::TrendInTimelineItem.field to ::PromotedTrendMetadata.field,
        ::EventSummaryInTimelineItem.field to ::PromotedEventSummaryMetadata.field,
    )

    return { entry, id ->
        id.contains("promoted") || id.startsWith("ad-") || id.contains("-ad-") ||
            id.contains("superhero") || id.contains("rtb") ||
            promotedFields.any { it.declaringClass.isInstance(entry) && it.get(entry) != null } ||
            nestedPromotedFields.any { (container, promoted) ->
                container.declaringClass.isInstance(entry) &&
                    container.get(entry)?.let(promoted::get) != null
            }
    }
}
