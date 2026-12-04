package io.github.nexalloy.morphe.newx.ads

import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.string

private const val MODEL = "Lcom/x/models/"
private const val TIMELINE_ITEM = "${MODEL}timelines/items/"

private class PromotedMetadataFingerprint(model: String) : Fingerprint(
    definingClass = MODEL,
    name = "toString",
    strings = listOf(model),
    filters = listOf(
        string(", promotedMetadata="),
        fieldAccess(definingClass = "this", type = MODEL, opcode = Opcode.IGET_OBJECT, location = MatchAfterWithin(3)),
    ),
)

private val timelinePost = PromotedMetadataFingerprint("UrtTimelinePost(postResult=")
private val timelineUser = PromotedMetadataFingerprint("UrtTimelineUser(user=")
private val timelineTrend = PromotedMetadataFingerprint("TimelineTrend(thumbnailImageUrl=")
private val timelineEventSummary = PromotedMetadataFingerprint("EventSummary(title=")

internal val PromotedPostMetadata = findFieldDirect {
    timelinePost.instructionMatches.last().instruction.fieldRef!!
}

internal val PromotedUserMetadata = findFieldDirect {
    timelineUser.instructionMatches.last().instruction.fieldRef!!
}

internal val PromotedTrendMetadata = findFieldDirect {
    timelineTrend.instructionMatches.last().instruction.fieldRef!!
}

internal val PromotedEventSummaryMetadata = findFieldDirect {
    timelineEventSummary.instructionMatches.last().instruction.fieldRef!!
}

private val timelineTrendItem = Fingerprint(
    definingClass = TIMELINE_ITEM,
    name = "toString",
    strings = listOf("UrtTimelineTrend(timelineTrend="),
    filters = listOf(fieldAccess(definingClass = "this", type = MODEL, opcode = Opcode.IGET_OBJECT)),
)

internal val TrendInTimelineItem = findFieldDirect {
    timelineTrendItem.instructionMatches.single().instruction.fieldRef!!
}

private val timelineEventSummaryItem = Fingerprint(
    definingClass = TIMELINE_ITEM,
    name = "toString",
    strings = listOf("UrtTimelineEventSummary(eventSummary="),
    filters = listOf(
        string("UrtTimelineEventSummary(eventSummary="),
        fieldAccess(definingClass = "this", type = MODEL, opcode = Opcode.IGET_OBJECT, location = MatchAfterWithin(3)),
    ),
)

internal val EventSummaryInTimelineItem = findFieldDirect {
    timelineEventSummaryItem.instructionMatches.last().instruction.fieldRef!!
}
