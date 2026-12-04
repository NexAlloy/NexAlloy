/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.ads

import io.github.nexalloy.PatchExecutor

internal fun PatchExecutor.promotedEntryMatcher(
    onFailure: (Throwable) -> Unit = { throw it },
): (Any, String) -> Boolean {
    // SexAlloy: Resolve each ad model independently so one lookup failure does not disable entry-ID or other model checks.
    val promotedFields = buildList {
        runCatching { ::PromotedPostMetadata.field }.onSuccess(::add).onFailure(onFailure)
        runCatching { ::PromotedUserMetadata.field }.onSuccess(::add).onFailure(onFailure)
    }
    val nestedPromotedFields = buildList {
        runCatching { ::TrendInTimelineItem.field to ::PromotedTrendMetadata.field }
            .onSuccess(::add)
            .onFailure(onFailure)
        runCatching { ::EventSummaryInTimelineItem.field to ::PromotedEventSummaryMetadata.field }
            .onSuccess(::add)
            .onFailure(onFailure)
    }

    return { entry, id ->
        id.contains("promoted") || id.startsWith("ad-") || id.contains("-ad-") ||
            id.contains("superhero") || id.contains("rtb") ||
            promotedFields.any { it.declaringClass.isInstance(entry) && it.get(entry) != null } ||
            nestedPromotedFields.any { (container, promoted) ->
                container.declaringClass.isInstance(entry) &&
                    container.get(entry)?.let { nested ->
                        promoted.declaringClass.isInstance(nested) && promoted.get(nested) != null
                    } == true
            }
    }
}
