package io.github.nexalloy.morphe.newx.ads

import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.findClassDirect
import io.github.nexalloy.morphe.newx.models.TIMELINE_ITEM
import io.github.nexalloy.morphe.newx.models.modelField

private const val TREND_ITEM = "UrtTimelineTrend(timelineTrend="
private const val TREND = "TimelineTrend(thumbnailImageUrl="
private const val EVENT_ITEM = "UrtTimelineEventSummary(eventSummary="
private const val EVENT = "EventSummary(title="
private const val USER_ITEM = "UrtTimelineUser(user="
private const val STRING = "Ljava/lang/String;"

internal val TimelineRtbImageAd = findClassDirect {
    Fingerprint(
        definingClass = TIMELINE_ITEM,
        name = "toString",
        parameters = emptyList(),
        returnType = STRING,
        strings = listOf("UrtTimelineRtbImageAd(advertiserAvatarImageUrl="),
    )().declaredClass!!
}

internal val TrendInTimelineItem = modelField(TREND_ITEM, TREND_ITEM)
internal val TrendEntryId = modelField(TREND_ITEM, ", entryId=", STRING)
internal val TrendClientEvent = modelField(TREND_ITEM, ", clientEventInfo=")
internal val PromotedTrendMetadata = modelField(TREND, ", promotedMetadata=")
internal val PromotedTrendDescription = modelField(TREND, ", promotedDescription=", STRING)

internal val EventInTimelineItem = modelField(EVENT_ITEM, EVENT_ITEM)
internal val EventEntryId = modelField(EVENT_ITEM, ", entryId=", STRING)
internal val EventClientEvent = modelField(EVENT_ITEM, ", clientEventInfo=")
internal val PromotedEventMetadata = modelField(EVENT, ", promotedMetadata=")

// SexAlloy: Piko's model filter does not check promoted user entries.
internal val PromotedUserMetadata = modelField(USER_ITEM, ", promotedMetadata=")
