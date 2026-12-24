package io.github.nexalloy.morphe

import de.robv.android.xposed.XC_MethodReplacement
import io.github.nexalloy.hookMethod
import org.luckypray.dexkit.DexKitBridge
import org.luckypray.dexkit.result.FieldData
import org.luckypray.dexkit.result.InstructionData
import org.luckypray.dexkit.result.MethodData
import java.lang.reflect.Modifier

@Suppress("NOTHING_TO_INLINE")
inline fun setExtensionIsPatchIncluded(extension: Class<*>){
    extension.getDeclaredMethod("isPatchIncluded").hookMethod(XC_MethodReplacement.returnConstant(true))
}

private val MethodData.definingClass
    get() = this.declaredClass?.descriptor

private fun getParamTypeSigns(paramSigns: String): List<String> {
    val params = mutableListOf<String>()
    var left = 0
    var right = 0
    while (right < paramSigns.length) {
        val c = paramSigns[right]
        if (c == '[') {
            right++
            continue
        } else if (c == 'L') {
            val end = paramSigns.indexOf(';', right)
            right = end
        }
        val sign = paramSigns.substring(left, right + 1)
        params.add(sign)
        left = ++right
    }
    if (left != right) {
        throw IllegalStateException("Unknown signString: $paramSigns")
    }
    return params
}

val MethodData.parameters: List<String>
    get() {
        val idx1 = descriptor.indexOf("->")
        val idx2 = descriptor.indexOf("(", idx1 + 1)
        val idx3 = descriptor.indexOf(")", idx2 + 1)
        return getParamTypeSigns(descriptor.substring(idx2 + 1, idx3))
    }

internal fun String.isObjectDescriptor() = startsWith("L") || startsWith("[")

val InstructionData.opcodeEnum: Opcode get() = Opcode.fromInt(opcode)

/** Trace a named model field back to the argument stored on this instance. */
internal fun MethodData.constructorParameterIndex(field: FieldData): Int {
    val write = instructions.single {
        it.opcodeEnum == Opcode.IPUT_OBJECT && it.fieldRef == field && registerFlow.isReceiverAt(it, it.register(1))
    }
    return registerFlow.parameterIndexAt(write, write.register(0))
        ?: error("No unique constructor argument for ${field.descriptor} in $descriptor")
}

// X 12.54.2 reads the captured profile tuple through a getter instead of an inlined field read.
private fun MethodData.directGetterField(): FieldData {
    val code = instructions
    check(Modifier.isFinal(accessFlags) && paramCount == 0 && code.size == 2 &&
        code[0].opcodeEnum == Opcode.IGET_OBJECT && registerFlow.isReceiverAt(code[0], code[0].register(1)) &&
        code[1].opcodeEnum == Opcode.RETURN_OBJECT && code[1].register(0) == code[0].register(0)
    ) { "Not a direct field getter: $descriptor" }
    return code[0].fieldRef!!
}

/** Instance fields to follow from this method's receiver to the owner of a matched field read. */
internal fun MethodData.receiverFields(read: InstructionData): List<FieldData> {
    var current = read
    var receiver = read.register(1)
    val fields = mutableListOf<FieldData>()
    while (!registerFlow.isReceiverAt(current, receiver)) {
        current = registerFlow.producerAt(current, receiver)
            ?: error("No unique receiver for ${read.fieldRef} in $descriptor")
        when (current.opcodeEnum) {
            Opcode.IGET_OBJECT -> {
                fields += current.fieldRef!!
                receiver = current.register(1)
            }
            Opcode.INVOKE_VIRTUAL, Opcode.INVOKE_VIRTUAL_RANGE -> {
                fields += current.methodRef!!.directGetterField()
                receiver = current.register(0)
            }
            else -> error("Unexpected receiver source ${current.opcodeEnum} in $descriptor")
        }
    }
    return fields.reversed()
}

/** The append after a named StringBuilder component consumes its value. */
private inline fun <T : Any> MethodData.toStringReference(
    label: String,
    reference: (InstructionData) -> T?,
): T {
    val text = instructions.first { it.string?.contains(label) == true }
    val labelCall = instructions.first {
        it.methodRef?.definingClass == "Ljava/lang/StringBuilder;" &&
            it.registerCount >= 2 && registerFlow.sourceAt(it, it.register(1)) == text
    }
    val append = instructions.first {
        it.index > labelCall.index && it.methodRef?.definingClass == "Ljava/lang/StringBuilder;" &&
            it.methodRef!!.name == "append"
    }
    var source = registerFlow.producerAt(append, append.register(1))
    // Some models call Object.toString or String.valueOf before appending the field.
    while (source != null) {
        reference(source)?.let { return it }
        if (source.methodRef?.returnTypeName != "java.lang.String" || source.registerCount == 0) break
        val argument = registerFlow.producerAt(source, source.register(0)) ?: break
        if (argument.index >= source.index) break
        source = argument
    }
    error("Could not trace '$label' in $descriptor")
}

/** Resolves the field used for a named toString() component. Partial labels are allowed. */
fun MethodData.findFieldFromToString(fieldName: String): FieldData =
    toStringReference(fieldName) { it.fieldRef }

/** Resolves the getter used for a named toString() component. */
fun MethodData.findMethodFromToString(fieldName: String): MethodData =
    toStringReference(fieldName) { it.methodRef }

/**
 * Get the index of the first [Instruction] that matches the predicate, starting from [startIndex].
 *
 * @param startIndex Optional starting index to start searching from.
 * @return -1 if the instruction is not found.
 * @see indexOfFirstInstructionOrThrow
 */
fun MethodData.indexOfFirstInstruction(startIndex: Int = 0, filter: InstructionData.() -> Boolean): Int {
    require(startIndex >= 0)
    val code = instructions
    for (index in startIndex until code.size) {
        if (code[index].filter()) return index
    }
    return -1
}

/**
 * Get the index of matching instruction.
 *
 * @return -1 if the instruction is not found.
 * @see indexOfFirstInstructionOrThrow
 */
context(bridge: DexKitBridge)
fun MethodData.indexOfFirstInstruction(filter: InstructionFilter): Int = indexOfFirstInstruction(0, filter)

/**
 * Get the index of matching instruction, starting from [startIndex].
 *
 * @param startIndex Optional starting index to search from.
 * @return -1 if the instruction is not found.
 * @see indexOfFirstInstructionOrThrow
 */
context(bridge: DexKitBridge)
fun MethodData.indexOfFirstInstruction(startIndex: Int = 0, filter: InstructionFilter): Int {
    val method = this
    return indexOfFirstInstruction(startIndex) { filter.matches(method, this) }
}

/**
 * @return The index of the first opcode specified
 * @throws PatchException
 * @see indexOfFirstInstruction
 */
fun MethodData.indexOfFirstInstructionOrThrow(targetOpcode: Opcode): Int = indexOfFirstInstructionOrThrow(0, targetOpcode)

/**
 * @return The index of the first opcode specified, starting from the index specified.
 * @throws PatchException
 * @see indexOfFirstInstruction
 */
fun MethodData.indexOfFirstInstructionOrThrow(startIndex: Int = 0, targetOpcode: Opcode): Int =
    indexOfFirstInstructionOrThrow(startIndex) {
        opcode == targetOpcode.opCode
    }

/**
 * Get the index of the first [Instruction] that matches the predicate, starting from [startIndex].
 *
 * @return The index of the instruction.
 * @throws PatchException
 * @see indexOfFirstInstruction
 */
fun MethodData.indexOfFirstInstructionOrThrow(startIndex: Int = 0, filter: InstructionData.() -> Boolean): Int {
    val index = indexOfFirstInstruction(startIndex, filter)
    if (index < 0) {
        throw Exception("Could not find instruction index")
    }

    return index
}

/**
 * Get the index of matching instruction.
 *
 * @return The index of the instruction.
 * @throws PatchException
 * @see indexOfFirstInstruction
 */
context(bridge: DexKitBridge)
fun MethodData.indexOfFirstInstructionOrThrow(filter: InstructionFilter): Int = indexOfFirstInstructionOrThrow(0, filter)

/**
 * Get the index of matching instruction, starting from [startIndex].
 *
 * @return The index of the instruction.
 * @throws PatchException
 * @see indexOfFirstInstruction
 */
context(bridge: DexKitBridge)
fun MethodData.indexOfFirstInstructionOrThrow(startIndex: Int = 0, filter: InstructionFilter): Int {
    val method = this
    return indexOfFirstInstructionOrThrow(startIndex) { filter.matches(method, this) }
}

/**
 * Get the index of matching instruction,
 * starting from the end of the method and searching down.
 *
 * @return -1 if the instruction is not found.
 */
fun MethodData.indexOfFirstInstructionReversedOrThrow(targetOpcode: Opcode): Int = indexOfFirstInstructionReversedOrThrow {
    opcode == targetOpcode.ordinal
}

/**
 * Get the index of matching instruction,
 * starting from [startIndex] and searching down.
 *
 * @param startIndex Optional starting index to search down from. Searching includes the start index.
 * @return The index of the instruction.
 * @see indexOfFirstInstructionReversed
 */
fun MethodData.indexOfFirstInstructionReversedOrThrow(startIndex: Int? = null, filter: InstructionData.() -> Boolean): Int {
    val index = indexOfFirstInstructionReversed(startIndex, filter)

    if (index < 0) {
        throw Exception("Could not find instruction index")
    }

    return index
}

/**
 * Get the index of matching instruction,
 * starting from the end of the method and searching down.
 *
 * @return The index of the instruction.
 * @throws PatchException
 * @see indexOfFirstInstructionReversed
 */
context(bridge: DexKitBridge)
fun MethodData.indexOfFirstInstructionReversedOrThrow(filter: InstructionFilter): Int = indexOfFirstInstructionReversedOrThrow(null, filter)

/**
 * Get the index of matching instruction,
 * starting from [startIndex] and searching down.
 *
 * @param startIndex Optional starting index to search down from. Searching includes the start index.
 * @return The index of the instruction.
 * @see indexOfFirstInstructionReversed
 */
context(bridge: DexKitBridge)
fun MethodData.indexOfFirstInstructionReversedOrThrow(startIndex: Int? = null, filter: InstructionFilter): Int {
    val method = this
    return indexOfFirstInstructionReversedOrThrow(startIndex) {
        filter.matches(method, this)
    }
}

/**
 * Get the index of matching instruction,
 * starting from and [startIndex] and searching down.
 *
 * @param startIndex Optional starting index to search down from. Searching includes the start index.
 * @return -1 if the instruction is not found.
 * @see indexOfFirstInstructionReversedOrThrow
 */
fun MethodData.indexOfFirstInstructionReversed(startIndex: Int? = null, targetOpcode: Opcode): Int =
    indexOfFirstInstructionReversed(startIndex) {
        opcode == targetOpcode.ordinal
    }


/**
 * Get the index of matching instruction,
 * starting from and [startIndex] and searching down.
 *
 * @param startIndex Optional starting index to search down from. Searching includes the start index.
 * @return -1 if the instruction is not found.
 * @see indexOfFirstInstructionReversedOrThrow
 */
fun MethodData.indexOfFirstInstructionReversed(startIndex: Int? = null, filter: InstructionData.() -> Boolean): Int {
    val code = instructions
    val last = startIndex?.coerceAtMost(code.lastIndex) ?: code.lastIndex
    for (index in last downTo 0) {
        if (code[index].filter()) return index
    }
    return -1
}
