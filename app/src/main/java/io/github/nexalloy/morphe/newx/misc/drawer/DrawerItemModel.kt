/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.misc.drawer

import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.ResourceType
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.getResourceId
import io.github.nexalloy.morphe.newx.models.resolveNewXIconDescriptor
import io.github.nexalloy.morphe.opcodeEnum
import io.github.nexalloy.morphe.parameters
import io.github.nexalloy.morphe.resourceLiteral
import org.luckypray.dexkit.DexKitBridge
import org.luckypray.dexkit.result.InstructionData
import org.luckypray.dexkit.result.MethodData
import java.lang.reflect.Modifier

private const val COMPOSER = "Landroidx/compose/runtime/Composer;"
private const val ARE_EQUAL =
    "Lkotlin/jvm/internal/Intrinsics;->areEqual(Ljava/lang/Object;Ljava/lang/Object;)Z"

internal object ItemTitleMapper : Fingerprint(
    definingClass = "Lcom/x/main/drawer/",
    isStatic = true,
    returnType = "Ljava/lang/String;",
    filters = listOf(resourceLiteral(ResourceType.STRING, "drawer_profile_title")),
) {
    override fun matchesMethod(method: MethodData) =
        method.parameters.count { it == COMPOSER } == 1 && method.dispatchedItemParameterIndex() != null
}

// R8 can reorder the item and add other parameters to both mappers.
private fun MethodData.dispatchedItemParameterIndex(): Int? {
    val types = parameters
    return types.indices.singleOrNull { index ->
        types[index].startsWith("L") && types[index] != COMPOSER && itemBranchStarts(index).isNotEmpty()
    }
}

/** Only the renderer parameter and direct title branches participate in tab navigation. */
internal data class DrawerItemModel(val itemType: String, val communitiesItem: String)

internal val DrawerIconMapper = findMethodDirect {
    val mapper = ItemTitleMapper()
    val base = mapper.parameters[mapper.dispatchedItemParameterIndex()!!]
    val icon = resolveNewXIconDescriptor()
    mapper.declaredClass!!.methods.single {
        Modifier.isStatic(it.accessFlags) && it.returnType?.descriptor == icon &&
            it.parameters.count { type -> type == base } == 1
    }
}

internal fun DexKitBridge.resolveDrawerItemModel(): DrawerItemModel {
    val titleMapper = ItemTitleMapper()
    val titleIndex = titleMapper.dispatchedItemParameterIndex()!!
    val base = titleMapper.parameters[titleIndex]
    val renderer = DrawerMenu.match()
    val iconMapper = renderer.instructionMatches.first().instruction.methodRef!!
    val itemWord = iconMapper.parameterWord(iconMapper.parameters.indexOf(base))
    val origins = renderer.method.registerFlow
    val parameters = renderer.method.paramTypes
    val itemIndex = renderer.method.instructions.mapNotNull { call ->
        if (call.methodRef != iconMapper) return@mapNotNull null
        origins.parameterIndexAt(call, call.register(itemWord))
    }.distinct().single()

    val branches = parseItemBranches(titleMapper, titleIndex)
    val profile = getResourceId(ResourceType.STRING, "drawer_profile_title")
    check(branches.values.any { profile in it })
    val title = getResourceId(ResourceType.STRING, "drawer_communities_title")
    val communities = branches.filterValues { title in it }.keys.single()
    return DrawerItemModel(parameters[itemIndex].descriptor, communities)
}

private fun MethodData.itemBranchStarts(itemIndex: Int): Map<String, List<Int>> {
    val code = instructions
    val origins = registerFlow
    fun InstructionData.isItem(register: Int) = origins.parameterIndexAt(this, register) == itemIndex

    val starts = mutableMapOf<String, MutableList<Int>>()
    for (test in code) {
        val index = test.index
        val (itemType, conditionRegister) = when (test.opcodeEnum) {
            Opcode.INSTANCE_OF -> {
                if (!test.isItem(test.register(1))) continue
                (test.classRef?.descriptor ?: continue) to test.register(0)
            }
            Opcode.INVOKE_STATIC -> {
                if (test.methodRef?.descriptor != ARE_EQUAL || test.registerCount != 2) continue
                val item = test.registers.singleOrNull { test.isItem(it) } ?: continue
                val singleton = test.registers.single { it != item }
                val read = origins.sourceAt(test, singleton) ?: continue
                val field = read.fieldRef ?: continue
                if (read.opcodeEnum != Opcode.SGET_OBJECT || field.declaredClass != field.type) continue
                val result = code.getOrNull(index + 1) ?: continue
                if (result.opcodeEnum != Opcode.MOVE_RESULT) continue
                field.type.descriptor to result.register(0)
            }
            else -> continue
        }
        // The compiler may hoist unrelated constants between the test and its branch.
        for (i in index + 1..minOf(index + 4, code.lastIndex)) {
            val insn = code[i]
            val op = insn.opcodeEnum
            if ((op == Opcode.IF_EQZ || op == Opcode.IF_NEZ) && insn.register(0) == conditionRegister) {
                val start = if (op == Opcode.IF_EQZ) i + 1 else insn.branchTargets.single()
                starts.getOrPut(itemType) { mutableListOf() } += start
                break
            }
            if (i == index + 1 && op == Opcode.MOVE_RESULT) continue
            if (insn.writeRegister == conditionRegister || insn.branchTargets.isNotEmpty() ||
                insn.methodRef != null
            ) break
        }
    }
    return starts
}

/** Follow the true arm of each item test and collect the titles loaded directly on that arm. */
private fun parseItemBranches(mapper: MethodData, itemIndex: Int): Map<String, Set<Int>> {
    val code = mapper.instructions
    return mapper.itemBranchStarts(itemIndex).mapValues { (_, branchStarts) ->
        val titles = mutableSetOf<Int>()
        val seen = mutableSetOf<Int>()
        val pending = ArrayDeque(branchStarts)
        while (pending.isNotEmpty()) {
            val index = pending.removeFirst()
            if (!seen.add(index)) continue
            val instruction = code[index]
            when (instruction.opcodeEnum) {
                Opcode.CONST, Opcode.CONST_4, Opcode.CONST_16, Opcode.CONST_HIGH16 ->
                    titles += instruction.literal!!.toInt()
                Opcode.PACKED_SWITCH, Opcode.SPARSE_SWITCH, Opcode.FILL_ARRAY_DATA ->
                    error("Unsupported drawer item mapper branch in ${mapper.descriptor}")
                else -> Unit
            }
            if (instruction.canFallThrough) pending += index + 1
            pending.addAll(instruction.branchTargets)
        }
        titles
    }
}
