/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.models

import app.morphe.extension.newx.timeline.NewXTimelineFilter
import io.github.nexalloy.hookMethod
import io.github.nexalloy.patch

private fun timelineBridge(name: String, vararg types: Class<*>, resolve: (Array<Any?>) -> Any?) {
    NewXTimelineFilter::class.java.getDeclaredMethod(name, *types).hookMethod {
        before { it.result = resolve(it.args) }
    }
}

internal fun timelineGetter(name: String, read: (Any?) -> Any?) {
    timelineBridge(name, Any::class.java) { read(it[0]) }
}

internal val TimelineModelAdapter = patch {
    val immutableList = TimelineItemsImmutableListConverterFingerprint.method
    timelineBridge("immutableList", List::class.java) { immutableList.invoke(null, it[0]) }

    val postId = TimelinePostId.method
    timelineGetter("isTimelinePost", postId.declaringClass::isInstance)
    timelineGetter("getPostId") { postId.invoke(it) }
    timelineGetter("getPostEntryId", ::TimelinePostEntryId.field::get)
    timelineGetter("getPostClientEventInfo", ::TimelinePostClientEvent.field::get)
    timelineGetter("getPostPromotedMetadata", ::TimelinePostPromotedMetadata.field::get)
    val component = ::ClientEventComponent.field
    val isPromoted = NewXTimelineFilter::class.java
        .getDeclaredMethod("hasPromotedClientEventInfoComponent", String::class.java)
        .apply { isAccessible = true }
    timelineGetter("isPromotedClientEventInfo") { isPromoted.invoke(null, component.get(it)) }

    val conversation = VerticalConversationConstructor.constructor
    timelineGetter("isVerticalConversation", conversation.declaringClass::isInstance)
    timelineGetter("getVerticalConversationPostIds", ::VerticalConversationPostIds.field::get)
    timelineBridge("copyVerticalConversation", Any::class.java, List::class.java) { conversation.newInstance(it[1]) }

    val item = TimelineModuleItemConstructor.constructor
    timelineGetter("isTimelineModuleItem", item.declaringClass::isInstance)
    timelineGetter("getModuleItem", ::TimelineModuleItem.field::get)
    timelineGetter("isModuleItemDispensable", ::TimelineModuleItemDispensable.field::get)
    timelineBridge("copyModuleItem", Any::class.java, Any::class.java, Boolean::class.java) { item.newInstance(it[1], it[2]) }

    val module = TimelineModuleConstructor.constructor
    val fields = ::TimelineModuleFields.fieldList
    val children = ::TimelineModuleChildren.field
    val displayType = ::TimelineModuleDisplayType.field
    timelineGetter("isTimelineModule", module.declaringClass::isInstance)
    timelineGetter("getModuleInnerContent", children::get)
    timelineGetter("getModuleDisplayType", displayType::get)
    timelineGetter("getModuleEntryId", ::TimelineModuleEntryId.field::get)
    timelineGetter("getModuleClientEventInfo", ::TimelineModuleClientEvent.field::get)
    timelineBridge(
        "copyModule", Any::class.java, List::class.java, Any::class.java, Any::class.java,
        Any::class.java, Long::class.java, String::class.java, Any::class.java,
    ) { args ->
        // Only the children and repaired display type change. Read all other values from the original.
        val values = Array(fields.size) { index ->
            when (val field = fields[index]) {
                children -> args[1]
                displayType -> args[4]
                else -> field.get(args[0])
            }
        }
        module.newInstance(*values)
    }
}
