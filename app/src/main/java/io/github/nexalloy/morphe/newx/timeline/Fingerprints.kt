/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.timeline

import io.github.nexalloy.AllowAbstract
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.StrictQuery
import io.github.nexalloy.morphe.StringComparisonType.CONTAINS
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.findMethodListDirect
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.string
import org.luckypray.dexkit.result.MethodData
import java.lang.reflect.Modifier

internal const val INTERSTITIAL = "Lcom/x/models/interstitial/"
private const val DATABASE_PACKAGE = "com.x.database."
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

private object TimelineModuleModel : Fingerprint(
    definingClass = TIMELINE_ITEM,
    name = "toString",
    filters = listOf(
        string("UrtTimelineModule(innerContent=", CONTAINS),
        fieldAccess(definingClass = "this", type = "Ljava/util/List;", opcode = Opcode.IGET_OBJECT, location = MatchAfterWithin(3)),
    ),
)

internal val TimelineModuleItems = findFieldDirect {
    TimelineModuleModel.instructionMatches.last().instruction.fieldRef!!
}

private object TimelineModuleItemModel : Fingerprint(
    definingClass = TIMELINE_ITEM,
    name = "toString",
    filters = listOf(
        string("UrtTimelineModuleItem(item=", CONTAINS),
        fieldAccess(definingClass = "this", type = TIMELINE_ITEM, opcode = Opcode.IGET_OBJECT, location = MatchAfterWithin(3)),
    ),
)

internal val TimelineModuleItemEntry = findFieldDirect {
    TimelineModuleItemModel.instructionMatches.last().instruction.fieldRef!!
}

@StrictQuery
internal object ConvertTimelineEntry : Fingerprint(
    isStatic = true,
    parameters = listOf(FRAGMENT, MODEL),
    returnType = TIMELINE_ITEM,
    filters = listOf(
        methodCall(smali = "Ljava/lang/Long;->parseLong(Ljava/lang/String;)J"),
        // NexAlloy: The module gains constructor parameters in 12.48. Match its model instead.
        methodCall(
            definingClass = { TimelineModuleModel().declaredClass!!.descriptor },
            name = "<init>",
        ),
    ),
)

// SexAlloy: Cached timelines reconstruct UrtTimelineItem instances from the DB mapper rather than network converters.
internal val DbTimelineEntryToItem = findMethodDirect {
    val itemInterface = ConvertTimelineItemFingerprint().returnType!!.name
    val mappers = findMethod {
        matcher {
            modifiers(Modifier.STATIC)
            returnType = itemInterface
            paramCount(2, Int.MAX_VALUE)
        }
    }
    val fromDatabaseRow = mappers.filter {
        it.paramTypeNames.firstOrNull()?.startsWith(DATABASE_PACKAGE) == true
    }
    val isRecursive: (MethodData) -> Boolean = { method ->
        method.invokes.any { it.descriptor == method.descriptor }
    }
    fromDatabaseRow.singleOrNull()
        ?: fromDatabaseRow.singleOrNull(isRecursive)
        ?: mappers.singleOrNull(isRecursive)
        ?: error(
            "expected one static $itemInterface mapper taking a $DATABASE_PACKAGE row, found " +
                "${fromDatabaseRow.size} of ${mappers.size} candidates",
        )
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
