package io.github.nexalloy.morphe.youtube.layout.buttons.navigation

import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.SkipTest
import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.OpcodesFilter
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findClassDirect
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.findMethodListDirect
import io.github.nexalloy.morphe.literal
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.opcode
import io.github.nexalloy.morphe.opcodeEnum
import io.github.nexalloy.morphe.string
import io.github.nexalloy.morphe.youtube.layout.hide.shorts.ShortsPlayerViewCreatedFingerprint
import io.github.nexalloy.morphe.youtube.misc.navigation.NavigationEnumFingerprint
import io.github.nexalloy.morphe.youtube.misc.navigation.SearchFragmentOnCreateViewFingerprint
import io.github.nexalloy.morphe.youtube.misc.toolbar.ToolBarButtonFingerprint
import java.lang.reflect.Modifier

internal const val PIVOT_BAR_CLASS = "Lcom/google/android/libraries/youtube/rendering/ui/pivotbar/PivotBar;"

/**
 * Matches the static field of the icon enum value with the given name.
 */
internal open class IconEnumFingerprint(iconName: String) : Fingerprint(
    classFingerprint = NavigationEnumFingerprint,
    filters = listOf(
        string(iconName),
        opcode(Opcode.SPUT_OBJECT, location = MatchAfterWithin(5))
    )
)

internal object WatchLaterIconEnumFingerprint : IconEnumFingerprint("WATCH_LATER")

internal object DownloadsIconEnumFingerprint : IconEnumFingerprint("OFFLINE_DOWNLOAD")

internal object HistoryIconEnumFingerprint : IconEnumFingerprint("WATCH_HISTORY")

/**
 * Finds the navigation button to select for a page, from the descriptor of the page.
 * The 'You' button is used for the pages of the local downloads library.
 */
internal object PagePivotIdentifierFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Lj$/util/Optional;",
    parameters = listOf("L"),
    filters = listOf(
        // Navigation endpoint the page was opened with.
        methodCall(opcode = Opcode.INVOKE_VIRTUAL, parameters = listOf(), returnType = "L"),
        string("FElibrary")
    )
)

internal val pageNavigationEndpoint = findMethodDirect {
    PagePivotIdentifierFingerprint.instructionMatches.first().instruction.methodRef!!
}

internal val watchLaterIcon = findFieldDirect {
    WatchLaterIconEnumFingerprint.instructionMatches.last().instruction.fieldRef!!
}

internal val downloadsIcon = findFieldDirect {
    DownloadsIconEnumFingerprint.instructionMatches.last().instruction.fieldRef!!
}

internal val historyIcon = findFieldDirect {
    HistoryIconEnumFingerprint.instructionMatches.last().instruction.fieldRef!!
}

// NexAlloy reads the selected icon map from its lookup. Some APKs strip the
// yt_fill_bell_black_24 resource name used to locate the static initializer.
internal object SelectedNavigationIconFingerprint : Fingerprint(
    parameters = { listOf(NavigationEnumFingerprint().declaredClass!!.descriptor, "Z") },
    returnType = "I",
    filters = listOf(
        fieldAccess(opcode = Opcode.SGET_OBJECT, definingClass = "this", type = "Ljava/util/EnumMap;"),
        methodCall(
            smali = "Ljava/util/EnumMap;->containsKey(Ljava/lang/Object;)Z",
            location = MatchAfterImmediately()
        ),
        // 20.26 also checks a map of icon descriptors before the integer resource IDs.
        methodCall(smali = "Ljava/lang/Integer;->valueOf(I)Ljava/lang/Integer;", location = MatchAfterWithin(4)),
        methodCall(smali = "Ljava/lang/Number;->intValue()I", location = MatchAfterWithin(6))
    )
)

internal val selectedNavigationIcons = findFieldDirect {
    SelectedNavigationIconFingerprint.instructionMatches.first().instruction.fieldRef!!
}

internal object PivotBarStyleFingerprint : Fingerprint(
    definingClass = PIVOT_BAR_CLASS,
    returnType = "V",
    parameters = listOf("L"),
    filters = OpcodesFilter.opcodesToFilters(
        Opcode.INVOKE_STATIC,
        Opcode.MOVE_RESULT,
        Opcode.XOR_INT_2ADDR
    )
)

internal object PivotBarChangedFingerprint : Fingerprint(
    definingClass = PIVOT_BAR_CLASS,
    name = "onConfigurationChanged",
    returnType = "V",
    filters = OpcodesFilter.opcodesToFilters(
        Opcode.INVOKE_STATIC,
        Opcode.MOVE_RESULT
    )
)

internal val pivotBarChangedNarrowButtonMethod = findMethodDirect {
    PivotBarChangedFingerprint.instructionMatches.first().instruction.methodRef!!
}

internal val pivotBarStyleNarrowButtonMethod = findMethodDirect {
    PivotBarStyleFingerprint.instructionMatches.first().instruction.methodRef!!
}

/**
 * Sets the bottom padding of the navigation bar to the bottom window inset, the room for
 * the system navigation buttons when the bar is drawn behind them. The bar height also grows
 * by the same value, which is first stored in a field of the bar and then added to its height.
 */
@SkipTest
internal object NavigationBarBottomPaddingFingerprint : Fingerprint(
    filters = listOf(
        fieldAccess(
            opcode = Opcode.IPUT,
            definingClass = PIVOT_BAR_CLASS,
            type = "I"
        ),
        // Sets the bar height to its content height and the room in the field.
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            definingClass = PIVOT_BAR_CLASS,
            parameters = listOf(),
            returnType = "V",
            location = MatchAfterImmediately()
        ),
        methodCall(
            definingClass = PIVOT_BAR_CLASS,
            name = "setPadding",
            location = MatchAfterWithin(10)
        )
    )
)

internal val navigationBarBottomPaddingMethods = findMethodListDirect {
    NavigationBarBottomPaddingFingerprint.matchAll().map { it.method }
}

internal val navigationBarBottomPaddingField = findFieldDirect {
    NavigationBarBottomPaddingFingerprint.matchAll().map {
        it.instructionMatches.first().instruction.fieldRef!!
    }.distinctBy { it.descriptor }.single()
}

internal val navigationBarRelayoutMethods = findMethodListDirect {
    val paddingField = navigationBarBottomPaddingField()
    NavigationBarBottomPaddingFingerprint.matchAll().map { match ->
        // The stored padding is consumed by the immediately following height update.
        val instruction = match.instructionMatches[1].instruction
        check(instruction.opcode == Opcode.INVOKE_VIRTUAL.opCode ||
                instruction.opcode == Opcode.INVOKE_VIRTUAL_RANGE.opCode)
        val reference = instruction.methodRef!!
        check(reference.declaredClass!!.descriptor == paddingField.declaredClass.descriptor &&
                reference.returnType!!.descriptor == "V" && reference.paramTypes.isEmpty())
        // A cross-dex method reference may have no body; resolve its definition before checking it.
        Fingerprint(
            definingClass = reference.declaredClass!!.descriptor,
            name = reference.name,
            returnType = "V",
            parameters = emptyList()
        )().also { method ->
            check(method.instructions.any {
                it.opcode == Opcode.IGET.opCode &&
                        it.fieldRef?.descriptor == paddingField.descriptor
            })
        }
    }.distinctBy { it.descriptor }
}

internal object CreatePivotBarFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR),
    returnType = "V",
    parameters = listOf(
        "Lcom/google/android/libraries/youtube/rendering/ui/pivotbar/PivotBar;",
        "Landroid/widget/TextView;",
        "Ljava/lang/CharSequence;",
    ),
    filters = OpcodesFilter.opcodesToFilters(
        Opcode.INVOKE_VIRTUAL,
        Opcode.RETURN_VOID,
    ),
)

/**
 * The feed page sets with an enum of its response if the navigation bar hides while scrolling.
 * The last match is the result of the enum conversion, and the navigation bar hides only if it is 2.
 */
@RequireAppVersion(minVersion = "20.31.000")
internal object AutoHideNavigationBarOnFeedScrollingFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("Landroid/support/v7/widget/RecyclerView;", "I", "I"),
    filters = listOf(
        methodCall("Landroid/view/ViewConfiguration;->get(Landroid/content/Context;)Landroid/view/ViewConfiguration;"),
        methodCall(
            smali = "Landroid/view/ViewConfiguration;->getScaledTouchSlop()I",
            location = MatchAfterWithin(5)
        ),
        fieldAccess(opcode = Opcode.IGET, type = "I"),
        methodCall(
            opcode = Opcode.INVOKE_STATIC,
            parameters = listOf("I"),
            returnType = "I",
            location = MatchAfterImmediately()
        ),
        opcode(Opcode.MOVE_RESULT, location = MatchAfterImmediately())
    )
)

/**
 * Called by any list when it scrolls, before its scroll listeners are called.
 */
internal object ListScrolledFingerprint : Fingerprint(
    definingClass = "Landroid/support/v7/widget/RecyclerView;",
    returnType = "V",
    parameters = listOf("I", "I"),
    filters = listOf(
        methodCall(smali = "Landroid/support/v7/widget/RecyclerView;->onScrollChanged(IIII)V")
    )
)

/**
 * Scroll listener of the AI search results, which hides the navigation bar through the bottom bar controller,
 * and through the newer controller if the feature flag is on, whatever the page sets.
 */
@RequireAppVersion(minVersion = "21.42.000")
internal object SearchResultsAutoHideNavigationBarFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("Landroid/support/v7/widget/RecyclerView;", "I", "I"),
    filters = listOf(
        methodCall(smali = "Ljava/lang/Math;->abs(I)I"),
        // Bottom bar controller, which is not called if null.
        opcode(Opcode.CHECK_CAST),
        opcode(Opcode.IF_EQZ, location = MatchAfterImmediately()),
        methodCall(
            opcode = Opcode.INVOKE_INTERFACE,
            parameters = listOf("Z", "Z"),
            returnType = "V",
            location = MatchAfterImmediately()
        ),
        // Newer bottom bar controller.
        literal(45649805L),
        methodCall(returnType = "Z", location = MatchAfterImmediately()),
        opcode(Opcode.MOVE_RESULT, location = MatchAfterImmediately()),
        methodCall(opcode = Opcode.INVOKE_VIRTUAL, parameters = listOf("Z", "Z"), returnType = "V"),
        // Header that follows the scroll.
        fieldAccess(opcode = Opcode.SGET_OBJECT, type = "Landroid/util/Property;")
    )
)

/**
 * Enum of the views at the bottom of the screen, such as the navigation bar and the miniplayer.
 * The app keeps the height of each of them, and places the other views above these heights.
 */
internal object BottomUiEnumFingerprint : Fingerprint(
    name = "<clinit>",
    filters = listOf(
        string("PIVOT_BAR"),
        string("BOTTOM_UI"),
        string("MINI_PLAYER")
    )
)

/**
 * Sets the height of one of the views at the bottom of the screen.
 */
@RequireAppVersion(minVersion = "20.31.000")
internal object SetBottomUiHeightFingerprint : Fingerprint(
    returnType = "V",
    parameters = { listOf(BottomUiEnumFingerprint().declaredClass!!.descriptor, "I") },
    filters = listOf(
        methodCall(smali = "Ljava/util/EnumMap;->put(Ljava/lang/Enum;Ljava/lang/Object;)Ljava/lang/Object;")
    )
)

/**
 * Moves the navigation bar out of the screen while the miniplayer is dragged to be dismissed.
 * Other listeners of the same drag cancel autoplay, so only the navigation bar listener is hooked.
 * 21.51+ has two of these methods, and a feature flag decides which one moves the navigation bar.
 * Before 21.23 the method of the navigation bar for this drag is empty.
 */
@SkipTest
private object AutoHideNavigationBarOnDismissMiniplayerFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("F"),
    filters = listOf(
        opcode(Opcode.IGET),
        opcode(Opcode.IGET, location = MatchAfterImmediately()),
        opcode(Opcode.ADD_INT_2ADDR, location = MatchAfterImmediately()),
        opcode(Opcode.INT_TO_FLOAT, location = MatchAfterImmediately()),
        opcode(Opcode.MUL_FLOAT_2ADDR, location = MatchAfterImmediately()),
        opcode(Opcode.IPUT, location = MatchAfterImmediately()),
        opcode(Opcode.INVOKE_VIRTUAL, location = MatchAfterImmediately()),
        opcode(Opcode.RETURN_VOID, location = MatchAfterImmediately())
    )
)

internal object NavigationBarBlurDrawFingerprint : Fingerprint(
    classFingerprint = Fingerprint(
        filters = listOf(
            string("frostedGlassRenderNode")
        )
    ),
    name = "draw",
    returnType = "V",
    parameters = listOf("Landroid/graphics/Canvas;"),
    filters = listOf(
        methodCall(smali = "Landroid/graphics/Canvas;->isHardwareAccelerated()Z"),
        opcode(Opcode.MOVE_RESULT, location = MatchAfterImmediately()),
        methodCall(smali = "Landroid/view/View;->draw(Landroid/graphics/Canvas;)V")
    )
)

internal val shortsBottomRoomConstructor = findMethodDirect {
    ShortsPlayerViewCreatedFingerprint().instructions.first { instruction ->
        val target = instruction.methodRef
        instruction.opcode == Opcode.INVOKE_DIRECT_RANGE.opCode && target?.name == "<init>" &&
                target.paramTypes.zipWithNext().any { (view, height) ->
                    view.descriptor == "Landroid/view/View;" && height.descriptor == "I"
                }
    }.methodRef!!
}

internal object PivotBarRendererFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    parameters = listOf("L"),
    returnType = "Lj$/util/Optional;",
    filters = listOf(
        literal(117501096L),
        opcode(Opcode.IF_NE),
        opcode(Opcode.CHECK_CAST),
        methodCall(
            opcode = Opcode.INVOKE_DIRECT_RANGE,
            definingClass = "this",
            name = "<init>",
            returnType = "V"
        ),
        opcode(Opcode.RETURN_OBJECT)
    )
)

/**
 * Same method as [PivotBarRendererFingerprint].
 * Matches the renderer of the navigation buttons without labels.
 */
internal object PivotBarIconOnlyRendererFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    parameters = listOf("L"),
    returnType = "Lj$/util/Optional;",
    filters = listOf(
        literal(117501096L),
        literal(318370163L),
        opcode(Opcode.IF_NE, location = MatchAfterWithin(3)),
        opcode(Opcode.CHECK_CAST, location = MatchAfterWithin(6)),
        // The button without a label.
        methodCall(
            opcode = Opcode.INVOKE_DIRECT_RANGE,
            definingClass = "this",
            name = "<init>",
            returnType = "V"
        )
    )
)

internal val pivotBarIconOnlyItemRendererClass = findClassDirect {
    PivotBarIconOnlyRendererFingerprint.instructionMatches[3].instruction.classRef!!
}

internal val pivotBarItemRendererClass = findClassDirect {
    PivotBarRendererFingerprint.instructionMatches[2].instruction.classRef!!
}

internal val pivotBarItemDefaultInstance = findFieldDirect {
    val type = PivotBarRendererFingerprint().paramTypes.single()
    type.fields.single {
        Modifier.isStatic(it.modifiers) && Modifier.isFinal(it.modifiers) && it.type.descriptor == type.descriptor
    }
}

internal val pivotBarItemMessageField = findFieldDirect {
    PivotBarRendererFingerprint().declaredClass!!.fields.single {
        it.type.descriptor == "Lcom/google/protobuf/MessageLite;"
    }
}

internal object PivotBarRendererListFingerprint : Fingerprint(
    parameters = listOf("L"),
    returnType = "V",
    filters = listOf(
        fieldAccess(opcode = Opcode.IGET_OBJECT, definingClass = "this", type = "L"),
        methodCall(
            opcode = Opcode.INVOKE_STATIC,
            parameters = listOf("L"),
            returnType = "L",
            location = MatchAfterWithin(5)
        ),
        fieldAccess(
            opcode = Opcode.IPUT_OBJECT,
            definingClass = "this",
            type = "L",
            location = MatchAfterWithin(5)
        ),
        // The new list is compared to the previous list.
        methodCall(smali = "Ljava/lang/Class;->isInstance(Ljava/lang/Object;)Z")
    )
)

internal val pivotBarRendererListMethod = findMethodDirect {
    val matches = PivotBarRendererListFingerprint.instructionMatches
    matches[1].instruction.methodRef!!.also {
        check(it.returnType!!.descriptor == matches[2].instruction.fieldRef!!.type.descriptor)
    }
}

internal object PivotBarRendererListBuilderFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = { PivotBarRendererListFingerprint.instructionMatches[2].instruction.fieldRef!!.type.descriptor },
    parameters = listOf("Ljava/util/Collection;")
)

/**
 * Creates a navigation bar item proto with a browse endpoint.
 * Parameters: browse id, label, icon type, icon only.
 */
@RequireAppVersion(minVersion = "21.35.000")
internal object PivotBarItemProtoFactoryFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = "L",
    parameters = listOf("Ljava/lang/String;", "Ljava/lang/String;", "L", "Z"),
    filters = listOf(literal(117501096L))
)

@RequireAppVersion(minVersion = "21.35.000")
internal object PivotBarIconTypeLookupFingerprint : Fingerprint(
    definingClass = { PivotBarItemProtoFactoryFingerprint().paramTypes[2].descriptor },
    isStatic = true,
    returnType = { PivotBarItemProtoFactoryFingerprint().paramTypes[2].descriptor },
    parameters = { listOf("I") }
)

internal val toolbarButtonRendererField = findFieldDirect {
    val toolbar = ToolBarButtonFingerprint.match()
    val actionIndex = toolbar.instructionMatches[1].index
    toolbar.method.instructions.drop(actionIndex).first {
        it.opcodeEnum == Opcode.IGET_OBJECT
    }.fieldRef!!
}

internal val toolbarButtonConstructor = findMethodDirect {
    val rendererType = toolbarButtonRendererField().type
    ToolBarButtonFingerprint().declaredClass!!.methods.single { method ->
        method.name == "<init>" && method.paramTypes.withIndex().any { (index, type) ->
            type == rendererType && method.paramTypes.getOrNull(index + 1)?.descriptor == "Ljava/util/List;"
        }
    }
}

@get:RequireAppVersion(minVersion = "20.31.000")
internal val feedScrollBehaviorMethod = findMethodDirect {
    AutoHideNavigationBarOnFeedScrollingFingerprint.instructionMatches[3].instruction.methodRef!!
}
@get:RequireAppVersion(minVersion = "21.42.000")
internal val searchScrollHideControllerMethods = findMethodListDirect {
    val reference = SearchResultsAutoHideNavigationBarFingerprint.instructionMatches[3].instruction.methodRef!!
    Fingerprint(
        interfaces = listOf(reference.declaredClass!!.descriptor), name = reference.name,
        returnType = "V", parameters = listOf("Z", "Z")
    ).matchAll().map { it.method }.filterNot { Modifier.isAbstract(it.modifiers) }
        .also { check(it.isNotEmpty()) }
}
@get:RequireAppVersion(minVersion = "21.42.000")
internal val searchScrollNewControllerMethod = findMethodDirect {
    SearchResultsAutoHideNavigationBarFingerprint.instructionMatches[7].instruction.methodRef!!
}

@get:RequireAppVersion(minVersion = "21.23.000")
internal val autoHideNavigationBarOnDismissMiniplayerMethods = findMethodListDirect {
    AutoHideNavigationBarOnDismissMiniplayerFingerprint.matchAll().map { it.method }
}

/** The blur is marked recorded after the view is drawn into it. Verify the same flag guards the draw. */
@get:RequireAppVersion(minVersion = "21.45.000")
internal val navigationBarBlurRecordedField = findFieldDirect {
    val draw = NavigationBarBlurDrawFingerprint()
    val drawView = methodCall(smali = "Landroid/view/View;->draw(Landroid/graphics/Canvas;)V")
    val recorded = Fingerprint(
        filters = listOf(drawView, fieldAccess(opcode = Opcode.IPUT_BOOLEAN, definingClass = "this", type = "Z"))
    ).matchOrNull(draw)!!.instructionMatches.last().instruction.fieldRef!!
    Fingerprint(
        filters = listOf(fieldAccess(opcode = Opcode.IGET_BOOLEAN, reference = { recorded }), drawView)
    ).matchOrNull(draw)!!.instructionMatches.first().instruction.fieldRef!!
}

internal object TopBarRendererSecondaryFilterFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    filters = listOf(
        methodCall(
            opcode = Opcode.INVOKE_INTERFACE,
            smali = "Ljava/util/List;->iterator()Ljava/util/Iterator;"
        ),
        literal(120823052L),
    )
)

internal val toolbarButtonsField = findFieldDirect {
    val match = TopBarRendererSecondaryFilterFingerprint.match()
    val iterator = match.instructionMatches.first().instruction
    match.method.registerFlow.sourceAt(iterator, iterator.register(0))!!.fieldRef!!
}

/**
 * Reads the last query, which the search page shows in its text field, from the arguments of the page.
 */
internal object SearchFragmentOnCreateFingerprint : Fingerprint(
    classFingerprint = SearchFragmentOnCreateViewFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("Landroid/os/Bundle;"),
    filters = listOf(
        string("query"),
        methodCall(
            smali = "Landroid/os/Bundle;->getString(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;",
            location = MatchAfterWithin(3)
        ),
        opcode(Opcode.MOVE_RESULT_OBJECT, location = MatchAfterImmediately())
    )
)
