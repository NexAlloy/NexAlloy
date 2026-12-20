/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.misc.drawer

import io.github.nexalloy.AllowAbstract
import io.github.nexalloy.morphe.FieldReference
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.Match
import io.github.nexalloy.morphe.MethodReference
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.opcodeEnum
import io.github.nexalloy.morphe.parameters
import kotlinx.serialization.Serializable
import org.luckypray.dexkit.DexKitBridge
import org.luckypray.dexkit.result.ClassData
import org.luckypray.dexkit.result.FieldData
import org.luckypray.dexkit.result.InstructionData
import org.luckypray.dexkit.result.MethodData

private const val LANDING = "Lcom/x/main/landing/"
private const val FUNCTION1 = "Lkotlin/jvm/functions/Function1;"
private const val OBJECT = "Ljava/lang/Object;"
private val INVOKE_INTERFACE_OPCODES = listOf(Opcode.INVOKE_INTERFACE, Opcode.INVOKE_INTERFACE_RANGE)
private val INVOKE_FUNCTION1_OPCODES = INVOKE_INTERFACE_OPCODES +
    listOf(Opcode.INVOKE_VIRTUAL, Opcode.INVOKE_VIRTUAL_RANGE)

internal object NewXTabDataFingerprint : Fingerprint(
    definingClass = "Lcom/x/main/",
    name = "<init>",
    returnType = "V",
    filters = listOf(
        methodCall(
            opcode = Opcode.INVOKE_STATIC, name = "getEntries",
            parameters = emptyList(), returnType = "Lkotlin/enums/EnumEntries;",
        ),
        fieldAccess(opcode = Opcode.SGET_OBJECT, name = "COMMUNITIES"),
        fieldAccess(opcode = Opcode.SGET_OBJECT, name = "SPACES"),
        methodCall(
            opcode = Opcode.INVOKE_INTERFACE, definingClass = "Ljava/util/Map;", name = "put",
            parameters = listOf(OBJECT, OBJECT), returnType = OBJECT,
        ),
    ),
)

private fun DexKitBridge.resolveNavigationType(): String {
    val (entries, communities, spaces) = NewXTabDataFingerprint.instructionMatches
    val type = entries.instruction.methodRef!!.declaredClass!!
    for (tab in listOf(communities, spaces)) {
        val field = tab.instruction.fieldRef!!
        check(field.declaredClass == type && field.type == type) { "Inconsistent navigation enum anchors" }
    }
    return type.descriptor
}

@Serializable
internal data class DrawerTabNavigation(
    val componentConstructor: MethodReference,
    val communities: FieldReference,
    val tabChangeFunctionField: FieldReference,
    val closerField: FieldReference,
    @get:AllowAbstract val closerMethod: MethodReference,
    val closerArgField: FieldReference,
)

/** Function1 itself, or (12.52+) the concrete lambda class R8 types the tab callback field as. */
private fun ClassData.implementsFunction1() =
    descriptor == FUNCTION1 || interfaces.any { it.descriptor == FUNCTION1 }

/** Only calls inside the Communities item guard can be the extracted tab-change method. */
private fun Match.communitiesDispatches(): List<MethodData> {
    val code = method.instructions
    val start = instructionMatches.first().index
    val guard = (start + 1 until code.size).firstOrNull { index ->
        when (code[index].opcodeEnum) {
            Opcode.IF_EQZ, Opcode.IF_NE -> true
            Opcode.RETURN_OBJECT, Opcode.RETURN_VOID, Opcode.THROW -> return emptyList()
            else -> false
        }
    } ?: return emptyList()
    val end = code[guard].branchTargets.singleOrNull() ?: return emptyList()
    if (end <= guard) return emptyList()
    return (guard + 1 until end).mapNotNull { index ->
        val call = code[index]
        if (call.opcodeEnum != Opcode.INVOKE_VIRTUAL && call.opcodeEnum != Opcode.INVOKE_DIRECT) {
            return@mapNotNull null
        }
        call.methodRef?.takeIf {
            it.declaredClass == method.declaredClass && it.paramCount == 0 && it.returnType?.descriptor == "V"
        }
    }
}

/** Item-model drawers dispatch Communities from the landing component's item handler. */
private fun DexKitBridge.resolveItemDrawerTabNavigation(
    navigationType: String,
    model: DrawerItemModel,
): DrawerTabNavigation {
    val itemRead = fieldAccess(
        opcode = Opcode.SGET_OBJECT, definingClass = model.communitiesItem, type = model.communitiesItem,
    )
    val legacy = Fingerprint(
        definingClass = LANDING,
        parameters = listOf(model.itemType),
        returnType = "V",
        isStatic = false,
        filters = listOf(
            itemRead,
            fieldAccess(opcode = Opcode.SGET_OBJECT, definingClass = navigationType, name = "COMMUNITIES"),
            methodCall(
                definingClass = FUNCTION1, name = "invoke", parameters = listOf(OBJECT),
                returnType = OBJECT, opcodes = INVOKE_INTERFACE_OPCODES,
            ),
        ),
    ).matchOrNull()
    val method: MethodData
    val enumRead: InstructionData
    val tabChange: InstructionData
    if (legacy != null) {
        method = legacy.method
        enumRead = legacy.instructionMatches[1].instruction
        tabChange = legacy.instructionMatches[2].instruction
    } else {
        // 12.52+ moves the Communities branch into a no-argument component method called inside
        // the Communities item guard, and types the tab callback as its concrete Function1 class.
        method = Fingerprint(
            definingClass = LANDING,
            parameters = listOf(model.itemType),
            returnType = "V",
            isStatic = false,
            filters = listOf(itemRead),
        ).matchAll().flatMap { it.communitiesDispatches() }.single()
        enumRead = method.instructions.single { insn ->
            insn.opcodeEnum == Opcode.SGET_OBJECT && insn.fieldRef?.let {
                it.declaredClass.descriptor == navigationType && it.name == "COMMUNITIES"
            } == true
        }
        tabChange = method.instructions.single { insn ->
            val call = insn.methodRef ?: return@single false
            insn.index > enumRead.index && insn.opcodeEnum in INVOKE_FUNCTION1_OPCODES &&
                call.name == "invoke" && call.parameters == listOf(OBJECT) &&
                call.returnType?.descriptor == OBJECT && call.declaredClass!!.implementsFunction1()
        }
    }

    // Piko uses InlineActionRendererResolver.valueProvenanceAt for these same all-path checks.
    val origins = method.registerFlow
    check(origins.sourceAt(tabChange, tabChange.register(1)) == enumRead) {
        "Communities enum does not reach the tab callback in ${method.descriptor}"
    }

    // The first Object-argument invoke-interface after the tab change that receives a main/api
    // event on every path. The event read proves the call, independent of its distance.
    val (close, event) = method.instructions.asSequence().drop(tabChange.index + 1).firstNotNullOf { call ->
        if (call.opcodeEnum !in INVOKE_INTERFACE_OPCODES || call.registerCount != 2) return@firstNotNullOf null
        val ref = call.methodRef ?: return@firstNotNullOf null
        if (ref.parameters != listOf(OBJECT) || ref.returnType?.descriptor != "V") {
            return@firstNotNullOf null
        }
        val read = origins.sourceAt(call, call.register(1)) ?: return@firstNotNullOf null
        if (read.opcodeEnum != Opcode.SGET_OBJECT) return@firstNotNullOf null
        read.fieldRef?.takeIf { it.type.descriptor.startsWith("Lcom/x/main/api/") }?.let { call to it }
    }

    fun componentField(call: InstructionData): FieldData =
        origins.sourceAt(call, call.register(0))?.takeIf { read ->
            read.opcodeEnum == Opcode.IGET_OBJECT && read.fieldRef!!.declaredClass == method.declaredClass &&
                origins.isReceiverAt(read, read.register(1))
        }?.fieldRef ?: error("Expected a component receiver at ${call.index} in ${method.descriptor}")

    val tabField = componentField(tabChange)
    val closeField = componentField(close)
    val closeMethod = close.methodRef!!
    check(tabField.type.implementsFunction1() && closeField.type == closeMethod.declaredClass) {
        "Drawer tab-change or close receiver has changed type in ${method.descriptor}"
    }
    return DrawerTabNavigation(
        componentConstructor = method.declaredClass!!.methods.single { it.name == "<init>" }.toDexMethod(),
        communities = enumRead.fieldRef!!.toDexField(),
        tabChangeFunctionField = tabField.toDexField(),
        closerField = closeField.toDexField(),
        closerMethod = closeMethod.toDexMethod(),
        closerArgField = event.toDexField(),
    )
}

internal val drawerTabNavigation: DexKitBridge.() -> DrawerTabNavigation = {
    resolveItemDrawerTabNavigation(resolveNavigationType(), resolveDrawerItemModel())
}
