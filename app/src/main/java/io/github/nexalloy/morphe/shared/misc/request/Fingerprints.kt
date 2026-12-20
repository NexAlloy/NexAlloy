/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/2688
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 */

package io.github.nexalloy.morphe.shared.misc.request

import io.github.nexalloy.AllowAbstract
import io.github.nexalloy.TargetApp
import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.Match
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.methodCall
import org.luckypray.dexkit.DexKitBridge
import org.luckypray.dexkit.result.InstructionData

@TargetApp("youtube")
internal object BuildRequestFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = "Lorg/chromium/net/UrlRequest", // UrlRequest; or UrlRequest$Builder;
    filters = listOf(
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            name = "newUrlRequestBuilder",
            parameters = listOf(
                "Ljava/lang/String;",
                "Lorg/chromium/net/UrlRequest\$Callback;",
                "Ljava/util/concurrent/Executor;"
            )
        ),
        // The body is a parameter, and is not changed before it is uploaded.
        methodCall(
            smali = "Lorg/chromium/net/UploadDataProviders;->create([B)Lorg/chromium/net/UploadDataProvider;",
            location = MatchAfterWithin(6)
        ),
        methodCall(
            opcode = Opcode.INVOKE_INTERFACE,
            smali = "Ljava/util/Map;->entrySet()Ljava/util/Set;",
            location = MatchAfterWithin(10)
        ),
        methodCall(opcode = Opcode.INVOKE_VIRTUAL, name = "ordinal"),
        methodCall(opcode = Opcode.INVOKE_VIRTUAL, name = "setPriority")
    )
)

// NexAlloy: read the URL at method entry through the getter feeding newUrlRequestBuilder.
private fun Match.requestUrlGetter(): InstructionData {
    val builder = instructionMatches.first().instruction
    return method.registerFlow.producerAt(builder, builder.register(1))!!
}

@get:TargetApp("youtube")
@get:AllowAbstract
val requestUrlMethod = findMethodDirect {
    BuildRequestFingerprint.match().requestUrlGetter().methodRef!!
}

@get:TargetApp("youtube")
internal val requestParameters: DexKitBridge.() -> List<Int> = {
    val match = BuildRequestFingerprint.match()
    val url = match.requestUrlGetter()
    val entrySet = match.instructionMatches[2].instruction
    val flow = match.method.registerFlow
    listOf(
        flow.parameterIndexAt(url, url.register(0))!!,
        flow.parameterIndexAt(entrySet, entrySet.register(0))!!,
    )
}
