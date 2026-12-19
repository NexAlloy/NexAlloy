package io.github.nexalloy.morphe.youtube.misc.navigation

import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.InstructionLocation.MatchBeforeAnywhere
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.ResourceType
import io.github.nexalloy.morphe.accessFlags
import io.github.nexalloy.morphe.anyInstruction
import io.github.nexalloy.morphe.checkCast
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findClassDirect
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.findMethodListDirect
import io.github.nexalloy.morphe.indexOfFirstInstructionOrThrow
import io.github.nexalloy.morphe.literal
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.opcode
import io.github.nexalloy.morphe.resourceLiteral
import io.github.nexalloy.morphe.resourceMappings
import io.github.nexalloy.morphe.string
import org.luckypray.dexkit.result.MethodData

val toolbarContainerId get() = resourceMappings["id", "toolbar_container"]

object ToolbarLayoutFingerprint : Fingerprint(
    name = "<init>",
    filters = listOf(
        resourceLiteral(ResourceType.ID, "toolbar_container"),
        checkCast("Lcom/google/android/apps/youtube/app/ui/actionbar/MainCollapsingToolbarLayout;")
    )
)

/**
 * Matches to https://android.googlesource.com/platform/frameworks/support/+/9eee6ba/v7/appcompat/src/android/support/v7/widget/Toolbar.java#963
 */
object AppCompatToolbarBackButtonFingerprint : Fingerprint(
    definingClass = "Landroid/support/v7/widget/Toolbar;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Landroid/graphics/drawable/Drawable;",
    parameters = listOf()
)

/**
 * Matches to the class found in [PivotBarConstructorFingerprint].
 */
internal object InitializeButtonsFingerprint : Fingerprint(
    classFingerprint = PivotBarConstructorFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    filters = listOf(
        string("FEvideo_picker")
    )
)

val getNavigationEnumMethod = findMethodDirect {
    InitializeButtonsFingerprint().invokes.findMethod {
        matcher {
            declaredClass(navigationEnumClass(this@findMethodDirect).name)
            accessFlags(AccessFlags.STATIC)
        }
    }.single()
}

/**
 * Matches to the Enum class that looks up ordinal -> instance.
 */
internal object NavigationEnumFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.STATIC, AccessFlags.CONSTRUCTOR),
    strings = listOf(
        "PIVOT_HOME",
        "TAB_SHORTS",
        "CREATION_TAB_LARGE",
        "PIVOT_SUBSCRIPTIONS",
        "TAB_ACTIVITY",
        "VIDEO_LIBRARY_WHITE",
        "INCOGNITO_CIRCLE",
    )
)

val navigationEnumClass = findClassDirect { NavigationEnumFingerprint().declaredClass!! }

/**
 * 21.42 and earlier.
 */
@RequireAppVersion(maxVersion = "21.43.000")
internal object PivotBarButtonsCreateDrawableViewFingerprint : Fingerprint(
    definingClass = "Lcom/google/android/libraries/youtube/rendering/ui/pivotbar/PivotBar;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Landroid/view/View;"
) {
    // Only one view creation method has a Drawable parameter.
    override fun matchesMethod(method: MethodData) =
        method.paramTypes.firstOrNull()?.descriptor == "Landroid/graphics/drawable/Drawable;"
}

object PivotBarButtonsCreateResourceStyledViewFingerprint : Fingerprint(
    definingClass = "Lcom/google/android/libraries/youtube/rendering/ui/pivotbar/PivotBar;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Landroid/view/View;",
    parameters = listOf("L", "Z", "I", "L")
)

/**
 * 20.21+
 */
@RequireAppVersion(minVersion = "20.21.000", maxVersion = "20.28.000")
internal object PivotBarButtonsCreateResourceIntViewFingerprint : Fingerprint(
    definingClass = "Lcom/google/android/libraries/youtube/rendering/ui/pivotbar/PivotBar;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Landroid/view/View;"
) {
    // Only one view creation method has an int first parameter.
    override fun matchesMethod(method: MethodData) = method.paramTypes.firstOrNull()?.descriptor == "I"
}

internal object PivotBarButtonsViewSetSelectedFingerprint : Fingerprint(
    definingClass = "Lcom/google/android/libraries/youtube/rendering/ui/pivotbar/PivotBar;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("I", "Z"),
    filters = listOf(
        methodCall(name = "setSelected")
    )
)

val pivotBarButtonsViewSetSelectedSubFingerprint = findMethodDirect {
    PivotBarButtonsViewSetSelectedFingerprint.instructionMatches.single().instruction.methodRef!!
}

internal object PivotBarDispatchTouchEventFingerprint : Fingerprint(
    definingClass = "Lcom/google/android/libraries/youtube/rendering/ui/pivotbar/PivotBar;",
    name = "dispatchTouchEvent",
    returnType = "Z",
    parameters = listOf("Landroid/view/MotionEvent;")
)

internal object PivotBarConstructorFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR),
    filters = listOf(
        string("com.google.android.apps.youtube.app.endpoint.flags"),
    )
)

internal object InitializeBottomBarContainerFingerprint : Fingerprint(
    name = "run",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    filters = listOf(
        resourceLiteral(ResourceType.ID, "bottom_bar_container"),
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            smali = $$"Landroid/view/View;->addOnLayoutChangeListener(Landroid/view/View$OnLayoutChangeListener;)V"
        )
    )
)

internal val bottomBarContainerListenerMethod = findMethodDirect {
    InitializeBottomBarContainerFingerprint.instructionMatches.last().instruction.methodRef!!
}

val getNavIconResIdFingerprint = findMethodListDirect {
    // two matches in versions 20.24.xx-20.26.xx,
    // one match in versions <=v20.20.xx and >=v20.28.xx
    val navigationEnumClass = navigationEnumClass()
    findMethod {
        matcher {
            paramTypes(navigationEnumClass.name, "boolean")
            returnType = "int"
            // NexAlloy: newer versions also declare this signature on an abstract provider.
            not { accessFlags(AccessFlags.ABSTRACT.modifier) }
        }
    }
}

val endpointField = findFieldDirect {
    BrowseFragmentOnCreateViewFingerprint.instructionMatches[1].instruction.fieldRef!!
}

val browserIdMethod = findMethodDirect {
    BrowseFragmentOnCreateViewFingerprint().let {
        val endpointIndex = BrowseFragmentOnCreateViewFingerprint.instructionMatches[1].index

        // Browse data is an extension of the endpoint, and reading it starts with that field.
        val browseDataExtensionIndex = it.indexOfFirstInstructionOrThrow(
            endpointIndex, Opcode.SGET_OBJECT
        )
        val browseDataExtensionField = it.instructions[browseDataExtensionIndex].fieldRef!!

        // Matches two 100% identical methods, either method works here.
        // 21.44+ has a third method that reads a different string of the browse data
        // and checks it is not empty, instead of returning it directly.
        Fingerprint(
            accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
            returnType = "Ljava/lang/String;",
            parameters = listOf(endpointField().type.descriptor),
            filters = listOf(
                fieldAccess(opcode = Opcode.SGET_OBJECT, reference = browseDataExtensionField),
                fieldAccess(opcode = Opcode.IGET_OBJECT, type = "Ljava/lang/String;"),
                anyInstruction(
                    opcode(Opcode.RETURN_OBJECT),
                    // 21.44+ jumps to the return.
                    opcode(Opcode.GOTO),
                    location = MatchAfterImmediately()
                )
            )
        ).matchAll(1..2).first().method
    }
}

internal object BrowseFragmentTargetFingerprint : Fingerprint(
    definingClass = { BrowseFragmentOnCreateViewFingerprint().declaredClass!!.descriptor },
    returnType = { "V" },
    parameters = { listOf(endpointField().type.descriptor) },
    filters = listOf(
        fieldAccess(opcode = Opcode.IPUT_OBJECT, reference = { endpointField() })
    )
)

/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/2964
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

/**
 * Every browse page is shown by this one fragment, and the endpoint it is handed names the page.
 * The browse request cannot be used instead, because a page served from cache makes no request.
 */
internal object BrowseFragmentOnCreateViewFingerprint : Fingerprint(
    returnType = "Landroid/view/View;",
    parameters = listOf(
        "Landroid/view/LayoutInflater;",
        "Landroid/view/ViewGroup;",
        "Landroid/os/Bundle;"
    ),
    filters = listOf(
        string("Browse Fragment was given a navigation endpoint without browse data."),
        // The endpoint of the page is read before it is checked for browse data.
        fieldAccess(
            opcode = Opcode.IGET_OBJECT,
            definingClass = "this",
            location = MatchBeforeAnywhere()
        )
    )
)

/**
 * The search feed is its own fragment, so it does not go through the browse fragment when
 * the user returns to it from a channel.
 */
internal object SearchResultsFragmentOnCreateViewFingerprint : Fingerprint(
    returnType = "Landroid/view/View;",
    parameters = listOf(
        "Landroid/view/LayoutInflater;",
        "Landroid/view/ViewGroup;",
        "Landroid/os/Bundle;"
    ),
    filters = listOf(
        string("search_cache_key")
    )
)

/**
 * Controller of the tabs of a page with tabs, such as the tabs at the top of Home or the tabs of a channel.
 */
@RequireAppVersion(minVersion = "21.35.000")
internal object TabListControllerFingerprint : Fingerprint(
    filters = listOf(
        string("Tab's description cannot be generated due to a formatting error.")
    )
)

/**
 * A tab is selected. Parameters: index of the tab, and two flags of the selection.
 */
@RequireAppVersion(minVersion = "21.35.000")
internal object TabListControllerTabSelectedFingerprint : Fingerprint(
    classFingerprint = TabListControllerFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("I", "Z", "Z"),
    filters = listOf(
        // Tab identifier of the TabRenderer of the selected tab.
        // Some versions read the TabRenderer from a typed field, and others cast it first.
        fieldAccess(
            opcode = Opcode.IGET_OBJECT,
            type = "Ljava/lang/String;"
        ),
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            returnType = "V",
            parameters = listOf("Ljava/lang/String;"),
            location = MatchAfterImmediately()
        )
    )
)

@get:RequireAppVersion(minVersion = "21.35.000")
internal val selectedBrowseTabIdentifierMethod = findMethodDirect {
    TabListControllerTabSelectedFingerprint.instructionMatches[1].instruction.methodRef!!
}

/**
 * Tabs of the browse response (singleColumnBrowseResultsRenderer).
 * The tab protos are converted to tab items, that are cached in a field of the class.
 */
@RequireAppVersion(minVersion = "21.35.000")
internal object BrowseResponseTabsFingerprint : Fingerprint(
    interfaces = listOf("Landroid/os/Parcelable;"),
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL, AccessFlags.DECLARED_SYNCHRONIZED),
    returnType = "L",
    parameters = listOf(),
    filters = listOf(
        literal(58173949L),
        methodCall(
            opcode = Opcode.INVOKE_STATIC,
            name = "stream",
            parameters = listOf("Ljava/util/Collection;")
        ),
        fieldAccess(opcode = Opcode.IPUT_OBJECT, definingClass = "this")
    )
)

@get:RequireAppVersion(minVersion = "21.35.000")
internal val browseResponseTabsStreamMethod = findMethodDirect {
    BrowseResponseTabsFingerprint.instructionMatches[1].instruction.methodRef!!
}

/**
 * Taps the navigation button under a touch, found from the raw coordinates of the touch.
 */
internal object PivotBarGestureSingleTapUpFingerprint : Fingerprint(
    name = "onSingleTapUp",
    returnType = "Z",
    parameters = listOf("Landroid/view/MotionEvent;"),
    filters = listOf(
        fieldAccess(type = "Lcom/google/android/libraries/youtube/rendering/ui/pivotbar/PivotBar;"),
        methodCall(smali = "Landroid/view/MotionEvent;->getRawX()F"),
        methodCall(smali = "Landroid/view/MotionEvent;->getRawY()F"),
        methodCall(smali = "Landroid/view/View;->performClick()Z")
    )
)

/**
 * Presses the navigation button under a touch, found from the raw coordinates of the touch.
 */
internal object PivotBarGestureShowPressFingerprint : Fingerprint(
    name = "onShowPress",
    returnType = "V",
    parameters = listOf("Landroid/view/MotionEvent;"),
    filters = listOf(
        methodCall(smali = "Landroid/view/MotionEvent;->getRawX()F"),
        methodCall(smali = "Landroid/view/MotionEvent;->getRawY()F"),
        fieldAccess(type = "Lcom/google/android/libraries/youtube/rendering/ui/pivotbar/PivotBar;"),
        methodCall(smali = "Landroid/view/View;->setPressed(Z)V")
    )
)

/**
 * Long presses the navigation button under a touch, found from the raw coordinates of the touch.
 */
internal object PivotBarLongPressButtonFingerprint : Fingerprint(
    definingClass = "Lcom/google/android/libraries/youtube/rendering/ui/pivotbar/PivotBar;",
    returnType = "V",
    parameters = listOf("Landroid/view/MotionEvent;"),
    filters = listOf(
        methodCall(smali = "Landroid/view/MotionEvent;->getRawX()F"),
        methodCall(smali = "Landroid/view/MotionEvent;->getRawY()F"),
        methodCall(smali = "Landroid/view/View;->performLongClick()Z")
    )
)

/**
 * Passes a scroll on the navigation bar to the view above it, at the raw coordinates of the touch.
 */
internal object PivotBarDispatchScrollFingerprint : Fingerprint(
    definingClass = "Lcom/google/android/libraries/youtube/rendering/ui/pivotbar/PivotBar;",
    returnType = "V",
    parameters = listOf("Landroid/view/MotionEvent;"),
    filters = listOf(
        methodCall(smali = "Landroid/view/MotionEvent;->getRawY()F"),
        methodCall(smali = "Landroid/view/MotionEvent;->getRawX()F"),
        methodCall(smali = "Landroid/view/View;->dispatchTouchEvent(Landroid/view/MotionEvent;)Z")
    )
)

/**
 * The search page, where the query is typed and the suggestions are shown.
 */
internal object SearchFragmentOnCreateViewFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Landroid/view/View;",
    parameters = listOf(
        "Landroid/view/LayoutInflater;",
        "Landroid/view/ViewGroup;",
        "Landroid/os/Bundle;"
    ),
    filters = listOf(
        string("search-lens-button")
    )
)
