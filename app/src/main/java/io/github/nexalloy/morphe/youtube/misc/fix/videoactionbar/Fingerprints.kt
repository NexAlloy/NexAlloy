package io.github.nexalloy.morphe.youtube.misc.fix.videoactionbar

import io.github.nexalloy.AllowAbstract
import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.SkipTest
import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.checkCast
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findFieldListDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.findMethodListDirect
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.opcode
import io.github.nexalloy.morphe.string
import io.github.nexalloy.morphe.youtube.shared.CLIENT_INFO_CLASS
import io.github.nexalloy.morphe.youtube.shared.WatchNextResponseParserFingerprint
import org.luckypray.dexkit.DexKitBridge

context(dexkit: DexKitBridge)
private fun requestUriMatches() = Fingerprint(
    returnType = "Landroid/net/Uri\$Builder;",
    parameters = listOf(),
    filters = listOf(
        string("asig"),
        checkCast("Ljava/lang/String;"),
        methodCall("Landroid/net/Uri\$Builder;->appendQueryParameter(Ljava/lang/String;Ljava/lang/String;)Landroid/net/Uri\$Builder;"),
        opcode(Opcode.RETURN_OBJECT, location = MatchAfterWithin(5))
    )
).matchAllOrNull() ?: Fingerprint(
    returnType = "Ljava/lang/String;",
    parameters = listOf(),
    filters = listOf(
        string("key"),
        string("asig"),
        checkCast("Ljava/lang/String;"),
        methodCall("Landroid/net/Uri\$Builder;->appendQueryParameter(Ljava/lang/String;Ljava/lang/String;)Landroid/net/Uri\$Builder;"),
        methodCall("Landroid/net/Uri\$Builder;->build()Landroid/net/Uri;")
    )
).matchAll()

val innerTubeRequestBodyMethods = findMethodListDirect {
    requestUriMatches().flatMap { uri ->
        Fingerprint(
            definingClass = uri.method.declaredClass!!.descriptor,
            parameters = listOf("L"),
            returnType = "Lcom/google/protobuf/MessageLite;",
            filters = listOf(fieldAccess(opcode = Opcode.IPUT_OBJECT, definingClass = CLIENT_INFO_CLASS))
        ).matchAll().map { it.method }
    }.distinct()
}

context(dexkit: DexKitBridge)
private fun requestFields() = requestUriMatches().map { uri ->
    val instructions = uri.method.instructions
    val appendEndpoint = instructions.indexOfLast { it.methodRef?.name == "appendEncodedPath" }
    check(appendEndpoint >= 0)
    val endpointRegister = instructions[appendEndpoint].register(1)
    val endpointIndex = instructions.take(appendEndpoint).indexOfLast {
        it.opcode == Opcode.IGET_OBJECT.ordinal && it.registerOrNull(0) == endpointRegister
    }
    check(endpointIndex >= 0)
    val requestRegister = instructions[endpointIndex].register(1)
    val request = instructions.take(endpointIndex).last {
        it.opcode == Opcode.IGET_OBJECT.ordinal && it.registerOrNull(0) == requestRegister
    }.fieldRef!!
    request to instructions[endpointIndex].fieldRef!!
}

val innerTubeRequestFields = findFieldListDirect { requestFields().map { it.first }.distinct() }

val innerTubeEndpointFields = findFieldListDirect { requestFields().map { it.second }.distinct() }

val configInfoField = findFieldDirect {
    Fingerprint(
        definingClass = requestUriMatches().first().method.declaredClass!!.descriptor,
        parameters = listOf("L"),
        returnType = "Lcom/google/protobuf/MessageLite;",
        filters = listOf(fieldAccess(opcode = Opcode.IPUT_OBJECT, definingClass = CLIENT_INFO_CLASS))
    ).instructionMatches.first().instruction.fieldRef!!
}

context(dexkit: DexKitBridge)
private fun configInfoFields() = Fingerprint(
    definingClass = configInfoField(dexkit).typeSign,
    name = "<init>",
    parameters = listOf(),
    returnType = "V",
    filters = listOf(
        fieldAccess(opcode = Opcode.IPUT_OBJECT, definingClass = "this", type = "Ljava/lang/String;"),
        fieldAccess(opcode = Opcode.IPUT_OBJECT, definingClass = "this", type = "Ljava/lang/String;")
    )
).instructionMatches.map { it.instruction.fieldRef!! }

val coldConfigDataField = findFieldDirect { configInfoFields()[0] }

val coldHashDataField = findFieldDirect { configInfoFields()[1] }

val configInfoBuildMethod = findMethodDirect {
    val method = innerTubeRequestBodyMethods().first()
    val assignment = method.instructions.indexOfFirst {
        it.opcode == Opcode.IPUT_OBJECT.ordinal && it.fieldRef == configInfoField()
    }
    method.instructions.take(assignment).last { it.methodRef?.name == "build" }.methodRef!!
}

@SkipTest
internal object StreamingDataOuterClassFingerprint : Fingerprint(
    definingClass = $$"Lcom/google/protos/youtube/api/innertube/StreamingDataOuterClass$StreamingData;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf(),
    filters = listOf(
        methodCall(
            opcode = Opcode.INVOKE_INTERFACE,
            parameters = listOf(),
            returnType = "Z"
        ),
        opcode(Opcode.IF_NEZ),
        methodCall(
            opcode = Opcode.INVOKE_STATIC,
            name = "mutableCopy"
        )
    )
)

internal object RelatedItemSectionFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = "Z",
    parameters = listOf("L"),
    filters = listOf(
        opcode(Opcode.AND_INT_LIT8),
        fieldAccess(
            opcode = Opcode.IGET_OBJECT,
            type = "Ljava/lang/String;"
        ),
        string(
            string = "related-items",
            location = MatchAfterWithin(3)
        ),
    )
)

internal object WatchNextResponseModelClassResolverFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf(),
    filters = listOf(
        string("Request being made from non-critical thread"),
        methodCall(
            opcode = Opcode.INVOKE_INTERFACE,
            smali = "Lcom/google/common/util/concurrent/ListenableFuture;->get()Ljava/lang/Object;"
        ),
        opcode(
            opcode = Opcode.CHECK_CAST,
            location = MatchAfterWithin(3)
        )
    )
)

// Both generated streaming-data methods use the same protobuf list implementation.
context(_: DexKitBridge)
private fun protobufListMatch() = StreamingDataOuterClassFingerprint.matchAll().first()

@get:AllowAbstract
val protobufListIsModifiableMethod = findMethodDirect {
    protobufListMatch().instructionMatches.first().instruction.methodRef!!
}

val protobufListMutableCopyMethod = findMethodDirect {
    protobufListMatch().instructionMatches.last().instruction.methodRef!!
}

@AllowAbstract
internal object ProtobufListMakeImmutableFingerprint : Fingerprint(
    definingClass = { protobufListIsModifiableMethod().declaredClass!!.descriptor },
    returnType = "V",
    parameters = emptyList()
)

context(dexkit: DexKitBridge)
private fun watchNextRowsMatch() = WatchNextResponseParserFingerprint.instructionMatches[2]
    .instruction.fieldRef!!.declaredClass.descriptor.let { resultsType ->
        Fingerprint(
            definingClass = WatchNextResponseModelClassResolverFingerprint.instructionMatches.last().instruction.classRef!!.descriptor,
            accessFlags = listOf(AccessFlags.PRIVATE, AccessFlags.FINAL),
            returnType = "V",
            parameters = listOf(resultsType),
            filters = listOf(
                fieldAccess(opcode = Opcode.IGET_OBJECT, definingClass = resultsType,
                    type = protobufListIsModifiableMethod(dexkit).declaredClass!!.descriptor),
                methodCall(opcode = Opcode.INVOKE_INTERFACE, name = "iterator", location = MatchAfterImmediately()),
                fieldAccess(opcode = Opcode.IGET_OBJECT,
                    type = RelatedItemSectionFingerprint.instructionMatches[1].instruction.fieldRef!!.declaredClass.descriptor)
            )
        ).match()
    }

val watchNextRowsMethod = findMethodDirect { watchNextRowsMatch().method }
val watchNextSectionsField = findFieldDirect { watchNextRowsMatch().instructionMatches.first().instruction.fieldRef!! }

/**
 * Makes the layout of a Litho text. Matches the read of the most lines the text can have,
 * and the read of the text after it.
 */
internal object LithoTextLayoutMaxLinesFingerprint : Fingerprint(
    returnType = "Landroid/text/Layout;",
    parameters = listOf(),
    filters = listOf(
        fieldAccess(opcode = Opcode.IGET, type = "I"),
        fieldAccess(opcode = Opcode.IGET_OBJECT, type = "Ljava/lang/CharSequence;", location = MatchAfterWithin(3)),
        methodCall(definingClass = "Landroid/text/BoringLayout;", name = "isBoring", location = MatchAfterWithin(3)),
        methodCall(definingClass = $$"Landroid/text/StaticLayout$Builder;", name = "setMaxLines")
    )
)

/**
 * Makes the layout of a RenderNext text, 21.25+. The parameters include the text and the most lines it can have.
 * There are two of them, one for each type of the texts.
 */
private object RenderNextTextLayoutMaxLinesFingerprint : Fingerprint(
    returnType = "Landroid/text/Layout;",
    parameters = listOf(
        "Ljava/lang/CharSequence;",
        "Landroid/text/TextPaint;",
        "I", // Width.
        $$"Landroid/text/Layout$Alignment;",
        "Landroid/text/TextDirectionHeuristic;",
        "Z",
        "Z",
        $$"Landroid/text/TextUtils$TruncateAt;",
        "I", // Max lines.
        "Z",
        "L",
        "L",
        "Ljava/lang/Integer;"
    ),
    filters = listOf(
        methodCall(definingClass = $$"Landroid/text/StaticLayout$Builder;", name = "setMaxLines")
    )
)

/**
 * The number of lines that RenderNext keeps of a text laid out without a limit, 21.25+.
 * The parameters are the most lines the text can have, its height measure spec, and its layout.
 */
@RequireAppVersion(minVersion = "21.25.000")
internal object RenderNextTextLineCountFingerprint : Fingerprint(
    returnType = "I",
    parameters = listOf("I", "I", "Landroid/text/Layout;"),
    filters = listOf(
        methodCall(smali = "Landroid/text/Layout;->getLineForVertical(I)I"),
        methodCall(smali = "Ljava/lang/Math;->min(II)I")
    )
)

internal val lithoLayoutParams = findFieldDirect {
    val layout = LithoTextLayoutMaxLinesFingerprint.match()
    val type = layout.instructionMatches[0].instruction.fieldRef!!.declaredClass.descriptor
    layout.method.declaredClass!!.fields.single { it.typeSign == type }
}

internal val lithoLayoutText = findFieldDirect {
    LithoTextLayoutMaxLinesFingerprint.instructionMatches[1].instruction.fieldRef!!
}

@get:RequireAppVersion(minVersion = "21.25.000")
internal val renderNextTextLayouts = findMethodListDirect {
    RenderNextTextLayoutMaxLinesFingerprint.matchAll().map { it.method }
}
