package io.github.nexalloy.morphe.youtube.layout.startpage

import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.anyInstruction
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.literal
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.opcode
import io.github.nexalloy.morphe.shared.misc.debugging.BootstrapStoreReadFingerprint
import io.github.nexalloy.morphe.string

internal object IntentActionFingerprint : Fingerprint(
    parameters = listOf("Landroid/content/Intent;"),
    filters = listOf(
        string("has_handled_intent")
    )
)

internal object BrowseIdFingerprint : Fingerprint(
    returnType = "L",

    //parameters() // 20.30 and earlier is no parameters = listOf(.  20.31+ parameter is L.),
    filters = listOf(
        string("FEwhat_to_watch"),
        methodCall(
            opcode = Opcode.INVOKE_STATIC,
            parameters = listOf("Ljava/lang/String;"),
            location = MatchAfterImmediately()
        ),
        // Sets the has bit of the browse id, which is 0x400 in 21.47+ and 0x200 before.
        opcode(Opcode.OR_INT_LIT16),
        opcode(Opcode.IPUT, location = MatchAfterImmediately()),
        fieldAccess(
            opcode = Opcode.IPUT_OBJECT,
            type = "Ljava/lang/String;",
            location = MatchAfterImmediately()
        )
    )
)

val browserIdProtoBuilder = findMethodDirect {
    BrowseIdFingerprint.instructionMatches[1].instruction.methodRef!!
}

/**
 * Prepares the request of the guide, the response with the buttons of the top bar and of the
 * navigation bar. The first instruction reads the flag of the startup milestone that the request
 * waits for. Older app versions have other numbers for the same flags.
 */
internal object GuideRequestFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf(),
    filters = listOf(
        anyInstruction(
            literal(1074004527L),
            literal(268698159L)
        ),
        // NexAlloy: resolve the accessor to override its result in this request only.
        methodCall(returnType = "I", parameters = listOf("I"), location = MatchAfterWithin(3)),
        anyInstruction(
            literal(1073880817L),
            literal(268574449L)
        )
    )
)

val guideMilestoneMethod = findMethodDirect {
    Fingerprint(
        definingClass = BootstrapStoreReadFingerprint().declaredClass!!.descriptor,
        name = GuideRequestFingerprint.instructionMatches[1].instruction.methodRef!!.name,
        returnType = "I",
        parameters = listOf("I")
    )()
}

/**
 * Gives an index to each button of the navigation bar when the buttons are loaded. The buttons
 * with the same index share their open pages, and Home always has index 0. 21.17+
 */
@RequireAppVersion(minVersion = "21.17.000")
internal object NavigationTabIndexesFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf("L"),
    filters = listOf(
        // NexAlloy: identify the two fields of a saved tab correlation as YouTube reads it.
        fieldAccess(opcode = Opcode.IGET_OBJECT, type = "Ljava/lang/String;"),
        methodCall(
            smali = "Ljava/util/List;->contains(Ljava/lang/Object;)Z",
            location = MatchAfterImmediately()
        ),
        fieldAccess(opcode = Opcode.IGET, type = "I", location = MatchAfterWithin(3)),
        methodCall(smali = "Ljava/util/Map;->put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"),
        opcode(Opcode.MOVE_RESULT_OBJECT, location = MatchAfterImmediately()),
        string(
            "Reused correlations had assigned Home to non-zero index: ",
            location = MatchAfterWithin(8)
        ),
        // The updated list is stored as List on older versions and Object on newer versions.
        fieldAccess(opcode = Opcode.IPUT_OBJECT, definingClass = "this"),
        opcode(Opcode.RETURN_VOID, location = MatchAfterImmediately())
    )
)

@get:RequireAppVersion(minVersion = "21.17.000")
internal val navigationTabBrowseId = findFieldDirect {
    NavigationTabIndexesFingerprint.instructionMatches[0].instruction.fieldRef!!
}

@get:RequireAppVersion(minVersion = "21.17.000")
internal val navigationTabIndex = findFieldDirect {
    NavigationTabIndexesFingerprint.instructionMatches[2].instruction.fieldRef!!
}

@get:RequireAppVersion(minVersion = "21.17.000")
internal val navigationTabCorrelations = findFieldDirect {
    NavigationTabIndexesFingerprint.instructionMatches[6].instruction.fieldRef!!
}
