package io.github.nexalloy.morphe.youtube.misc.fix.padding

import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.anyInstruction
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.indexOfFirstInstructionReversedOrThrow
import io.github.nexalloy.morphe.literal
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.opcode
import io.github.nexalloy.morphe.opcodeEnum
import io.github.nexalloy.morphe.youtube.misc.navigation.SearchResultsFragmentOnCreateViewFingerprint

/**
 * Sets the bottom margin of the layout that holds the page and the navigation bar.
 * With the keyboard open and a text field focused, the margin is the keyboard height,
 * otherwise the bottom of the window insets.
 */
@RequireAppVersion(minVersion = "21.46.000")
internal object PageBottomMarginFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf("Landroid/graphics/Rect;", "Z"),
    filters = listOf(
        methodCall(smali = "Landroid/view/View;->findFocus()Landroid/view/View;"),
        methodCall(
            smali = "Landroid/view/View;->onCheckIsTextEditor()Z",
            location = MatchAfterWithin(5)
        ),
        fieldAccess(
            opcode = Opcode.IGET,
            definingClass = "Landroid/graphics/Rect;",
            name = "bottom"
        ),
        // Keyboard height.
        methodCall(
            opcode = Opcode.INVOKE_STATIC,
            parameters = listOf("Landroid/view/View;"),
            returnType = "I",
            location = MatchAfterWithin(10)
        ),
        opcode(Opcode.MOVE_RESULT, location = MatchAfterImmediately())
    )
)

@get:RequireAppVersion(minVersion = "21.46.000")
internal val pageKeyboardHeightMethod = findMethodDirect {
    PageBottomMarginFingerprint.instructionMatches[3].instruction.methodRef!!
}

/**
 * 21.45 and older.
 */
@RequireAppVersion(maxVersion = "21.46.000")
internal object PageBottomMarginLegacyFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf("Landroid/graphics/Rect;"),
    filters = listOf(
        methodCall(smali = "Landroid/view/View;->findFocus()Landroid/view/View;"),
        methodCall(
            smali = "Landroid/view/View;->onCheckIsTextEditor()Z",
            location = MatchAfterWithin(5)
        ),
        fieldAccess(
            opcode = Opcode.IGET,
            definingClass = "Landroid/graphics/Rect;",
            name = "bottom"
        )
    )
)

/**
 * Sets the padding of a feed list. When the feed is laid out behind the navigation bar,
 * the bottom padding holds the navigation bar height and the bottom window inset.
 */
internal object FeedListPaddingFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf(),
    filters = listOf(
        methodCall(
            definingClass = "Landroid/support/v7/widget/RecyclerView;",
            name = "setClipToPadding"
        ),
        methodCall(
            definingClass = "Landroid/support/v7/widget/RecyclerView;",
            name = "setPadding",
            location = MatchAfterImmediately()
        )
    )
)

/**
 * Sets the bottom padding of the list of the search results page, laid out behind the navigation bar,
 * to the navigation bar height plus the bottom window inset, once the window insets are known.
 */
@RequireAppVersion(minVersion = "21.51.000")
internal object SearchResultsListBottomPaddingFingerprint : Fingerprint(
    classFingerprint = SearchResultsFragmentOnCreateViewFingerprint,
    returnType = "V",
    parameters = listOf("Landroid/support/v7/widget/RecyclerView;", "I", "Z"),
    filters = listOf(
        methodCall(
            definingClass = "Landroid/support/v7/widget/RecyclerView;",
            name = "getPaddingRight"
        ),
        methodCall(
            definingClass = "Landroid/support/v7/widget/RecyclerView;",
            name = "setPadding",
            location = MatchAfterWithin(12)
        )
    )
)

/**
 * Sets the bottom padding of the list of the search results page, laid out behind the navigation bar,
 * to the navigation bar height plus the bottom window inset, once the window insets are known.
 * The list is the RecyclerView field of the search results fragment.
 * 21.49 and older set it in a lambda, 21.50 in a method of the fragment.
 */
@RequireAppVersion(maxVersion = "21.51.000")
internal object SearchResultsListBottomPaddingLegacyFingerprint : Fingerprint(
    returnType = "V",
    filters = listOf(
        fieldAccess(
            opcode = Opcode.IGET_OBJECT,
            definingClass = { SearchResultsFragmentOnCreateViewFingerprint().declaredClass!!.descriptor },
            type = { "Landroid/support/v7/widget/RecyclerView;" }
        ),
        methodCall(
            definingClass = "Landroid/support/v7/widget/RecyclerView;",
            name = "getPaddingRight",
            location = MatchAfterImmediately()
        ),
        methodCall(
            definingClass = "Landroid/support/v7/widget/RecyclerView;",
            name = "setPadding",
            location = MatchAfterWithin(12)
        )
    )
)

@get:RequireAppVersion(maxVersion = "21.51.000")
internal val searchResultsListSetPaddingLegacyMethod = findMethodDirect {
    SearchResultsListBottomPaddingLegacyFingerprint.instructionMatches.last().instruction.methodRef!!
}

@get:RequireAppVersion(minVersion = "21.51.000")
internal val searchResultsListSetPaddingMethod = findMethodDirect {
    SearchResultsListBottomPaddingFingerprint.instructionMatches.last().instruction.methodRef!!
}

@get:RequireAppVersion(maxVersion = "21.46.000")
internal val pageBottomMarginConstructor = findMethodDirect {
    val match = PageBottomMarginLegacyFingerprint.match()
    val inset = match.instructionMatches.last()
    val constructor = methodCall(
        opcodes = listOf(Opcode.INVOKE_DIRECT, Opcode.INVOKE_DIRECT_RANGE),
        name = "<init>",
        parameters = listOf("I", "I", "[B")
    )
    match.method.instructions.single {
        constructor.matches(match.method, it) &&
            inset.instruction in match.method.registerFlow.sourcesAt(it, it.register(1))
    }.methodRef!!
}

@get:RequireAppVersion(maxVersion = "21.46.000")
internal val pageKeyboardInsetsMethod = findMethodDirect {
    val match = PageBottomMarginLegacyFingerprint.match()
    val insetIndex = match.instructionMatches.last().index
    val keyboardBranchIndex = match.method.indexOfFirstInstructionReversedOrThrow(insetIndex) {
        opcodeEnum == Opcode.IF_EQZ && branchTargets.single() == insetIndex
    }

    // NexAlloy: only the fall-through branch reads the window insets or the keyboard height.
    val staticCalls = listOf(Opcode.INVOKE_STATIC, Opcode.INVOKE_STATIC_RANGE)
    val keyboardInsets = anyInstruction(
        methodCall(opcodes = staticCalls, parameters = listOf("Landroid/view/View;"), returnType = "L"),
        methodCall(opcodes = staticCalls, parameters = listOf("Landroid/view/View;"), returnType = "I")
    )
    match.method.instructions.subList(keyboardBranchIndex + 1, insetIndex).single {
        keyboardInsets.matches(match.method, it)
    }.methodRef!!
}

/**
 * 21.30+ Creates the list of a page. The feature flag gives the list one padding for the navigation bar
 * and the filter bar together.
 */
@RequireAppVersion(minVersion = "21.30.000")
internal object PageListCreationFingerprint : Fingerprint(
    filters = listOf(
        literal(45708229L),
        // If the page has no room for the navigation bar.
        opcode(Opcode.IF_NEZ, location = MatchAfterWithin(30)),
        methodCall(
            definingClass = "Landroid/support/v7/widget/RecyclerView;",
            name = "addOnAttachStateChangeListener",
            location = MatchAfterWithin(40)
        )
    )
)

@get:RequireAppVersion(minVersion = "21.30.000")
internal val pageListWithoutRoomField = findFieldDirect {
    val match = PageListCreationFingerprint.match()
    val branch = match.instructionMatches[1].instruction
    match.method.registerFlow.sourceAt(branch, branch.register(0))!!.fieldRef!!
}
