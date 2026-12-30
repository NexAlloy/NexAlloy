/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.models

import io.github.nexalloy.FindFieldFunc
import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findFieldListDirect
import io.github.nexalloy.morphe.instanceOf
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.newx.timeline.NewXTimelineSuccessFingerprint
import io.github.nexalloy.morphe.opcodeEnum
import io.github.nexalloy.morphe.string
import org.luckypray.dexkit.DexKitBridge
import org.luckypray.dexkit.result.FieldData
import org.luckypray.dexkit.result.MethodData

internal const val MODEL = "Lcom/x/models/"
internal const val TIMELINE_ITEM = "${MODEL}timelines/items/"
private const val LIST = "Ljava/util/List;"
private const val STRING = "Ljava/lang/String;"
private const val ITERABLE = "Ljava/lang/Iterable;"
private const val IMMUTABLE = "Lkotlinx/collections/immutable/"

private object NewXIconModel : Fingerprint(
    name = "toString",
    returnType = STRING,
    parameters = emptyList(),
    filters = listOf(string("Icon(drawableRes=")),
)

internal fun DexKitBridge.resolveNewXIconDescriptor() = NewXIconModel().declaredClass!!.descriptor

// 12.52 R8 moved the converter from an X utility class into kotlinx.collections.immutable.
// The Success constructor identifies the exact immutable list interface the host expects.
internal object TimelineItemsImmutableListConverterFingerprint : Fingerprint(
    isStatic = true,
    parameters = listOf(ITERABLE),
    returnType = { NewXTimelineSuccessFingerprint().paramTypes[1].descriptor },
    filters = listOf(
        instanceOf(type = { NewXTimelineSuccessFingerprint().paramTypes[1] }),
        methodCall(
            definingClass = "this", parameters = listOf(ITERABLE), returnType = IMMUTABLE,
            opcode = Opcode.INVOKE_STATIC,
        ),
    ),
) {
    override fun matchesMethod(method: MethodData): Boolean {
        val owner = method.declaredClass!!.descriptor
        return owner.startsWith("Lcom/x/") || owner.startsWith(IMMUTABLE)
    }
}

internal fun modelField(
    model: String,
    label: String,
    type: String = MODEL,
    opcode: Opcode = Opcode.IGET_OBJECT,
): FindFieldFunc {
    val modelToString = Fingerprint(
        definingClass = MODEL,
        name = "toString",
        parameters = emptyList(),
        returnType = STRING,
        strings = listOf(model),
        filters = listOf(
            string(label),
            fieldAccess(definingClass = "this", type = type, opcode = opcode, location = MatchAfterWithin(5)),
        ),
    )
    return findFieldDirect { modelToString.instructionMatches.last().instruction.fieldRef!! }
}

private const val POST = "UrtTimelinePost(postResult="
private const val MODULE = "UrtTimelineModule(innerContent="
private const val ITEM = "UrtTimelineModuleItem(item="
private const val VERTICAL = "VerticalConversation(allTweetIds="
private const val EVENT = "ClientEventInfo(component="

internal val TimelinePostResult = modelField(POST, POST)
internal val TimelinePostEntryId = modelField(POST, ", entryId=", STRING)
internal val TimelinePostClientEvent = modelField(POST, ", clientEventInfo=")
internal val TimelinePostPromotedMetadata = modelField(POST, ", promotedMetadata=")
internal val ClientEventComponent = modelField(EVENT, EVENT, STRING)

internal object TimelinePostId : Fingerprint(
    definingClass = { TimelinePostResult().declaredClass.descriptor },
    name = "getId",
    parameters = emptyList(),
    returnType = "L",
)

internal val VerticalConversationPostIds = modelField(VERTICAL, VERTICAL, LIST)

internal object VerticalConversationConstructor : Fingerprint(
    definingClass = { VerticalConversationPostIds().declaredClass.descriptor },
    name = "<init>",
    parameters = listOf(LIST),
)

internal val TimelineModuleItem = modelField(ITEM, ITEM, TIMELINE_ITEM)
internal val TimelineModuleItemDispensable = modelField(ITEM, ", isDispensable=", "Z", Opcode.IGET_BOOLEAN)

internal object TimelineModuleItemConstructor : Fingerprint(
    definingClass = { TimelineModuleItem().declaredClass.descriptor },
    name = "<init>",
    parameters = { listOf(TimelineModuleItem().type.descriptor, "Z") },
)

internal val TimelineModuleChildren = modelField(MODULE, MODULE, LIST)
internal val TimelineModuleDisplayType = modelField(MODULE, ", displayType=")
internal val TimelineModuleEntryId = modelField(MODULE, ", entryId=", STRING)
internal val TimelineModuleClientEvent = modelField(MODULE, ", clientEventInfo=")

internal object TimelineModuleConstructor : Fingerprint(
    definingClass = { TimelineModuleChildren().declaredClass.descriptor },
    name = "<init>",
    returnType = "V",
) {
    override fun matchesMethod(method: MethodData) =
        method.accessFlags and AccessFlags.SYNTHETIC.modifier == 0 && method.paramTypeNames.firstOrNull() != "int"
}

/** Match the fields in constructor argument order, even when R8 moves a parameter before storing it. */
internal fun MethodData.constructorFields(): List<FieldData> {
    val origins = this.registerFlow
    val writes = instructions.filter {
        it.opcodeEnum in Opcode.IPUT..Opcode.IPUT_SHORT &&
            origins.isReceiverAt(it, it.register(1)) && it.fieldRef!!.declaredClass == declaredClass
    }
    val byParameter = writes.groupBy { origins.parameterIndexAt(it, it.register(0)) }
    val fields = paramTypes.indices.map { byParameter.getValue(it).single().fieldRef!! }
    check(fields.distinct().size == fields.size)
    return fields
}

// Preserve every constructor argument, including feedback fields, when a module loses children.
internal val TimelineModuleFields = findFieldListDirect { TimelineModuleConstructor().constructorFields() }
