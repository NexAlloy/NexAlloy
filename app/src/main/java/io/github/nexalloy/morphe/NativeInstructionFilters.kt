@file:OptIn(org.luckypray.dexkit.annotations.DexKitExperimentalApi::class)

package io.github.nexalloy.morphe

import org.luckypray.dexkit.DexKitBridge
import org.luckypray.dexkit.query.enums.StringMatchType
import org.luckypray.dexkit.query.matchers.InstructionMatcher
import org.luckypray.dexkit.query.matchers.InstructionMatcher.Operand
import org.luckypray.dexkit.query.matchers.base.StringMatcher

private fun descriptor(value: String) =
    StringMatcher(value, StringComparisonType.typeDeclarationToComparison(value).value)

private fun owner(value: String?) = value?.takeUnless { it == "this" }?.let(::descriptor)

private fun exact(value: String) = StringMatcher(value, StringMatchType.Equals)

/** A custom predicate or location requires the original Kotlin matcher for the entire sequence. */
context(bridge: DexKitBridge)
internal fun List<InstructionFilter>.nativeSequence(): List<InstructionMatcher>? {
    return mapIndexed { index, filter ->
        filter.nativeStep(index) ?: return null
    }
}

context(bridge: DexKitBridge)
private fun InstructionFilter.nativeStep(index: Int): InstructionMatcher? {
    // Match order matters for capturing operands, but not for existence. In particular,
    // MatchAfterLast and MatchBeforeFirst try the same positions in the opposite order.
    val position = location
    val before = position is InstructionLocation.MatchBeforeAnywhere ||
            position is InstructionLocation.MatchBeforeFirst ||
            position is InstructionLocation.MatchBeforeImmediately ||
            position is InstructionLocation.MatchBeforeWithin
    if (before && index == 0) return null
    val gap = when (position) {
        is InstructionLocation.MatchFirst -> if (index == 0) 0..0 else return null
        is InstructionLocation.MatchBeforeImmediately,
        is InstructionLocation.MatchAfterImmediately -> if (index > 0) 0..0 else return null
        is InstructionLocation.MatchAfterWithin -> 0..position.matchDistance
        is InstructionLocation.MatchBeforeWithin -> 0..position.matchDistance
        is InstructionLocation.MatchAfterAtLeast -> position.minimumDistanceFromLastInstruction..Int.MAX_VALUE
        is InstructionLocation.MatchAfterRange ->
            position.minimumDistanceFromLastInstruction..position.maximumDistanceFromLastInstruction
        is InstructionLocation.MatchAfterAnywhere, is InstructionLocation.MatchAfterLast,
        is InstructionLocation.MatchBeforeAnywhere, is InstructionLocation.MatchBeforeFirst -> 0..Int.MAX_VALUE
        else -> return null
    }
    val ops = when (this) {
        is OpcodeFilter -> listOf(opcode.opCode)
        is OpcodesFilter -> opcodes?.map { it.opCode }
        else -> null
    }
    fun literalStep(value: Long?) = if (value == null) {
        // A missing optional resource cannot match, including inside anyInstruction.
        InstructionMatcher(emptyList(), before = before, gap = gap)
    } else {
        InstructionMatcher(ops, Operand.Literal, literal = value, before = before, gap = gap)
    }

    fun typeStep(value: String) =
        InstructionMatcher(ops, Operand.Class, type = descriptor(value), before = before, gap = gap)

    return when (this) {
        is MethodCallFilter -> InstructionMatcher(
            ops, Operand.Method, owner = owner(definingClass), sameOwner = definingClass == "this",
            name = name?.let(::exact), type = returnType?.let(::descriptor),
            parameters = parameters?.map(::descriptor), before = before, gap = gap
        )
        is FieldAccessFilter -> InstructionMatcher(
            ops, Operand.Field, owner = owner(definingClass), sameOwner = definingClass == "this",
            name = name?.let(::exact), type = type?.let(::descriptor), before = before, gap = gap
        )
        is StringFilter -> InstructionMatcher(
            ops, Operand.String, type = StringMatcher(stringValue, comparison.value), before = before, gap = gap
        )
        is LiteralFilter -> literalStep(literalValue)
        is ResourceLiteralFilter -> literalStep(literalValue)
        is CheckCastFilter -> typeStep(typeValue)
        is InstanceOfFilter -> typeStep(typeValue)
        is NewInstanceFilter -> typeStep(typeValue)
        is AnyInstruction -> InstructionMatcher(
            before = before, gap = gap, alternatives = filters.map { it.nativeStep(0) ?: return null }
        )
        else -> if (javaClass == OpcodeFilter::class.java || javaClass == OpcodesFilter::class.java) {
            InstructionMatcher(ops, before = before, gap = gap)
        } else null
    }
}
