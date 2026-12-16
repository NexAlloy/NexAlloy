/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/4477
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.shared.misc.glide

import io.github.nexalloy.AllowAbstract
import io.github.nexalloy.TargetApp
import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.string

/**
 * Glide RequestBuilder.into(Target, RequestListener, BaseRequestOptions, Executor).
 */
@TargetApp("youtube")
internal object GlideRequestBuilderIntoFingerprint : Fingerprint(
    returnType = "V",
    filters = listOf(
        string("You must call #load() before calling #into()")
    )
)

/**
 * Glide RequestBuilder.loadGeneric(Object), which all load(...) methods use to set the image model.
 */
@TargetApp("youtube")
internal object GlideRequestBuilderLoadGenericFingerprint : Fingerprint(
    classFingerprint = GlideRequestBuilderIntoFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "L",
    parameters = listOf("Ljava/lang/Object;"),
    filters = listOf(
        fieldAccess(
            opcode = Opcode.IPUT_OBJECT,
            definingClass = "this",
            type = "Ljava/lang/Object;"
        ),
        fieldAccess(
            opcode = Opcode.IPUT_BOOLEAN,
            definingClass = "this",
            location = MatchAfterWithin(3)
        )
    )
)

/**
 * Glide ViewTarget.getRequest(), which reads the request from a tag of the view the target loads into.
 */
@TargetApp("youtube")
internal object GlideViewTargetGetRequestFingerprint : Fingerprint(
    returnType = "L",
    parameters = listOf(),
    filters = listOf(
        fieldAccess(
            opcode = Opcode.IGET_OBJECT,
            definingClass = "this",
            type = "Landroid/view/View;"
        ),
        string("You must not call setTag() on a view Glide is targeting")
    )
)

/**
 * Glide RequestTracker.toString().
 */
@TargetApp("youtube")
internal object GlideRequestTrackerToStringFingerprint : Fingerprint(
    name = "toString",
    returnType = "Ljava/lang/String;",
    filters = listOf(
        string("{numRequests=")
    )
)

/**
 * Glide RequestTracker.clearAndRemove(Request), which removes the request and then calls Request.clear().
 */
@TargetApp("youtube")
internal object GlideRequestTrackerClearAndRemoveFingerprint : Fingerprint(
    classFingerprint = GlideRequestTrackerToStringFingerprint,
    returnType = "Z",
    parameters = listOf("L"),
    filters = listOf(
        methodCall(smali = "Ljava/util/Set;->remove(Ljava/lang/Object;)Z"),
        methodCall(smali = "Ljava/util/Set;->remove(Ljava/lang/Object;)Z"),
        methodCall(
            opcode = Opcode.INVOKE_INTERFACE,
            returnType = "V",
            parameters = listOf()
        )
    )
)

/**
 * Glide SingleRequest.begin(), which starts loading the image again if the request is not running or complete.
 */
@TargetApp("youtube")
internal object GlideSingleRequestBeginFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf(),
    filters = listOf(
        string("Cannot restart a running request")
    )
)

@get:TargetApp("youtube")
internal val glideImageModel = findFieldDirect {
    GlideRequestBuilderLoadGenericFingerprint.instructionMatches.first().instruction.fieldRef!!
}

@get:TargetApp("youtube")
internal val glideTargetView = findFieldDirect {
    GlideViewTargetGetRequestFingerprint.instructionMatches.first().instruction.fieldRef!!
}

@get:TargetApp("youtube")
@get:AllowAbstract
internal val glideClearRequest = findMethodDirect {
    val request = GlideViewTargetGetRequestFingerprint().returnType!!
    GlideRequestTrackerClearAndRemoveFingerprint.instructionMatches.last().instruction.methodRef!!.also {
        check(it.declaredClass!!.descriptor == request.descriptor)
    }
}

@get:TargetApp("youtube")
@get:AllowAbstract
internal val glideBeginRequest = findMethodDirect {
    val request = GlideViewTargetGetRequestFingerprint().returnType!!
    val begin = GlideSingleRequestBeginFingerprint()
    check(begin.declaredClass!!.interfaces.any { it.descriptor == request.descriptor })
    request.methods.single {
        it.name == begin.name && it.paramTypes.isEmpty() && it.returnType!!.descriptor == "V"
    }
}
