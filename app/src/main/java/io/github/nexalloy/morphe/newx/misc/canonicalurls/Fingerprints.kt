/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.misc.canonicalurls

import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.findMethodListDirect
import io.github.nexalloy.morphe.methodCall

private const val STRING = "Ljava/lang/String;"

private object UrlEntityModel : Fingerprint(
    definingClass = "Lcom/x/models/text/",
    name = "toString",
    strings = listOf("UrlEntity(displayUrl=", ", expandedUrl=", ", url="),
)

internal val UrlEntityConstructors = findMethodListDirect {
    UrlEntityModel().declaredClass!!.methods.filter { method ->
        method.name == "<init>" && method.paramTypes.count { it.descriptor == STRING } == 3
    }.also { check(it.size == 2) }
}

private object OpenPostCard : Fingerprint(
    definingClass = "Lcom/x/urt/items/post/",
    returnType = "V",
    filters = listOf(
        methodCall(
            definingClass = "Lcom/x/navigation/",
            parameters = listOf(STRING, "Lcom/x/models/", "Z"),
            returnType = STRING,
        ),
    ),
)

internal val PostCardUrlBuilder = findMethodListDirect {
    val match = OpenPostCard.match()
    listOf(match.method, match.instructionMatches.single().instruction.methodRef!!)
}
