/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.ads

import io.github.nexalloy.morphe.newx.models.TimelineModelAdapter
import io.github.nexalloy.morphe.newx.models.timelineGetter
import io.github.nexalloy.PatchExecutor
import io.github.nexalloy.patch

internal val TimelineAdModelAdapter = patch {
    dependsOn(TimelineModelAdapter)

    val imageAd = ::TimelineRtbImageAd.clazz
    timelineGetter("isTimelineRtbImageAd", imageAd::isInstance)

    val trend = ::TrendInTimelineItem.field
    val metadata = ::PromotedTrendMetadata.field
    val description = ::PromotedTrendDescription.field
    timelineGetter("isTimelineTrend", trend.declaringClass::isInstance)
    timelineGetter("getTrendEntryId", ::TrendEntryId.field::get)
    timelineGetter("getTrendClientEventInfo", ::TrendClientEvent.field::get)
    timelineGetter("getTrendPromotedMetadata") { trend.get(it)?.let(metadata::get) }
    timelineGetter("getTrendPromotedDescription") { trend.get(it)?.let(description::get) }

    val event = ::EventInTimelineItem.field
    val promoted = ::PromotedEventMetadata.field
    timelineGetter("isTimelineEventSummary", event.declaringClass::isInstance)
    timelineGetter("getEventSummaryEntryId", ::EventEntryId.field::get)
    timelineGetter("getEventSummaryClientEventInfo", ::EventClientEvent.field::get)
    timelineGetter("getEventSummaryPromotedMetadata") { event.get(it)?.let(promoted::get) }
}

internal fun PatchExecutor.promotedEntryMatcher(): (Any, String) -> Boolean {
    val user = ::PromotedUserMetadata.field

    return { entry, id ->
        id.contains("promoted") || id.startsWith("ad-") || id.contains("-ad-") ||
            id.contains("superhero") || id.contains("rtb") ||
            (user.declaringClass.isInstance(entry) && user.get(entry) != null)
    }
}
