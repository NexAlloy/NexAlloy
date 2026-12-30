/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.misc.customsharingdomain

import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findMethodListDirect
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.opcode
import io.github.nexalloy.morphe.parameters
import io.github.nexalloy.morphe.string
import org.luckypray.dexkit.result.MethodData

private const val STRING = "Ljava/lang/String;"
private const val INTENT = "Landroid/content/Intent;"
private const val STATUS_URL_PREFIX = "https://x.com/i/status/"

internal object AppendShareSource : Fingerprint(
    isStatic = true,
    parameters = listOf(STRING, "L"),
    returnType = STRING,
    filters = listOf(
        methodCall(name = "getCode", parameters = emptyList(), returnType = STRING),
        opcode(Opcode.MOVE_RESULT_OBJECT, MatchAfterImmediately()),
        string("s="),
        methodCall(opcode = Opcode.INVOKE_STATIC, returnType = STRING, location = MatchAfterImmediately()),
        opcode(Opcode.MOVE_RESULT_OBJECT, MatchAfterImmediately()),
        opcode(Opcode.RETURN_OBJECT, MatchAfterImmediately()),
    ),
)

internal object ShareSheetUrlConstructor : Fingerprint(
    definingClass = "Lcom/x/dms/components/sharesheet/",
    name = "<init>",
    returnType = "V",
    filters = listOf(
        string(STATUS_URL_PREFIX),
        fieldAccess(definingClass = "this", type = STRING, opcode = Opcode.IPUT_OBJECT),
    ),
)

internal val ShareSheetUrl = findFieldDirect {
    ShareSheetUrlConstructor.instructionMatches.last().instruction.fieldRef!!
}

private object PostNavigationUrl : Fingerprint(
    definingClass = "Lcom/x/navigation/",
    parameters = emptyList(),
    returnType = STRING,
    filters = listOf(
        string(STATUS_URL_PREFIX),
        methodCall(returnType = STRING),
        opcode(Opcode.MOVE_RESULT_OBJECT, MatchAfterImmediately()),
        opcode(Opcode.RETURN_OBJECT, MatchAfterImmediately()),
    ),
)

internal val PostNavigationUrls = findMethodListDirect {
    PostNavigationUrl.matchAll(2..2).map { it.method }
}

private object ShareImplIntentBuilder : Fingerprint(
    returnType = INTENT,
    filters = listOf(string(STATUS_URL_PREFIX)),
) {
    override fun matchesMethod(method: MethodData) = method.parameters.any { it.startsWith("L") }
}

internal object MovedShareIntentBuilder : Fingerprint(
    isStatic = true,
    parameters = listOf(STRING, STRING),
    returnType = INTENT,
    filters = listOf(
        string("android.intent.action.SEND"),
        methodCall(
            definingClass = INTENT, name = "<init>", parameters = listOf(STRING),
            location = MatchAfterImmediately(),
        ),
        string("android.intent.extra.TEXT"),
        methodCall(
            definingClass = INTENT, name = "putExtra", parameters = listOf(STRING, STRING),
            location = MatchAfterImmediately(),
        ),
    ),
)

// The helper can be shared with unrelated features. Only rewrite calls from X's share implementation.
private object ShareIntentCaller : Fingerprint(
    definingClass = { ShareImplIntentBuilder().declaredClass!!.descriptor },
    filters = listOf(methodCall(reference = { MovedShareIntentBuilder() })),
)

internal val ShareIntentBuilders = findMethodListDirect {
    ShareIntentCaller.matchAll().map { it.method }
}
