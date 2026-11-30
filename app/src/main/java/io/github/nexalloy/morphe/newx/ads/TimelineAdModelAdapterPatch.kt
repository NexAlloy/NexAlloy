/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.ads

import io.github.nexalloy.PatchExecutor

internal fun PatchExecutor.promotedEntryMatcher(): (Any, String) -> Boolean {
    val promotedFields = listOf(::PromotedPostMetadata.field, ::PromotedUserMetadata.field)
    val trendField = ::TrendInTimelineItem.field
    val promotedTrend = ::PromotedTrendMetadata.field

    return { entry, id ->
        id.contains("promoted") || id.startsWith("ad-") || id.contains("-ad-") ||
            id.contains("superhero") || id.contains("rtb") ||
            promotedFields.any { it.declaringClass.isInstance(entry) && it.get(entry) != null } ||
            (trendField.declaringClass.isInstance(entry) &&
                trendField.get(entry)?.let(promotedTrend::get) != null)
    }
}
