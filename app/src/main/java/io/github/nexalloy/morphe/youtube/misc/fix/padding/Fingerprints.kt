package io.github.nexalloy.morphe.youtube.misc.fix.padding

import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.opcode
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
    match.method.instructions.drop(match.instructionMatches.last().index + 1).first {
        it.methodRef?.name == "<init>" &&
                it.methodRef?.paramTypes?.map { it.descriptor } == listOf("I", "I", "[B")
    }.methodRef!!
}

@get:RequireAppVersion(maxVersion = "21.46.000")
internal val pageKeyboardInsetsMethod = findMethodDirect {
    val match = PageBottomMarginLegacyFingerprint.match()
    val instructions = match.method.instructions
    // The keyboard branch reads the window insets (or the height directly in newer versions).
    // Exclude the boolean visibility check, also called before the branch in 20.26.
    instructions.subList(
        match.instructionMatches[1].index + 1,
        match.instructionMatches.last().index
    ).last {
        it.opcode in listOf(Opcode.INVOKE_STATIC.opCode, Opcode.INVOKE_STATIC_RANGE.opCode) &&
                it.methodRef?.paramTypes?.map { it.descriptor } == listOf("Landroid/view/View;") &&
                it.methodRef?.returnType?.descriptor != "Z"
    }.methodRef!!
}
