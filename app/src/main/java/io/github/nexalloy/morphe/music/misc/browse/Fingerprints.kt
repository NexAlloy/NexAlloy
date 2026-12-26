/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/7098
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.music.misc.browse

import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.literal
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.opcode
import io.github.nexalloy.morphe.shared.misc.proto.defaultInstance
import io.github.nexalloy.morphe.string
import org.luckypray.dexkit.result.ClassData

/**
 * Playlist search creates a browse request, sets its browse ID and empty tracking data, then sends it.
 */
internal object BrowseRequestCallsFingerprint : Fingerprint(
    filters = listOf(
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            parameters = emptyList(),
            returnType = "L"
        ),
        opcode(Opcode.MOVE_RESULT_OBJECT, location = MatchAfterImmediately()),
        string("FEplaylist_filter_search", location = MatchAfterImmediately()),
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            parameters = listOf("Ljava/lang/String;"),
            returnType = "V",
            location = MatchAfterImmediately()
        ),
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            parameters = emptyList(),
            returnType = "V",
            location = MatchAfterImmediately()
        ),
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            parameters = listOf("L", "Ljava/util/concurrent/Executor;"),
            returnType = "Lcom/google/common/util/concurrent/ListenableFuture;"
        )
    )
)

/**
 * Identifies the browse ID and continuation fields in the diagnostic string of the browse request.
 * The request is the one [BrowseRequestCallsFingerprint] creates.
 */
internal object BrowseRequestFieldsFingerprint : Fingerprint(
    definingClass = { BrowseRequestCallsFingerprint.instructionMatches.first().instruction.methodRef!!.returnType!!.descriptor },
    returnType = "Ljava/lang/String;",
    parameters = emptyList(),
    filters = listOf(
        string("browseId"),
        fieldAccess(
            opcode = Opcode.IGET_OBJECT,
            type = "Ljava/lang/String;",
            location = MatchAfterWithin(2)
        ),
        string("continuation"),
        fieldAccess(
            opcode = Opcode.IGET_OBJECT,
            type = "Ljava/lang/String;",
            location = MatchAfterWithin(2)
        )
    )
)

private const val SINGLE_COLUMN_BROWSE = 58_173_949L

/** Returns TabRenderer wrappers for phone page content, such as Library collections or playlist songs. */
internal object BrowseResponseTabsFingerprint : Fingerprint(
    accessFlags = listOf(
        AccessFlags.PUBLIC,
        AccessFlags.FINAL,
        AccessFlags.DECLARED_SYNCHRONIZED
    ),
    returnType = "L",
    parameters = emptyList(),
    filters = listOf(literal(SINGLE_COLUMN_BROWSE))
)

internal val createBrowseRequest = findMethodDirect {
    BrowseRequestCallsFingerprint.instructionMatches[0].instruction.methodRef!!
}

internal val setBrowseId = findMethodDirect {
    BrowseRequestCallsFingerprint.instructionMatches[3].instruction.methodRef!!
}

internal val initializeTracking = findMethodDirect {
    BrowseRequestCallsFingerprint.instructionMatches[4].instruction.methodRef!!
}

internal val sendBrowseRequest = findMethodDirect {
    BrowseRequestCallsFingerprint.instructionMatches[5].instruction.methodRef!!
}

internal val browseId = findFieldDirect {
    BrowseRequestFieldsFingerprint.instructionMatches[1].instruction.fieldRef!!
}

internal val continuation = findFieldDirect {
    BrowseRequestFieldsFingerprint.instructionMatches[3].instruction.fieldRef!!
}

internal val browseResponseMessage = findFieldDirect {
    fun isMessage(type: ClassData): Boolean = type.descriptor == "Lcom/google/protobuf/MessageLite;" ||
            type.interfaces.any(::isMessage) || type.superClass?.let(::isMessage) == true

    val tabs = BrowseResponseTabsFingerprint()
    tabs.instructions.mapNotNull { it.fieldRef }.distinctBy { it.descriptor }
        .single { it.declaredClass == tabs.declaredClass && isMessage(it.type) }
}

internal val browseResponseDefaultInstance = findFieldDirect {
    defaultInstance(browseResponseMessage().type)
}
