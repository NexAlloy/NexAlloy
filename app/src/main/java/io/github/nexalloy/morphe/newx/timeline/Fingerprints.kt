/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.timeline

import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.findMethodListDirect
import io.github.nexalloy.morphe.methodCall

import io.github.nexalloy.AllowAbstract
import io.github.nexalloy.morphe.findMethodDirect

internal const val INTERSTITIAL = "Lcom/x/models/interstitial/"
private const val FRAGMENT = "Lcom/x/android/main/fragment/"
private const val MODEL = "Lcom/x/models/"
private const val TIMELINE_ITEM = "${MODEL}timelines/items/"

// NexAlloy: New X converts GraphQL entries and nested items to nullable URT models.
internal object ConvertTimelineItemFingerprint : Fingerprint(
    isStatic = true,
    parameters = listOf(FRAGMENT, MODEL, "J", "Ljava/lang/String;", MODEL),
    returnType = TIMELINE_ITEM,
    strings = listOf("SEE_MORE", "POLITICAL"),
)

private object TimelineEntryConverterFingerprint : Fingerprint(
    isStatic = true,
    parameters = listOf(FRAGMENT, MODEL),
    returnType = TIMELINE_ITEM,
    filters = listOf(
        methodCall(smali = "Ljava/lang/Long;->parseLong(Ljava/lang/String;)J"),
        methodCall(
            definingClass = TIMELINE_ITEM,
            name = "<init>",
            parameters = listOf("Ljava/util/List;", MODEL, MODEL, MODEL, "J", "Ljava/lang/String;", MODEL),
        ),
    ),
)

internal val ConvertTimelineEntry = findMethodDirect {
    TimelineEntryConverterFingerprint.match().method
}

@get:AllowAbstract
internal val TimelineEntryId = findMethodDirect {
    ConvertTimelineItemFingerprint().returnType!!.methods.single {
        it.paramTypes.isEmpty() && it.returnType?.descriptor == "Ljava/lang/String;"
    }
}

private object ContextualPostModel : Fingerprint(
    definingClass = "Lcom/x/models/",
    name = "toString",
    strings = listOf("ContextualPost(canonicalPost=", ", tweetInterstitial=", ", mediaVisibilityResults="),
)

internal val ContextualPostConstructors = findMethodListDirect {
    ContextualPostModel().declaredClass!!.methods.filter { method ->
        method.name == "<init>" && method.paramTypes.count { it.descriptor.startsWith(INTERSTITIAL) } == 2
    }.also { check(it.size == 2) }
}
