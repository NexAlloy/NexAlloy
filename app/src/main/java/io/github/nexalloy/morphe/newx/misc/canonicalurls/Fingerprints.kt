/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.misc.canonicalurls

import io.github.nexalloy.morphe.FieldReference
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.MethodReference
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.checkCast
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findFieldListDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.findMethodListDirect
import io.github.nexalloy.morphe.instanceOf
import io.github.nexalloy.morphe.isObjectDescriptor
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.newInstance
import io.github.nexalloy.morphe.newx.models.constructorFields
import io.github.nexalloy.morphe.newx.timeline.ContextualPostModel
import io.github.nexalloy.morphe.opcode
import io.github.nexalloy.morphe.opcodeEnum
import io.github.nexalloy.morphe.parameters
import kotlinx.serialization.Serializable
import org.luckypray.dexkit.DexKitBridge
import org.luckypray.dexkit.result.FieldData
import org.luckypray.dexkit.result.InstructionData
import org.luckypray.dexkit.result.MethodData
import java.lang.reflect.Modifier

private const val STRING = "Ljava/lang/String;"
private const val OBJECT = "Ljava/lang/Object;"
private const val NAVIGATION = "Lcom/x/navigation/"
private const val POST = "Lcom/x/urt/items/post/"
private const val HEADER = "Lcom/x/profile/header/"

private object UrlEntityModel : Fingerprint(
    definingClass = "Lcom/x/models/text/",
    name = "toString",
    parameters = emptyList(),
    returnType = STRING,
    strings = listOf("UrlEntity(displayUrl=", ", expandedUrl=", ", url="),
    // Both Kotlin lowerings read displayUrl, expandedUrl and url in declaration order.
    filters = List(3) { fieldAccess(opcode = Opcode.IGET_OBJECT, definingClass = "this", type = STRING) },
)

private object MentionEntityModel : Fingerprint(
    definingClass = "Lcom/x/models/text/",
    name = "toString",
    parameters = emptyList(),
    returnType = STRING,
    strings = listOf("MentionEntity(userId=", ", startIdx="),
)

internal val DisplayUrl = findFieldDirect { UrlEntityModel.instructionMatches[0].instruction.fieldRef!! }
internal val ExpandedUrl = findFieldDirect { UrlEntityModel.instructionMatches[1].instruction.fieldRef!! }
internal val ShortUrl = findFieldDirect { UrlEntityModel.instructionMatches[2].instruction.fieldRef!! }

private fun uriParseCall() = methodCall(smali = "Landroid/net/Uri;->parse(Ljava/lang/String;)Landroid/net/Uri;")
private fun uriAuthorityCall() = methodCall(smali = "Landroid/net/Uri;->getAuthority()Ljava/lang/String;")
private fun postIdCall() = methodCall(
    opcode = Opcode.INVOKE_INTERFACE, name = "getId", parameters = emptyList(), returnType = "L",
)

internal object TextEntityNavigation : Fingerprint(
    definingClass = NAVIGATION,
    returnType = "V",
    filters = listOf(
        instanceOf(type = { MentionEntityModel().declaredClass!! }),
        instanceOf(type = { UrlEntityModel().declaredClass!! }),
        fieldAccess(reference = ExpandedUrl, opcode = Opcode.IGET_OBJECT),
        uriParseCall(),
        uriAuthorityCall(),
        fieldAccess(reference = ShortUrl, opcode = Opcode.IGET_OBJECT),
        methodCall(opcode = Opcode.INVOKE_STATIC, definingClass = "this", parameters = listOf(STRING), returnType = STRING),
    ),
) {
    override fun matchesMethod(method: MethodData) =
        method.paramCount in 2..3 && method.parameters.all(String::isObjectDescriptor)
}

internal val NormalizeTextUrl = findMethodDirect {
    TextEntityNavigation.instructionMatches.last().instruction.methodRef!!
}

internal object PostLinkClick : Fingerprint(
    definingClass = POST,
    returnType = "V",
    filters = listOf(
        fieldAccess(reference = ExpandedUrl, opcode = Opcode.IGET_OBJECT),
        uriParseCall(),
        uriAuthorityCall(),
        fieldAccess(reference = ShortUrl, opcode = Opcode.IGET_OBJECT),
        methodCall(opcode = Opcode.INVOKE_STATIC, definingClass = NAVIGATION, returnType = STRING),
        postIdCall(),
        fieldAccess(opcode = Opcode.IGET_WIDE, type = "J"),
    ),
) {
    override fun matchesMethod(method: MethodData) =
        method.paramCount >= 2 && method.parameters.all(String::isObjectDescriptor)
}

internal val PostLinkEntity = findFieldDirect {
    val match = PostLinkClick.match()
    check(match.method.paramTypes[1] == ContextualPostModel().declaredClass)
    val urlRead = match.instructionMatches[3].instruction
    match.method.registerFlow.sourceAt(urlRead, urlRead.register(1))?.fieldRef!!
}

internal val PostLinkUrlBuilder = findMethodDirect {
    PostLinkClick.instructionMatches[4].instruction.methodRef!!
}

private object CardUrlActionModel : Fingerprint(
    definingClass = "Lcom/x/cards/api/",
    name = "toString",
    parameters = emptyList(),
    returnType = STRING,
    strings = listOf("Url(url="),
)

// The card callback can be merged into unrelated packages. The helper's arity also changes.
internal object CardNavigation : Fingerprint(
    isStatic = false,
    parameters = listOf(OBJECT),
    returnType = OBJECT,
    filters = listOf(
        instanceOf(type = { CardUrlActionModel().declaredClass!! }),
        fieldAccess(opcode = Opcode.IGET_OBJECT, type = STRING),
        methodCall(opcode = Opcode.INVOKE_STATIC, definingClass = NAVIGATION, returnType = STRING),
        postIdCall(),
        fieldAccess(opcode = Opcode.IGET_WIDE, type = "J"),
        methodCall(definingClass = POST, parameters = listOf(STRING, "J", "L", STRING), returnType = "L"),
    ),
)

internal val CardActionUrl = findFieldDirect { CardNavigation.instructionMatches[1].instruction.fieldRef!! }
internal val CardNavigationUrlBuilder = findMethodDirect { CardNavigation.instructionMatches[2].instruction.methodRef!! }

internal val CardContextualPost = findFieldDirect {
    val match = CardNavigation.match()
    val origins = match.method.registerFlow
    val (_, read, call, getId) = match.instructionMatches
    val url = read.instruction
    val builder = call.instruction
    check(url.fieldRef!!.declaredClass == CardUrlActionModel().declaredClass &&
        origins.sourceAt(builder, builder.register(0)) == url) {
        "Card navigation must consume the card URL as its first argument"
    }

    // Follow getId's receiver back to the contextual post captured by this callback.
    val id = getId.instruction
    val postRead = origins.sourceAt(id, id.register(0))?.takeIf {
        it.index > call.index && it.opcodeEnum == Opcode.IGET_OBJECT &&
            it.fieldRef!!.declaredClass == ContextualPostModel().declaredClass
    } ?: error("Could not resolve the contextual post for card navigation")
    origins.sourceAt(postRead, postRead.register(1))?.fieldRef!!
}

internal object ProfileLinkValues : Fingerprint(
    parameters = listOf(OBJECT),
    returnType = OBJECT,
    filters = listOf(
        fieldAccess(reference = DisplayUrl, opcode = Opcode.IGET_OBJECT),
        fieldAccess(reference = ShortUrl, opcode = Opcode.IGET_OBJECT),
        newInstance(HEADER),
    ),
)

// The builder is an R8-merged lambda. Trace the actual captured profile, including erased fields.
internal val ProfileUrlPath = findFieldListDirect {
    val match = ProfileLinkValues.match()
    match.method.receiverFieldsThroughGetters(match.instructionMatches.first().instruction)
}

// SexAlloy: X 12.54.1 reads the captured tuple through its plain getter instead of the field.
// Resolve such getters to their backing field so the runtime path stays a chain of field reads.
private fun MethodData.receiverFieldsThroughGetters(read: InstructionData): List<FieldData> {
    var current = read
    val fields = mutableListOf<FieldData>()
    while (true) {
        val receiver = current.register(if (current.fieldRef != null) 1 else 0)
        if (registerFlow.isReceiverAt(current, receiver)) break
        current = registerFlow.producerAt(current, receiver) ?: error("No single receiver source in $descriptor")
        fields += current.fieldRef ?: current.methodRef?.getterField()
            ?: error("Unsupported receiver source ${current.opcodeEnum} in $descriptor")
    }
    return fields.reversed()
}

private fun MethodData.getterField(): FieldData? {
    if (paramTypeNames.isNotEmpty() || Modifier.isStatic(modifiers)) return null
    val code = instructions
    if (code.size != 2 || code[1].opcodeEnum != Opcode.RETURN_OBJECT) return null
    val read = code[0].takeIf { it.opcodeEnum == Opcode.IGET_OBJECT } ?: return null
    if (code[1].register(0) != read.register(0) || !registerFlow.isReceiverAt(read, read.register(1))) return null
    return read.fieldRef
}

internal val ProfileLinkConstructors = findMethodListDirect {
    val match = ProfileLinkValues.match()
    val origins = match.method.registerFlow
    match.instructionMatches.take(2).map { field ->
        match.method.instructions.single { call ->
            val method = call.methodRef ?: return@single false
            if (method.name != "<init>" || !method.declaredClass!!.descriptor.startsWith(HEADER)) return@single false
            val index = method.parameters.withIndex().singleOrNull { it.value == STRING }?.index ?: return@single false
            origins.sourceAt(call, call.register(method.parameterWord(index))) == field.instruction
        }.methodRef!!
    }
}

internal object RichTextUrlDisplay : Fingerprint(
    definingClass = "Lcom/x/ui/common/text/",
    filters = listOf(
        instanceOf(type = { UrlEntityModel().declaredClass!! }),
        checkCast(type = { UrlEntityModel().declaredClass!! }),
        fieldAccess(reference = DisplayUrl, opcode = Opcode.IGET_OBJECT),
    ),
)

internal val RichTextEntity = findFieldDirect {
    val match = RichTextUrlDisplay.match()
    val display = match.instructionMatches.last().instruction
    match.method.registerFlow.sourceAt(display, display.register(1))?.fieldRef!!
}

// The renderer filters the supplied ranges before iterating over the visible entities.
internal val RichTextRangesIndex: DexKitBridge.() -> Int = {
    val method = RichTextUrlDisplay()
    val entity = RichTextEntity()
    val flow = method.registerFlow
    method.instructions.mapNotNull { read ->
        if (read.opcodeEnum != Opcode.IGET_OBJECT || read.fieldRef != entity) return@mapNotNull null
        val next = flow.producerAt(read, read.register(1)) ?: return@mapNotNull null
        if (next.methodRef?.name != "next") return@mapNotNull null
        val iterator = flow.producerAt(next, next.register(0)) ?: return@mapNotNull null
        if (iterator.methodRef?.name != "iterator") return@mapNotNull null
        flow.parameterIndexAt(iterator, iterator.register(0))
    }.distinct().single()
}

// Rebuild only the affected ranges and URL entities. The post's URL must stay intact for card navigation.
internal val RichTextRangeConstructor = findMethodDirect {
    RichTextEntity().declaredClass.methods.single { it.name == "<init>" }
}
internal val RichTextRangeFields = findFieldListDirect { RichTextRangeConstructor().constructorFields() }
internal val UrlEntityConstructor = findMethodDirect {
    val owner = UrlEntityModel().declaredClass!!
    val fields = owner.fields.count { !Modifier.isStatic(it.accessFlags) }
    owner.methods.single { it.name == "<init>" && it.paramCount == fields }
}
internal val UrlEntityFields = findFieldListDirect { UrlEntityConstructor().constructorFields() }

@Serializable
internal sealed interface UrlPickerShape {
    @Serializable
    data class Extracted(val method: MethodReference) : UrlPickerShape

    @Serializable
    data class Inlined(
        val method: MethodReference,
        val consumer: MethodReference,
        val expandedFields: List<FieldReference>,
        val argument: Int,
    ) : UrlPickerShape
}

// Both the null check and the authority policy branch to the call consuming the selected URL.
private fun MethodData.inlinedUrlPicker(): UrlPickerShape.Inlined? {
    val code = instructions
    val origins = this.registerFlow
    val sites = code.mapNotNull { gate ->
        if (gate.opcodeEnum != Opcode.IF_EQZ) return@mapNotNull null
        val end = gate.branchTargets.single()
        val call = code[end]
        val consumer = call.methodRef ?: return@mapNotNull null
        if (end <= gate.index || call.opcodeEnum != Opcode.INVOKE_STATIC || consumer.declaredClass != declaredClass ||
            consumer.parameters.firstOrNull() != STRING || consumer.returnTypeName != "java.lang.String"
        ) return@mapNotNull null
        val expanded = origins.sourceAt(gate, gate.register(0)) ?: return@mapNotNull null
        val base = origins.sourceAt(gate, call.register(0)) ?: return@mapNotNull null
        if (expanded.opcodeEnum != Opcode.IGET_OBJECT || base.opcodeEnum != Opcode.IGET_OBJECT ||
            expanded.fieldRef!!.typeSign != STRING || base.fieldRef!!.typeSign != STRING ||
            base.fieldRef == expanded.fieldRef || base.register(1) != expanded.register(1)
        ) return@mapNotNull null
        val block = code.subList(gate.index + 1, end)
        val parse = block.singleOrNull {
            it.methodRef?.descriptor == "Landroid/net/Uri;->parse(Ljava/lang/String;)Landroid/net/Uri;"
        } ?: return@mapNotNull null
        val normalized = origins.sourceAt(parse, parse.register(0)) ?: return@mapNotNull null
        val normalize = origins.producerAt(parse, parse.register(0)) ?: return@mapNotNull null
        if (normalize.methodRef?.declaredClass != declaredClass || normalize.methodRef?.parameters != listOf(STRING) ||
            origins.sourceAt(normalize, normalize.register(0)) != expanded
        ) return@mapNotNull null
        val authority = block.singleOrNull {
            it.index > parse.index && it.methodRef?.descriptor == "Landroid/net/Uri;->getAuthority()Ljava/lang/String;"
        } ?: return@mapNotNull null
        block.singleOrNull {
            it.index > authority.index && it.opcodeEnum == Opcode.IF_EQZ && end in it.branchTargets
        } ?: return@mapNotNull null
        if (origins.sourcesAt(call, call.register(0)) != setOf(base, normalized)) return@mapNotNull null
        val argument = origins.parameterIndexAt(expanded, expanded.register(1)) ?: return@mapNotNull null
        if (origins.parameterIndexAt(base, base.register(1)) != argument) return@mapNotNull null
        Triple(consumer, expanded.fieldRef!!, argument)
    }
    if (sites.size != 2) return null
    val consumer = sites.map { it.first }.distinct().single()
    check(code.count { it.methodRef == consumer } == sites.size)
    return UrlPickerShape.Inlined(
        method = toDexMethod(),
        consumer = consumer.toDexMethod(),
        expandedFields = sites.map { it.second.toDexField() },
        argument = sites.map { it.third }.distinct().single(),
    )
}

internal val urlPicker: DexKitBridge.() -> UrlPickerShape = {
    val owner = TextEntityNavigation().declaredClass!!.descriptor
    val extracted = Fingerprint(
        definingClass = owner,
        isStatic = true,
        parameters = listOf(STRING, STRING),
        returnType = STRING,
        filters = listOf(
            opcode(Opcode.IF_EQZ),
            methodCall(definingClass = owner, opcode = Opcode.INVOKE_STATIC, parameters = listOf(STRING), returnType = STRING),
            opcode(Opcode.MOVE_RESULT_OBJECT, MatchAfterImmediately()),
            uriParseCall(),
            opcode(Opcode.MOVE_RESULT_OBJECT, MatchAfterImmediately()),
            uriAuthorityCall(),
        ),
    ).matchAllOrNull().orEmpty().map { UrlPickerShape.Extracted(it.method.toDexMethod()) }
    val inlined = Fingerprint(
        definingClass = owner,
        returnType = "V",
        filters = listOf(uriParseCall(), uriAuthorityCall()),
    ).matchAllOrNull().orEmpty().mapNotNull { it.method.inlinedUrlPicker() }
    (extracted + inlined).single()
}
