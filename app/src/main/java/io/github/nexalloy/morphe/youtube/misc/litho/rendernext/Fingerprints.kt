/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/6375
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.misc.litho.rendernext

import io.github.nexalloy.AllowAbstract
import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.InstructionLocation.MatchFirst
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.anyInstruction
import io.github.nexalloy.morphe.checkCast
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findClassDirect
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findFieldListDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.findMethodListDirect
import io.github.nexalloy.morphe.literal
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.opcode
import io.github.nexalloy.morphe.parameters
import io.github.nexalloy.morphe.shared.misc.proto.RenderNextEnablementCheckFingerprint
import io.github.nexalloy.morphe.string
import io.github.nexalloy.morphe.youtube.misc.sectionlist.SectionListControllerConstructorFingerprint
import java.lang.reflect.Modifier
import org.luckypray.dexkit.result.MethodData

private const val PAINT_UNIT_PACKAGE =
    "Lcom/google/android/libraries/multiplatform/elements/paintunit"

internal const val PAINT_UNIT_CLASS = "$PAINT_UNIT_PACKAGE/PaintUnit;"
internal const val PAINT_UNIT_OWNER_CLASS = "$PAINT_UNIT_PACKAGE/PaintUnitOwner;"
internal const val PAINT_UNIT_LAYER_CLASS = "$PAINT_UNIT_PACKAGE/PaintUnitLayer;"

/**
 * Draws the paint units of a RenderNext view, such as its texts, in order.
 * Matches the root view and the node view groups and views.
 */
private object PaintUnitOwnerOnDrawFingerprint : Fingerprint(
    interfaces = listOf(PAINT_UNIT_OWNER_CLASS),
    name = "onDraw",
    returnType = "V",
    parameters = listOf("Landroid/graphics/Canvas;"),
    filters = listOf(
        fieldAccess(
            opcode = Opcode.IGET_OBJECT,
            definingClass = "this",
            type = "Ljava/util/ArrayList;"
        ),
        methodCall(
            definingClass = "Ljava/util/List;",
            name = "size"
        ),
        methodCall(
            definingClass = "Ljava/util/List;",
            name = "get"
        ),
        checkCast(PAINT_UNIT_CLASS),
        methodCall(
            definingClass = PAINT_UNIT_CLASS,
            parameters = listOf("Landroid/graphics/Canvas;")
        )
    )
)

/**
 * Draws the single paint unit of a RenderNext node view, after the paint units it draws as a node view,
 * such as a text with links or a "Read more" button.
 */
private object SinglePaintUnitOwnerOnDrawFingerprint : Fingerprint(
    name = "onDraw",
    returnType = "V",
    parameters = listOf("Landroid/graphics/Canvas;"),
    filters = listOf(
        methodCall(
            opcode = Opcode.INVOKE_SUPER,
            name = "onDraw"
        ),
        fieldAccess(
            opcode = Opcode.IGET_OBJECT,
            definingClass = "this",
            type = PAINT_UNIT_CLASS
        ),
        methodCall(
            definingClass = PAINT_UNIT_CLASS,
            parameters = listOf("Landroid/graphics/Canvas;")
        )
    )
)

/**
 * Sets the text layout of the RenderNext text paint unit, and the callback of the images in the text.
 */
internal object TextPaintUnitSetLayoutFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    filters = listOf(
        methodCall(
            definingClass = "Landroid/text/style/ImageSpan;",
            name = "getDrawable"
        ),
        methodCall(
            definingClass = "Landroid/graphics/drawable/Drawable;",
            name = "setCallback"
        ),
        fieldAccess(
            opcode = Opcode.IPUT_OBJECT,
            definingClass = "this",
            type = "Landroid/text/Layout;"
        ),
        methodCall(
            definingClass = "Landroid/text/Layout;",
            name = "getText"
        ),
        methodCall(
            definingClass = "Landroid/text/Spanned;",
            name = "getSpans"
        )
    )
) {
    // The layout is the last parameter, the only one in most versions.
    override fun matchesMethod(method: MethodData) = method.paramTypes.lastOrNull()?.descriptor == "Landroid/text/Layout;"
}

/**
 * The text of the RenderNext text paint unit. 21.49+ also gets the text of a paint unit
 * that draws its text as a paragraph instead of a text layout.
 */
@RequireAppVersion(minVersion = "21.32.000")
internal object TextPaintUnitGetTextFingerprint : Fingerprint(
    classFingerprint = TextPaintUnitSetLayoutFingerprint,
    returnType = "Ljava/lang/CharSequence;",
    parameters = listOf(),
    filters = listOf(
        fieldAccess(
            opcode = Opcode.IGET_OBJECT,
            definingClass = "this",
            type = "Landroid/text/Layout;"
        ),
        methodCall(
            definingClass = "Landroid/text/Layout;",
            name = "getText"
        )
    )
)

/**
 * The paint units drawn by a RenderNext layer.
 */
@RequireAppVersion(minVersion = "21.43.000")
internal object PaintUnitLayerGetPaintUnitsFingerprint : Fingerprint(
    interfaces = listOf(PAINT_UNIT_LAYER_CLASS),
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Ljava/util/List;",
    parameters = listOf(),
    filters = listOf(
        fieldAccess(
            opcode = Opcode.IGET_OBJECT,
            definingClass = "this",
            type = "Ljava/util/ArrayList;",
            location = MatchFirst()
        )
    )
)

/**
 * The bounds of a RenderNext paint unit, relative to the view that draws it.
 * The paint unit interface is not obfuscated, and has only this method that returns a rect,
 * a [android.graphics.RectF] before 21.09.
 */
@RequireAppVersion(minVersion = "20.51.000")
@AllowAbstract
internal object PaintUnitGetBoundsFingerprint : Fingerprint(
    definingClass = PAINT_UNIT_CLASS,
    parameters = listOf()
) {
    override fun matchesMethod(method: MethodData) = when (method.returnType?.descriptor) {
        "Landroid/graphics/Rect;", "Landroid/graphics/RectF;" -> true
        else -> false
    }
}

/**
 * Draws a RenderNext paint unit, where its bounds are, on the canvas of the view that draws it.
 */
@AllowAbstract
internal object PaintUnitDrawFingerprint : Fingerprint(
    definingClass = PAINT_UNIT_CLASS,
    returnType = "V",
    parameters = listOf("Landroid/graphics/Canvas;")
)

/**
 * Draws the background color of a RenderNext node, such as the background of a card.
 */
internal object BackgroundPaintUnitDrawFingerprint : Fingerprint(
    interfaces = listOf(PAINT_UNIT_CLASS),
    returnType = "V",
    parameters = listOf("Landroid/graphics/Canvas;"),
    filters = listOf(
        fieldAccess(
            opcode = Opcode.SGET_OBJECT,
            definingClass = "this",
            type = "Landroid/graphics/Paint;"
        ),
        // The paint unit of the borders reads its color after the paint.
        methodCall(
            smali = "Landroid/graphics/Paint;->setColor(I)V",
            location = MatchAfterImmediately()
        )
    )
) {
    override fun matchesMethod(method: MethodData) = method.declaredClass!!.fields.any {
        !Modifier.isStatic(it.accessFlags) && it.typeSign == PAINT_UNIT_OWNER_CLASS
    }
}

/**
 * Draws the image of a RenderNext image paint unit, such as a thumbnail, an avatar or an icon.
 * 21.38+ has two of them, one for the images that are loaded and one for the animated images.
 */
private object ImagePaintUnitDrawFingerprint : Fingerprint(
    interfaces = listOf("Landroid/graphics/drawable/Drawable\$Callback;"),
    returnType = "V",
    parameters = listOf("Landroid/graphics/Canvas;"),
    filters = listOf(
        fieldAccess(
            opcode = Opcode.IGET_OBJECT,
            definingClass = "this",
            type = "Landroid/graphics/drawable/Drawable;"
        ),
        methodCall(
            definingClass = "Landroid/graphics/drawable/Drawable;",
            name = "draw"
        )
    )
) {
    override fun matchesMethod(method: MethodData) = method.declaredClass!!.fields.any {
        it.typeSign == $$"Landroid/widget/ImageView$ScaleType;"
    }
}

/**
 * Loads the image of an image source that the app makes itself, such as an icon.
 * It reads the type of the icon, whose name is the icon, then gets the drawable of that type.
 * Since 21.42 it is passed the image sources of the image paint unit.
 */
@RequireAppVersion(minVersion = "21.42.000")
internal object ImageSourceIconFingerprint : Fingerprint(
    strings = listOf("Unknown CustomImageSource extension: "),
    filters = listOf(
        methodCall(opcode = Opcode.INVOKE_VIRTUAL, parameters = listOf()),
        opcode(Opcode.MOVE_RESULT_OBJECT, location = MatchAfterImmediately()),
        // The value of the icon type.
        fieldAccess(opcode = Opcode.IGET, type = "I", location = MatchAfterImmediately()),
        methodCall(opcode = Opcode.INVOKE_STATIC, parameters = listOf("I"), location = MatchAfterImmediately()),
        methodCall(
            returnType = "Landroid/graphics/drawable/Drawable;",
            parameters = listOf("Landroid/content/Context;", "L"),
            location = MatchAfterWithin(10)
        ),
        // Gets the resource id of an image source that has the name of a resource, or 0.
        methodCall(returnType = "I", parameters = listOf("Landroid/content/Context;", "L"))
    )
)

/**
 * Gets the color of the theme that tints the icon of an image source, 21.31+.
 */
@RequireAppVersion(minVersion = "21.50.000")
internal object ImageSourceTintFingerprint : Fingerprint(
    strings = listOf("Unknown CustomImageSource extension: "),
    filters = listOf(
        methodCall(
            opcode = Opcode.INVOKE_STATIC,
            returnType = "Ljava/lang/Integer;",
            parameters = listOf("Landroid/content/Context;", "L")
        )
    )
)

/**
 * Lays out a RenderNext view group: the root view of an element, or a node view group in it.
 */
private object PaintUnitOwnerLayoutFingerprint : Fingerprint(
    superclass = "Landroid/view/ViewGroup;",
    interfaces = listOf(PAINT_UNIT_OWNER_CLASS),
    name = "onLayout",
    returnType = "V",
    parameters = listOf("Z", "I", "I", "I", "I")
)

/**
 * Dispatches the touches of a RenderNext view group: the root view of an element, or a node view group in it.
 */
private object PaintUnitOwnerTouchFingerprint : Fingerprint(
    superclass = "Landroid/view/ViewGroup;",
    interfaces = listOf(PAINT_UNIT_OWNER_CLASS),
    name = "dispatchTouchEvent",
    returnType = "Z",
    parameters = listOf("Landroid/view/MotionEvent;")
)

private const val ELEMENTS_PACKAGE = "Lcom/google/android/libraries/multiplatform/elements"

internal const val NODE_VIEW_INTERFACE = "$ELEMENTS_PACKAGE/NodeViewInterface;"

private const val NODE_TREE_PROCESSOR_INTERFACE = "$ELEMENTS_PACKAGE/NodeTreeProcessor;"

/**
 * The node tree processor of a RenderNext node view, which draws the element the view is a node of.
 */
@RequireAppVersion(minVersion = "21.23.000")
@AllowAbstract
internal object NodeViewGetProcessorFingerprint : Fingerprint(
    definingClass = NODE_VIEW_INTERFACE,
    returnType = NODE_TREE_PROCESSOR_INTERFACE,
    parameters = listOf()
)

/**
 * The path of element keys of a RenderNext node view, such as
 * "Key_VideoActionButtonWithVmInputController,1,0,1,0,video_action_bar_cell", given its node tree processor.
 */
@RequireAppVersion(minVersion = "21.23.000")
@AllowAbstract
internal object NodeViewGetKeyPathFingerprint : Fingerprint(
    definingClass = NODE_VIEW_INTERFACE,
    returnType = "Ljava/lang/String;",
    parameters = listOf(NODE_TREE_PROCESSOR_INTERFACE)
)

/**
 * Lays out a RenderNext node view group. Matches the node view classes.
 */
private object NodeViewOnLayoutFingerprint : Fingerprint(
    interfaces = listOf(NODE_VIEW_INTERFACE),
    name = "onLayout",
    returnType = "V",
    parameters = listOf("Z", "I", "I", "I", "I")
)

private const val ELEMENTS_RUNTIME_CLASS =
    "Lcom/google/android/libraries/multiplatform/elements/runtime/ElementsRuntimeImpl;"

internal const val NODE_TREE_PROCESSOR_CLASS =
    "Lcom/google/android/libraries/multiplatform/elements/runtime/NodeTreeProcessorImpl;"

private const val ELEMENTS_RETAINED_STATE_CLASS =
    "Lcom/google/android/libraries/multiplatform/elements/ElementsRetainedState;"

/**
 * Passes an element to a RenderNext node tree processor, which draws it in its root view.
 */
private object NodeTreeProcessorSetElementFingerprint : Fingerprint(
    definingClass = NODE_TREE_PROCESSOR_CLASS,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("[B", ELEMENTS_RETAINED_STATE_CLASS)
)

/**
 * The presenter that is the only caller of [NodeTreeProcessorSetElementFingerprint] in some builds,
 * such as 21.32, 21.40 and 21.41, which inline the method here and don't have it.
 * Matches the call that passes the element with the width of the list, and the cast of the processor
 * that the inlined code of the other branch starts with.
 */
private object NodeTreeProcessorInlinedSetElementFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf("L", "Ljava/lang/Object;"),
    filters = listOf(
        string("RenderNextPresenter.ELEMENTS_SERVICES_KEY"),
        methodCall(
            opcode = Opcode.INVOKE_INTERFACE,
            definingClass = NODE_TREE_PROCESSOR_INTERFACE,
            parameters = listOf("[B", "I", "I", ELEMENTS_RETAINED_STATE_CLASS)
        ),
        checkCast(NODE_TREE_PROCESSOR_CLASS, location = MatchAfterWithin(5)),
        // NexAlloy: the inlined branch forwards the processor and bytes to a Runnable.
        // 21.40 erases its argument types and calls the constructor with invoke-direct/range.
        anyInstruction(
            methodCall(
                name = "<init>",
                parameters = listOf(NODE_TREE_PROCESSOR_CLASS, "[B", ELEMENTS_RETAINED_STATE_CLASS, "I"),
                opcode = Opcode.INVOKE_DIRECT
            ),
            methodCall(
                name = "<init>",
                parameters = listOf("Ljava/lang/Object;", "Ljava/lang/Object;", "Ljava/lang/Object;", "I", "[I"),
                opcode = Opcode.INVOKE_DIRECT_RANGE
            ),
            location = MatchAfterWithin(12)
        )
    )
)

/**
 * Passes an element and the width of the list to a RenderNext node tree processor.
 */
private object NodeTreeProcessorSetMeasuredElementFingerprint : Fingerprint(
    definingClass = NODE_TREE_PROCESSOR_CLASS,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("[B", "I", "I", ELEMENTS_RETAINED_STATE_CLASS)
)

/**
 * Passes an element that is already parsed to the native code of a RenderNext node tree processor,
 * such as the items of a horizontal shelf. Matches the methods with and without the size of the list.
 */
private object NodeTreeProcessorSetParsedElementFingerprint : Fingerprint(
    definingClass = NODE_TREE_PROCESSOR_CLASS,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
) {
    // Parsed elements are passed to native code as message and arena pointers.
    override fun matchesMethod(method: MethodData) = method.instructions.any {
        val reference = it.methodRef ?: return@any false
        reference.name.startsWith("jniSetElement") &&
                reference.declaredClass?.descriptor == NODE_TREE_PROCESSOR_CLASS &&
                reference.parameters.take(4) == listOf("J", "J", "J", "J")
    }
}

@get:RequireAppVersion(minVersion = "21.17.000")
internal val setParsedElements = findMethodListDirect {
    NodeTreeProcessorSetParsedElementFingerprint.matchAll().map { it.method }
}

/**
 * Attaches a RenderNext node tree processor to the root view that draws its element.
 */
@RequireAppVersion(minVersion = "21.13.000")
internal object NodeTreeProcessorAttachFingerprint : Fingerprint(
    definingClass = NODE_TREE_PROCESSOR_CLASS,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("L"),
    filters = listOf(
        // Runtime of the processor, and the native handle of the processor.
        fieldAccess(opcode = Opcode.IGET_OBJECT, definingClass = "this", type = ELEMENTS_RUNTIME_CLASS),
        fieldAccess(opcode = Opcode.IGET_WIDE, definingClass = "this", type = "J"),
        methodCall(
            definingClass = ELEMENTS_RUNTIME_CLASS,
            name = "jniAttachNodeTreeProcessor"
        )
    )
)

@get:RequireAppVersion(minVersion = "21.13.000")
internal val processorRuntime = findFieldDirect {
    NodeTreeProcessorAttachFingerprint.instructionMatches[0].instruction.fieldRef!!
}

@get:RequireAppVersion(minVersion = "21.13.000")
internal val processorHandle = findFieldDirect {
    NodeTreeProcessorAttachFingerprint.instructionMatches[1].instruction.fieldRef!!
}

@get:RequireAppVersion(minVersion = "21.13.000")
internal val attachNodeTreeProcessor = findMethodDirect {
    NodeTreeProcessorAttachFingerprint.instructionMatches.last().instruction.methodRef!!
}

@RequireAppVersion(minVersion = "21.13.000")
internal object ScheduleAnimationFingerprint : Fingerprint(
    definingClass = ELEMENTS_RUNTIME_CLASS,
    name = "scheduleAnimation",
    returnType = "V",
    parameters = listOf("J")
)

/**
 * Applies the layout of an element to its RenderNext root view, which is measured again if its size changed.
 */
@RequireAppVersion(minVersion = "21.13.000")
internal object RootViewApplyLayoutFingerprint : Fingerprint(
    superclass = "Landroid/view/ViewGroup;",
    filters = listOf(
        string("ElementsView.requestLayout")
    )
)

@RequireAppVersion(minVersion = "21.13.000")
internal object RootViewOnMeasureFingerprint : Fingerprint(
    classFingerprint = RootViewApplyLayoutFingerprint,
    name = "onMeasure",
    returnType = "V",
    parameters = listOf("I", "I")
)

/**
 * Makes the text of a RenderNext text with its styles, before the text is measured.
 * Matches one method for the texts of a TextType proto and, in some versions,
 * one for the texts of a Paragraph.
 */
private object RenderNextStyledTextFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = "Ljava/lang/CharSequence;",
    parameters = listOf(
        "Landroid/content/Context;",
        "Landroid/util/DisplayMetrics;",
        "L", // TextType or Paragraph.
        "Ljava/lang/CharSequence;",
        "L",
        "L",
        "L",
        "Ljava/util/Map;",
        "L",
        "L",
        "I"
    )
)

/**
 * The methods of the node tree processor that call its native code, which can lay out the texts of its element.
 * Also matches the constructor, which must not be hooked.
 */
private object NodeTreeProcessorNativeCallFingerprint : Fingerprint(
    definingClass = NODE_TREE_PROCESSOR_CLASS,
    isStatic = false,
    filters = listOf(
        methodCall(
            opcode = Opcode.INVOKE_STATIC,
            definingClass = "this"
        )
    )
)

internal val paintUnitLists = findFieldListDirect {
    PaintUnitOwnerOnDrawFingerprint.matchAll().map { it.instructionMatches.first().instruction.fieldRef!! }
}

@get:RequireAppVersion(minVersion = "20.51.000")
internal val singlePaintUnits = findFieldListDirect {
    SinglePaintUnitOwnerOnDrawFingerprint.matchAll().map { it.instructionMatches[1].instruction.fieldRef!! }
}

internal val imagePaintUnitDraws = findMethodListDirect {
    ImagePaintUnitDrawFingerprint.matchAll().map { it.method }
}

internal val imageDrawables = findFieldListDirect {
    ImagePaintUnitDrawFingerprint.matchAll().map { it.instructionMatches.first().instruction.fieldRef!! }
}

internal val textLayout = findFieldDirect {
    TextPaintUnitSetLayoutFingerprint.instructionMatches[2].instruction.fieldRef!!
}

@get:RequireAppVersion(minVersion = "21.42.000")
internal val imageSourceIconGetter = findMethodDirect {
    ImageSourceIconFingerprint.instructionMatches.first().instruction.methodRef!!
}

@get:RequireAppVersion(minVersion = "21.42.000")
internal val imageSourceResourceGetter = findMethodDirect {
    ImageSourceIconFingerprint.instructionMatches.last().instruction.methodRef!!
}

internal val paintUnitOwnerLayouts = findMethodListDirect {
    PaintUnitOwnerLayoutFingerprint.matchAll().map { it.method }
}

@get:RequireAppVersion(minVersion = "20.51.000")
internal val paintUnitOwnerTouches = findMethodListDirect {
    PaintUnitOwnerTouchFingerprint.matchAll().map { it.method }
}

@get:RequireAppVersion(minVersion = "21.23.000")
internal val nodeViewLayouts = findMethodListDirect {
    val keyPath = NodeViewGetKeyPathFingerprint()
    NodeViewOnLayoutFingerprint.matchAll().map { it.method }.filterNot { layout ->
        // The node view of a leaf node (a View and not a ViewGroup) has no key path:
        // its implementation only throws, or newer versions don't implement it at all.
        layout.declaredClass!!.methods.firstOrNull {
            it.name == keyPath.name && it.paramTypeNames == keyPath.paramTypeNames
        }?.instructions?.none { it.opcode == Opcode.THROW.opCode } != true
    }
}

@get:RequireAppVersion(minVersion = "21.13.000")
internal val setMeasuredElements = findMethodListDirect {
    NodeTreeProcessorSetMeasuredElementFingerprint.matchAll().map { it.method }
}

@get:RequireAppVersion(minVersion = "21.28.000")
internal val setUnmeasuredElement = findMethodDirect {
    // Whether the method without the width is inlined differs by build, and not by version.
    NodeTreeProcessorSetElementFingerprint.matchOrNull()?.method
        ?: NodeTreeProcessorInlinedSetElementFingerprint.instructionMatches.last().instruction.methodRef!!
}

@get:RequireAppVersion(minVersion = "21.13.000")
internal val renderNextStyledTexts = findMethodListDirect {
    RenderNextStyledTextFingerprint.matchAll().map { it.method }
}

@get:RequireAppVersion(minVersion = "21.13.000")
internal val nodeTreeProcessorNativeCalls = findMethodListDirect {
    // The processor has more than ten native callers. Restrict the instruction search
    // to its known class instead of using the general fingerprint query.
    NodeTreeProcessorAttachFingerprint().declaredClass!!.methods.filter {
        it.name != "<init>" && !Modifier.isStatic(it.accessFlags) &&
                NodeTreeProcessorNativeCallFingerprint.matchOrNull(it) != null
    }
}

@get:RequireAppVersion(minVersion = "21.43.000")
internal val paintLayerRenderNode = findFieldDirect {
    PaintUnitLayerGetPaintUnitsFingerprint().declaredClass!!.fields.first {
        !Modifier.isStatic(it.accessFlags) && it.typeSign == "Landroid/graphics/RenderNode;"
    }
}

@get:RequireAppVersion(minVersion = "21.43.000")
internal val paintLayerOwner = findFieldDirect {
    PaintUnitLayerGetPaintUnitsFingerprint().declaredClass!!.fields.first {
        !Modifier.isStatic(it.accessFlags) && it.typeSign == PAINT_UNIT_OWNER_CLASS
    }
}

internal val backgroundPaint = findFieldDirect {
    BackgroundPaintUnitDrawFingerprint.instructionMatches.first().instruction.fieldRef!!
}

internal val backgroundPaintUnitOwner = findFieldDirect {
    BackgroundPaintUnitDrawFingerprint().declaredClass!!.fields.first {
        !Modifier.isStatic(it.accessFlags) && it.typeSign == PAINT_UNIT_OWNER_CLASS
    }
}

// The paint unit draws its color, its border, which draws itself, and its drawable.
internal val backgroundPaintUnitColor = findFieldDirect {
    val draw = BackgroundPaintUnitDrawFingerprint.match()
    val setColor = draw.instructionMatches.last()
    val color = setColor.instruction.registers[1]
    draw.method.instructions.take(setColor.index).last {
        it.opcode == Opcode.IGET.opCode && it.registers[0] == color
    }.fieldRef!!
}

internal val backgroundPaintUnitDrawable = findFieldDirect {
    BackgroundPaintUnitDrawFingerprint().declaredClass!!.fields.single {
        !Modifier.isStatic(it.modifiers) && it.typeSign == "Landroid/graphics/drawable/Drawable;"
    }
}

internal val backgroundPaintUnitBorder = findFieldDirect {
    val draw = BackgroundPaintUnitDrawFingerprint()
    val fields = draw.declaredClass!!.fields.filterNot { Modifier.isStatic(it.modifiers) }
    draw.instructions.firstNotNullOf { instruction ->
        if (instruction.opcode != Opcode.INVOKE_VIRTUAL.opCode) return@firstNotNullOf null
        val call = instruction.methodRef!!
        if (call.returnType?.descriptor != "V" || call.parameters != listOf("Landroid/graphics/Canvas;")) {
            return@firstNotNullOf null
        }
        val type = call.declaredClass!!.descriptor
        if (type == "Landroid/graphics/drawable/Drawable;") return@firstNotNullOf null
        fields.singleOrNull { it.typeSign == type }
    }
}

@get:RequireAppVersion("21.13.000")
internal val textPaintUnitDraw = findMethodDirect {
    val draw = PaintUnitDrawFingerprint()
    TextPaintUnitSetLayoutFingerprint().declaredClass!!.methods.single {
        it.name == draw.name && it.parameters == draw.parameters && !Modifier.isAbstract(it.modifiers)
    }
}

/**
 * The id of the node that a RenderNext paint unit draws.
 */
@AllowAbstract
internal object PaintUnitGetNodeIdFingerprint : Fingerprint(
    definingClass = PAINT_UNIT_CLASS,
    returnType = "I",
    parameters = listOf()
)

/**
 * Measures a RenderNext node again, and resizes its element if the size changed.
 */
@RequireAppVersion(minVersion = "21.13.000")
internal object NodeTreeProcessorRelayoutNodeFingerprint : Fingerprint(
    definingClass = NODE_TREE_PROCESSOR_CLASS,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("I", "Ljava/lang/Object;"),
    filters = listOf(
        methodCall(
            opcode = Opcode.INVOKE_STATIC,
            definingClass = "this",
            name = "jniRelayout"
        )
    )
)

/**
 * Converts an element of a list, such as the feed, and checks if RenderNext draws it.
 * The check reads an input stream of the bytes of the element. Matches every converter, in 20.51 and later.
 */
private object RenderNextEnablementCheckResultFingerprint : Fingerprint(
    filters = listOf(
        // The input stream of the bytes of the element.
        methodCall(
            opcode = Opcode.INVOKE_STATIC,
            parameters = listOf("[B", "I", "I", "Z")
        ),
        methodCall(
            reference = { RenderNextEnablementCheckFingerprint() },
            location = MatchAfterWithin(2)
        ),
        opcode(Opcode.MOVE_RESULT, location = MatchAfterImmediately())
    )
)

/**
 * Lets the app draw the elements outside of the lists with RenderNext, such as the overlay of the Shorts player.
 */
@RequireAppVersion(minVersion = "21.50.000")
internal object RenderNextUIFeatureFlagFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Z",
    parameters = listOf(),
    filters = listOf(
        literal(RENDER_NEXT_UI_FLAG)
    )
)

/**
 * Attaches again the overlay of the Shorts player drawn with RenderNext, if it's kept for the same Short.
 */
@RequireAppVersion(minVersion = "21.50.000")
internal object RenderNextShortsOverlayFeatureFlagFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Z",
    parameters = listOf(),
    filters = listOf(
        literal(RENDER_NEXT_SHORTS_OVERLAY_FLAG)
    )
)

/**
 * Draws an element outside of a list, such as the overlay of the Shorts player, with RenderNext or Litho.
 * RenderNext needs the width the element is drawn in.
 */
@RequireAppVersion(minVersion = "21.50.000")
internal object RenderNextUiPresenterFingerprint : Fingerprint(
    returnType = "V",
    strings = listOf("Presenting RenderNext UI with unknown width"),
    filters = listOf(
        methodCall(reference = { RenderNextUIFeatureFlagFingerprint() }),
        methodCall(smali = $$"Landroid/view/View$MeasureSpec;->getMode(I)I"),
        // NexAlloy: change the width check and the width passed to the RenderNext constructor only.
        methodCall(opcode = Opcode.INVOKE_STATIC, parameters = listOf("Z", "Ljava/lang/Object;"), returnType = "V"),
        methodCall(smali = $$"Landroid/view/View$MeasureSpec;->getSize(I)I"),
        methodCall(name = "<init>", parameters = listOf(
            "Lcom/google/android/libraries/multiplatform/elements/ElementsServices;",
            "Landroid/content/Context;", "I", "I"
        ))
    )
) {
    // NexAlloy: 21.51 adds a second int after the width spec. Only the container and width are used.
    override fun matchesMethod(method: MethodData) = method.parameters.let {
        it.firstOrNull() == "Landroid/view/ViewGroup;" && it.getOrNull(4) == "I"
    }
}

/**
 * The presenter that draws a RenderNext element in a view of its own.
 * Matches the read of the services of RenderNext from their supplier, and the check that the
 * presentation gives them.
 */
@RequireAppVersion(minVersion = "21.50.000")
internal object RenderNextElementsViewPresenterFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf("L", "Ljava/lang/Object;"),
    strings = listOf(
        "RenderNextPresenter.ELEMENTS_SERVICES_KEY",
        "ElementsServices not provided in PresentContext so ElementsView cannot be initialized. Either provide it inside the PresentContext or call present with ElementsServices."
    ),
    filters = listOf(
        // NexAlloy: the presenter reads the services through a supplier in the presentation context.
        methodCall(parameters = listOf("Ljava/lang/String;"), returnType = "Ljava/lang/Object;"),
        methodCall(opcode = Opcode.INVOKE_INTERFACE, parameters = listOf(), returnType = "Ljava/lang/Object;"),
        checkCast("Lcom/google/android/libraries/multiplatform/elements/ElementsServices;"),
        opcode(Opcode.IF_NEZ, location = MatchAfterWithin(3))
    )
)

/**
 * Gives the services of RenderNext to the presentation of the elements of a list.
 * Matches the read of the supplier of the services.
 */
@RequireAppVersion(minVersion = "21.50.000")
internal object ElementsServicesDecoratorFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf("L", "L", "I"),
    filters = listOf(
        string("RenderNextPresenter.ELEMENTS_SERVICES_KEY"),
        fieldAccess(definingClass = "this", opcode = Opcode.IGET_OBJECT),
        string("RenderNextPresenter.LOCAL_ELEMENTS_SERVICES_KEY")
    )
)

/**
 * Matches the write of the supplier of the services.
 */
@RequireAppVersion(minVersion = "21.50.000")
internal object ElementsServicesDecoratorConstructorFingerprint : Fingerprint(
    classFingerprint = ElementsServicesDecoratorFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR),
    returnType = "V",
    filters = listOf(
        fieldAccess(
            reference = { ElementsServicesDecoratorFingerprint.instructionMatches[1].instruction.fieldRef!! },
            opcode = Opcode.IPUT_OBJECT
        )
    )
)

@get:RequireAppVersion(minVersion = "21.50.000")
internal val elementsServicesSupplier = findFieldDirect {
    ElementsServicesDecoratorConstructorFingerprint.instructionMatches.first().instruction.fieldRef!!
}

@get:RequireAppVersion(minVersion = "21.50.000")
internal val sectionListElementsServicesSupplier = findFieldDirect {
    val supplierType = elementsServicesSupplier().typeSign
    SectionListControllerConstructorFingerprint().declaredClass!!.fields.single {
        !Modifier.isStatic(it.modifiers) && it.typeSign == supplierType
    }
}

/**
 * Builds the configuration of RenderNext from the feature flags of the app.
 * Matches the read of the first flag. 21.33+
 */
@RequireAppVersion(minVersion = "21.50.000")
internal object RenderNextConfigFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    filters = listOf(
        literal(45822394L)
    )
)

/**
 * Presents an element of a list with RenderNext, or with Litho if RenderNext can't draw it.
 * Matches the check that the element is meant to be drawn with RenderNext, its class.
 */
@RequireAppVersion(minVersion = "21.50.000")
internal object HybridElementPresenterFingerprint : Fingerprint(
    returnType = "V",
    strings = listOf(
        "HybridElementPresenter requires a known width to use RenderNext.",
        "HybridElementPresenter: ElementsServices not provided through builder or PresentContext."
    ),
    filters = listOf(
        opcode(Opcode.INSTANCE_OF)
    )
)

/**
 * The constructor of the presenters of a list, given as the providers of the presenters by the
 * class of the item they present. Matches the call to the constructor of the superclass.
 */
@RequireAppVersion(minVersion = "21.50.000")
internal object PresenterViewPoolConstructorFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR),
    parameters = listOf("Ljava/util/Map;", "Ljava/util/Map;"),
    strings = listOf(
        "Duplicate keys are not allowed in the maps provided to BasePresenterViewPool.Repeated entries: "
    ),
    filters = listOf(
        methodCall(smali = "Ljava/lang/Object;-><init>()V", location = MatchFirst())
    )
)

/**
 * Gives the view type of an item of a list: the index of the presenter registered for its class,
 * or -1 if the list has none, and then the item is drawn as an empty space.
 * Matches the read of the view types by class.
 */
@RequireAppVersion(minVersion = "21.50.000")
internal object PresenterViewTypeFingerprint : Fingerprint(
    classFingerprint = PresenterViewPoolConstructorFingerprint,
    returnType = "I",
    parameters = listOf("Ljava/lang/Object;"),
    strings = listOf("AutoValue_"),
    filters = listOf(
        fieldAccess(opcode = Opcode.IGET_OBJECT, type = "Ljava/util/Map;"),
        methodCall(
            smali = "Ljava/util/Map;->get(Ljava/lang/Object;)Ljava/lang/Object;",
            location = MatchAfterImmediately()
        )
    )
)

/**
 * Registers the factory of the presenter of the items of a class.
 */
@RequireAppVersion(minVersion = "21.50.000")
internal object RegisterPresenterFactoryFingerprint : Fingerprint(
    classFingerprint = PresenterViewPoolConstructorFingerprint,
    returnType = "V",
    parameters = listOf("Ljava/lang/Class;", "L"),
    strings = listOf(
        "Attempted to register a presenter factory with the same model type twice.model=%s  registered=%s  new=%s"
    )
)

/**
 * Creates the presenter of a view type. Matches the cast of the provider of the presenter.
 */
@RequireAppVersion(minVersion = "21.50.000")
internal object CreatePresenterFingerprint : Fingerprint(
    classFingerprint = PresenterViewPoolConstructorFingerprint,
    returnType = "L",
    parameters = listOf("I", "Landroid/view/ViewGroup;"),
    filters = listOf(
        methodCall(smali = "Ljava/util/Map;->get(Ljava/lang/Object;)Ljava/lang/Object;"),
        opcode(Opcode.MOVE_RESULT_OBJECT, location = MatchAfterImmediately()),
        opcode(Opcode.CHECK_CAST, location = MatchAfterImmediately()),
        opcode(Opcode.INVOKE_INTERFACE, location = MatchAfterImmediately())
    )
)

/**
 * The factory that gives the presenter of a provider, as the app registers the presenter of
 * the elements drawn with RenderNext. Matches the read of the provider.
 */
@RequireAppVersion(minVersion = "21.50.000")
internal object ProviderPresenterFactoryFingerprint : Fingerprint(
    interfaces = { listOf(RegisterPresenterFactoryFingerprint().paramTypes[1].descriptor) },
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    parameters = listOf("Landroid/view/ViewGroup;"),
    filters = listOf(
        fieldAccess(
            opcode = Opcode.IGET_OBJECT,
            type = { CreatePresenterFingerprint.instructionMatches[2].instruction.classRef!!.descriptor },
            location = MatchFirst()
        ),
        opcode(Opcode.INVOKE_INTERFACE, location = MatchAfterImmediately()),
        opcode(Opcode.MOVE_RESULT_OBJECT, location = MatchAfterImmediately()),
        opcode(Opcode.CHECK_CAST, location = MatchAfterImmediately()),
        opcode(Opcode.RETURN_OBJECT, location = MatchAfterImmediately())
    )
)

@get:RequireAppVersion(minVersion = "21.50.000")
internal val renderNextEnablementCheckResults = findMethodListDirect {
    RenderNextEnablementCheckResultFingerprint.matchAll().map { it.method }
}

@get:RequireAppVersion(minVersion = "21.50.000")
internal val renderNextPresenterContext = findFieldDirect {
    RenderNextElementsViewPresenterFingerprint().declaredClass!!.fields.single {
        it.typeSign == "Landroid/content/Context;"
    }
}

@get:RequireAppVersion(minVersion = "21.50.000")
internal val renderNextPresentationLookup = findMethodDirect {
    RenderNextElementsViewPresenterFingerprint.instructionMatches[0].instruction.methodRef!!
}

@get:RequireAppVersion(minVersion = "21.50.000")
@get:AllowAbstract
internal val renderNextServicesGetter = findMethodDirect {
    RenderNextElementsViewPresenterFingerprint.instructionMatches[1].instruction.methodRef!!
}

@get:RequireAppVersion(minVersion = "21.50.000")
internal val renderNextConfigFlagReaders = findMethodListDirect {
    RenderNextConfigFingerprint().instructions.mapNotNull { it.methodRef }
        .filter { it.descriptor.endsWith("JZ)Z") }.distinctBy { it.descriptor }
}

@get:RequireAppVersion(minVersion = "21.50.000")
internal val renderNextElementClass = findClassDirect {
    HybridElementPresenterFingerprint.instructionMatches.first().instruction.classRef!!
}

@get:RequireAppVersion(minVersion = "21.50.000")
internal val presenterViewTypes = findFieldDirect {
    PresenterViewTypeFingerprint.instructionMatches.first().instruction.fieldRef!!
}

@get:RequireAppVersion(minVersion = "21.50.000")
internal val providerPresenterFactoryConstructor = findMethodDirect {
    val factory = ProviderPresenterFactoryFingerprint.match()
    val provider = factory.instructionMatches.first().instruction.fieldRef!!.typeSign
    factory.method.declaredClass!!.methods.single {
        it.isConstructor && it.paramTypes.singleOrNull()?.descriptor == provider
    }
}

@get:RequireAppVersion(minVersion = "21.50.000")
internal val imageSourceTintColor = findMethodDirect {
    ImageSourceTintFingerprint.instructionMatches.first().instruction.methodRef!!
}

@get:RequireAppVersion(minVersion = "21.50.000")
internal val renderNextUiWidthCheck = findMethodDirect {
    RenderNextUiPresenterFingerprint.instructionMatches[2].instruction.methodRef!!
}

@get:RequireAppVersion(minVersion = "21.50.000")
internal val renderNextUiConstructor = findMethodDirect {
    RenderNextUiPresenterFingerprint.instructionMatches.last().instruction.methodRef!!
}

/**
 * Loads the animation of a RenderNext animation paint unit, such as the like button of a liked Short.
 */
internal object AnimationPaintUnitLoadFingerprint : Fingerprint(
    interfaces = listOf("Landroid/graphics/drawable/Drawable\$Callback;"),
    strings = listOf("No AnimatedVectorTypeSource provided for AnimatedVectorType.")
)

/**
 * Calls the item touch listeners of a list in a loop. Matches two methods: the one that finds
 * the listener that intercepts a touch, and the one that cancels the touch of the other listeners.
 */
private object RecyclerViewItemTouchListenersFingerprint : Fingerprint(
    definingClass = "Landroid/support/v7/widget/RecyclerView;",
    returnType = "Z",
    parameters = listOf("Landroid/view/MotionEvent;"),
    filters = listOf(
        methodCall(smali = "Ljava/util/ArrayList;->size()I"),
        opcode(Opcode.MOVE_RESULT, location = MatchAfterImmediately()),
        opcode(Opcode.IF_GE, location = MatchAfterWithin(4)),
        methodCall(
            smali = "Ljava/util/ArrayList;->get(I)Ljava/lang/Object;",
            location = MatchAfterImmediately()
        )
    )
)

@get:RequireAppVersion(minVersion = "21.50.000")
internal val recyclerViewItemTouchListeners = findMethodListDirect {
    RecyclerViewItemTouchListenersFingerprint.matchAll().map { it.method }.also { methods ->
        check(methods.size == 2 && methods.count { it.name == "onInterceptTouchEvent" } == 1)
    }
}
