/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.timeline

import io.github.nexalloy.AllowAbstract
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.constructorParameterIndex
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findFieldFromToString
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.findMethodListDirect
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.newx.models.TimelineModuleChildren
import io.github.nexalloy.morphe.string
import org.luckypray.dexkit.DexKitBridge
import org.luckypray.dexkit.result.MethodData
import java.lang.reflect.Modifier

private object NewXTimelineSuccessClassFingerprint : Fingerprint(
    definingClass = "Lcom/x/urt/",
    filters = listOf(string("Success(timelineType="), string(", timelineItems=")),
)

internal object NewXTimelineSuccessFingerprint : Fingerprint(
    classFingerprint = NewXTimelineSuccessClassFingerprint,
    name = "<init>",
    parameters = listOf("L", "L", "L", "Z", "Z"),
    returnType = "V",
)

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

internal object ConvertTimelineEntry : Fingerprint(
    isStatic = true,
    parameters = listOf(FRAGMENT, MODEL),
    returnType = TIMELINE_ITEM,
    filters = listOf(
        methodCall(smali = "Ljava/lang/Long;->parseLong(Ljava/lang/String;)J"),
        // NexAlloy: The module gains constructor parameters in 12.48. Match its model instead.
        methodCall(
            definingClass = { TimelineModuleChildren().declaredClass.descriptor },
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

internal object ContextualPostModel : Fingerprint(
    definingClass = "Lcom/x/models/",
    name = "toString",
    strings = listOf("ContextualPost(canonicalPost=", ", tweetInterstitial=", ", mediaVisibilityResults="),
)

private fun DexKitBridge.guardedPostFields() = listOf(
    ContextualPostModel().findFieldFromToString(", tweetInterstitial="),
    ContextualPostModel().findFieldFromToString(", mediaVisibilityResults="),
)

internal val ContextualPostConstructors = findMethodListDirect {
    Fingerprint(
        classFingerprint = ContextualPostModel,
        name = "<init>",
        filters = guardedPostFields().map { field ->
            fieldAccess(opcode = Opcode.IPUT_OBJECT, reference = { field })
        }
    ).matchAll(2..2).map { it.method }.sortedBy { it.descriptor }
}

internal val ContextualPostGateIndices: DexKitBridge.() -> List<Int> = {
    val fields = guardedPostFields()
    ContextualPostConstructors().flatMap { constructor ->
        fields.map(constructor::constructorParameterIndex).also { check(it.distinct().size == fields.size) }
    }
}
