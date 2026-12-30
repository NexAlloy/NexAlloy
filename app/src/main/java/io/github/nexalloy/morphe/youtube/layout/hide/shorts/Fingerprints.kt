package io.github.nexalloy.morphe.youtube.layout.hide.shorts

import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.SkipTest
import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.ResourceType
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.findMethodListDirect
import io.github.nexalloy.morphe.literal
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.opcode
import io.github.nexalloy.morphe.resourceLiteral
import io.github.nexalloy.morphe.string

/**
 * The Shorts watch fragment. 21.47+ no longer uses the layout reel_watch_fragment.
 */
// NexAlloy: two initializers contain this key. The lifecycle methods narrow the class.
@SkipTest
internal object ReelWatchFragmentClassFingerprint : Fingerprint(
    name = "<clinit>",
    filters = listOf(
        string("\$ReelSequenceControllerStateKey")
    )
)

/**
 * Sets up the Shorts player when its layout is created. The first parameter is the layout.
 */
internal object ShortsPlayerViewCreatedFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("Landroid/view/View;", "Landroid/os/Bundle;"),
    strings = listOf("r_pfvc")
)

/** Keeps the first tap in one of two fields, depending on whether the taps are traced. */
@RequireAppVersion(minVersion = "21.51.000")
internal object DoubleTapToLikeLogicFingerprint : Fingerprint(
    returnType = "Z",
    parameters = listOf("Landroid/view/MotionEvent;"),
    filters = listOf(
        literal(255),
        methodCall("Landroid/view/MotionEvent;->getEventTime()J"),
        methodCall("Ljava/lang/Math;->hypot(DD)D"),
        // If the taps are traced.
        methodCall(
            opcode = Opcode.INVOKE_STATIC,
            parameters = listOf(),
            returnType = "Z",
            location = MatchAfterWithin(15)
        ),
        // Traced first tap.
        fieldAccess(
            opcode = Opcode.IGET_OBJECT,
            definingClass = "this",
            location = MatchAfterWithin(15)
        ),
        opcode(Opcode.IF_NEZ, location = MatchAfterImmediately()),
        // If there is a first tap that is not traced.
        fieldAccess(
            opcode = Opcode.IGET_BOOLEAN,
            definingClass = "this",
            location = MatchAfterWithin(5)
        ),
        opcode(Opcode.IF_NEZ, location = MatchAfterWithin(5))
    )
)

@get:RequireAppVersion(minVersion = "21.51.000")
internal val tracedFirstTapField = findFieldDirect {
    DoubleTapToLikeLogicFingerprint.instructionMatches[4].instruction.fieldRef!!
}

@get:RequireAppVersion(minVersion = "21.51.000")
internal val untracedFirstTapField = findFieldDirect {
    DoubleTapToLikeLogicFingerprint.instructionMatches[6].instruction.fieldRef!!
}

/** 21.50 and older. */
@RequireAppVersion(maxVersion = "21.51.000")
internal object DoubleTapToLikeLogicLegacyFingerprint : Fingerprint(
    returnType = "Z",
    parameters = listOf("Landroid/view/MotionEvent;"),
    filters = listOf(
        literal(255),
        methodCall("Landroid/view/MotionEvent;->getEventTime()J"),
        methodCall("Ljava/lang/Math;->hypot(DD)D"),
        fieldAccess(
            opcode = Opcode.IGET_BOOLEAN,
            definingClass = "this",
            location = MatchAfterWithin(25)
        ),
        opcode(Opcode.IF_EQZ, location = MatchAfterWithin(5))
    )
)

@get:RequireAppVersion(maxVersion = "21.51.000")
val isDoubleTapField = findFieldDirect {
    DoubleTapToLikeLogicLegacyFingerprint.instructionMatches[3].instruction.fieldRef!!
}

/**
 * The views of the Shorts player that give the touches no view over the video handles to the double tap logic.
 */
private fun shortsPlayerTouchEvents(logic: Fingerprint) = findMethodListDirect {
    Fingerprint(
        name = "onTouchEvent",
        returnType = "Z",
        parameters = listOf("Landroid/view/MotionEvent;"),
        filters = listOf(methodCall(reference = { logic() }))
    ).matchAll().map { it.method }
}

@get:RequireAppVersion(minVersion = "21.51.000")
internal val shortsPlayerTouchEvents = shortsPlayerTouchEvents(DoubleTapToLikeLogicFingerprint)

@get:RequireAppVersion(maxVersion = "21.51.000")
internal val shortsPlayerTouchEventsLegacy = shortsPlayerTouchEvents(DoubleTapToLikeLogicLegacyFingerprint)

/**
 * 21.23+
 */
@RequireAppVersion(minVersion = "21.23.000")
internal object ReelSequenceControllerClassFingerprint : Fingerprint(
    filters = listOf(
        string("Request is already in flight")
    )
)

/**
 * 21.23+
 *
 * Handles a ReelWatchSequenceResponse, the first parameter, before the Shorts are added.
 * Runs the commands of the response, then adds the Shorts on the executor.
 * 21.42+ has an additional boolean parameter.
 */
@RequireAppVersion(minVersion = "21.23.000")
internal object ReelSequenceResponseFingerprint : Fingerprint(
    classFingerprint = ReelSequenceControllerClassFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    filters = listOf(
        methodCall(
            definingClass = "Ljava/util/Iterator;",
            name = "hasNext"
        ),
        methodCall(
            definingClass = "Ljava/util/concurrent/Executor;",
            name = "execute"
        )
    )
)

/**
 * 20.26 - 21.22
 */
@RequireAppVersion(maxVersion = "21.23.000")
internal object ReelSequenceResponseLegacyFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf(
        "L",
        "J",
        $$"Lcom/google/android/libraries/youtube/reel/internal/pager/ReelSequenceController$PendingContinuation;"
    ),
    filters = listOf(
        methodCall(
            definingClass = "Ljava/util/Iterator;",
            name = "hasNext"
        ),
        methodCall(
            definingClass = "Ljava/util/concurrent/Executor;",
            name = "execute"
        )
    )
)

internal const val REEL_RECYCLER_VIEW_CLASS =
    "com.google.android.libraries.youtube.reel.internal.pager.ReelRecyclerView"

private const val RECYCLER_VIEW_CLASS = "Landroid/support/v7/widget/RecyclerView;"

/**
 * Reads canScrollHorizontally() and canScrollVertically() of the layout manager before handling a touch.
 */
private fun layoutManagerCanScrollFilters() = listOf(
    // canScrollHorizontally()
    methodCall(opcode = Opcode.INVOKE_VIRTUAL, returnType = "Z", parameters = listOf()),
    opcode(Opcode.MOVE_RESULT, location = MatchAfterImmediately()),
    // The layout manager field, read from this RecyclerView.
    fieldAccess(opcode = Opcode.IGET_OBJECT, definingClass = "this", location = MatchAfterWithin(5)),
    // canScrollVertically()
    methodCall(opcode = Opcode.INVOKE_VIRTUAL, returnType = "Z", parameters = listOf(), location = MatchAfterImmediately()),
    opcode(Opcode.MOVE_RESULT, location = MatchAfterImmediately()),
    fieldAccess(
        opcode = Opcode.IGET_OBJECT,
        definingClass = "this",
        type = "Landroid/view/VelocityTracker;",
        location = MatchAfterWithin(5)
    )
)

internal object RecyclerViewOnInterceptTouchEventFingerprint : Fingerprint(
    definingClass = RECYCLER_VIEW_CLASS,
    name = "onInterceptTouchEvent",
    returnType = "Z",
    parameters = listOf("Landroid/view/MotionEvent;"),
    filters = layoutManagerCanScrollFilters()
)

internal object RecyclerViewOnTouchEventFingerprint : Fingerprint(
    definingClass = RECYCLER_VIEW_CLASS,
    name = "onTouchEvent",
    returnType = "Z",
    parameters = listOf("Landroid/view/MotionEvent;"),
    filters = layoutManagerCanScrollFilters()
)

/**
 * Reads canScrollVertically() of the layout manager before handling a mouse wheel scroll.
 */
internal object RecyclerViewOnGenericMotionEventFingerprint : Fingerprint(
    definingClass = RECYCLER_VIEW_CLASS,
    name = "onGenericMotionEvent",
    returnType = "Z",
    parameters = listOf("Landroid/view/MotionEvent;"),
    filters = listOf(
        // Mouse wheel and other pointer scrolls.
        methodCall(smali = "Landroid/view/MotionEvent;->getSource()I"),
        opcode(Opcode.MOVE_RESULT, location = MatchAfterImmediately()),
        // The layout manager field, read from this RecyclerView.
        fieldAccess(opcode = Opcode.IGET_OBJECT, definingClass = "this", location = MatchAfterWithin(5)),
        // canScrollVertically()
        methodCall(opcode = Opcode.INVOKE_VIRTUAL, returnType = "Z", parameters = listOf(), location = MatchAfterImmediately()),
        opcode(Opcode.MOVE_RESULT, location = MatchAfterImmediately()),
        // MotionEvent.AXIS_VSCROLL
        literal(9L, location = MatchAfterWithin(2))
    )
)

internal object SwipeRefreshLayoutCanChildScrollUpFingerprint : Fingerprint(
    definingClass = "Landroidx/swiperefreshlayout/widget/SwipeRefreshLayout;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Z",
    parameters = listOf(),
    filters = listOf(
        fieldAccess(
            opcode = Opcode.IGET_OBJECT,
            definingClass = "this",
            type = "Landroid/view/View;"
        ),
        methodCall(smali = "Landroid/widget/ListView;->canScrollList(I)Z"),
        methodCall(smali = "Landroid/view/View;->canScrollVertically(I)Z")
    )
)

internal val shortsCanScrollVerticallyMethod = findMethodDirect {
    val interceptCall = RecyclerViewOnInterceptTouchEventFingerprint.instructionMatches[3].instruction.methodRef!!
    val touchCall = RecyclerViewOnTouchEventFingerprint.instructionMatches[3].instruction.methodRef!!
    val wheelCall = RecyclerViewOnGenericMotionEventFingerprint.instructionMatches[3].instruction.methodRef!!
    check(interceptCall.descriptor == touchCall.descriptor && wheelCall.descriptor == touchCall.descriptor)

    // All three event handlers call the base LayoutManager method virtually.
    // The Shorts pager dispatches the call to its concrete override.
    Fingerprint(
        definingClass = "Lcom/google/android/libraries/youtube/reel/internal/pager/ReelLinearLayoutManager;",
        name = touchCall.name,
        returnType = "Z",
        parameters = listOf()
    )()
}

internal val shortsTouchLayoutManagerField = findFieldDirect {
    val interceptField = RecyclerViewOnInterceptTouchEventFingerprint.instructionMatches[2].instruction.fieldRef!!
    val touchField = RecyclerViewOnTouchEventFingerprint.instructionMatches[2].instruction.fieldRef!!
    val wheelField = RecyclerViewOnGenericMotionEventFingerprint.instructionMatches[2].instruction.fieldRef!!
    check(interceptField.descriptor == touchField.descriptor && wheelField.descriptor == touchField.descriptor)
    interceptField
}

internal val swipeRefreshLayoutChildField = findFieldDirect {
    SwipeRefreshLayoutCanChildScrollUpFingerprint.instructionMatches.first().instruction.fieldRef!!
}

/**
 * Looks up the Shorts header with the back button, title, search and menu buttons,
 * which the app then sets up and shows.
 */
internal object ShortsStaticHeaderFingerprint : Fingerprint(
    filters = listOf(
        resourceLiteral(ResourceType.ID, "reel_static_header_group"),
        methodCall(
            smali = "Landroid/view/View;->findViewById(I)Landroid/view/View;",
            location = MatchAfterWithin(5)
        ),
        opcode(Opcode.MOVE_RESULT_OBJECT, location = MatchAfterImmediately()),
        fieldAccess(
            opcode = Opcode.IPUT_OBJECT,
            type = "Landroid/view/View;",
            location = MatchAfterWithin(5)
        )
    )
)

/**
 * Looks up the container of the Shorts header element, which is used instead of [ShortsStaticHeaderFingerprint]
 * if the server sends the header as an element.
 */
internal object ShortsHeaderElementContainerFingerprint : Fingerprint(
    returnType = "Landroid/view/View;",
    parameters = listOf("Landroid/view/LayoutInflater;", "Landroid/view/ViewGroup;", "Landroid/os/Bundle;"),
    filters = listOf(
        resourceLiteral(ResourceType.ID, "elements_top_bar_container"),
        methodCall(
            smali = "Landroid/view/View;->findViewById(I)Landroid/view/View;",
            location = MatchAfterWithin(5)
        ),
        opcode(Opcode.MOVE_RESULT_OBJECT, location = MatchAfterImmediately())
    )
)
