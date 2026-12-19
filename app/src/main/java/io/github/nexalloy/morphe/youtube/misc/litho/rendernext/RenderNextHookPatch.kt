/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/6375
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.misc.litho.rendernext

import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.text.Layout
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import app.morphe.extension.shared.patches.ElementHostsPatch
import app.morphe.extension.shared.patches.ElementHostsPatch.BackgroundPaintUnitInterface
import app.morphe.extension.shared.patches.ElementHostsPatch.ImagePaintUnitInterface
import app.morphe.extension.shared.patches.ElementHostsPatch.NodeViewInterface
import app.morphe.extension.shared.patches.ElementHostsPatch.PaintUnitInterface
import app.morphe.extension.shared.patches.ElementHostsPatch.PaintUnitLayerInterface
import app.morphe.extension.shared.patches.ElementHostsPatch.PaintUnitsInterface
import app.morphe.extension.shared.patches.ElementHostsPatch.SinglePaintUnitInterface
import app.morphe.extension.shared.patches.ElementHostsPatch.TextPaintUnitInterface
import app.morphe.extension.shared.patches.components.ContextInterface
import io.github.nexalloy.PatchExecutor
import io.github.nexalloy.morphe.shared.misc.litho.hosts.lithoHostsPatch
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_20_51_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_13_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_23_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_28_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_32_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_42_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_43_or_greater
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook
import java.lang.reflect.Modifier

/**
 * Lets the extension read the texts drawn by the views of the app, which are rendered either
 * with Litho or with RenderNext. RenderNext draws the texts and images as paint units of the views.
 */
internal val renderNextHookPatch = patch(
    description = "Adds support to read the texts and paint units drawn by RenderNext views."
) {
    dependsOn(VersionCheck, lithoHostsPatch)
    registerPaintUnits()
    registerTextUnits()
    registerImageUnits()
    registerNodeViews()
}

private fun PatchExecutor.registerPaintUnits() {
    // Some node views draw a single paint unit after the others. 20.26 has no such views.
    val singles = if (is_20_51_or_greater) ::singlePaintUnits.fieldList else emptyList()
    for (field in ::paintUnitLists.fieldList) {
        ElementHostsPatch.PAINT_UNITS.register(field.declaringClass) { view ->
            object : PaintUnitsInterface, SinglePaintUnitInterface {
                override fun patch_getPaintUnits() = field.get(view) as? List<*>
                override fun patch_getPaintUnit() = singles.firstOrNull { it.declaringClass.isInstance(view) }?.get(view)
            }
        }
    }

    // 21.43+ draws some paint units in layers.
    if (is_21_43_or_greater) {
        val units = PaintUnitLayerGetPaintUnitsFingerprint.method
        val renderNode = ::paintLayerRenderNode.field
        val owner = ::paintLayerOwner.field
        ElementHostsPatch.PAINT_UNITS.register(units.declaringClass) { layer ->
            PaintUnitsInterface { units.invoke(layer) as? List<*> }
        }
        ElementHostsPatch.LAYER.register(units.declaringClass) { layer ->
            object : PaintUnitLayerInterface {
                override fun patch_getRenderNode() = renderNode.get(layer)
                override fun patch_getOwner() = owner.get(layer)
            }
        }
    }

    // Bounds are relative to the view. 20.26 has none, and before 21.09 they are RectF.
    val getNodeId = PaintUnitGetNodeIdFingerprint.method
    val draw = PaintUnitDrawFingerprint.method
    val bounds = if (is_20_51_or_greater) PaintUnitGetBoundsFingerprint.method else null
    ElementHostsPatch.PAINT_UNIT.register(draw.declaringClass) { unit ->
        object : PaintUnitInterface {
            override fun patch_getNodeId() = getNodeId.invoke(unit) as Int

            override fun patch_getBounds(): Rect? = when (val rect = bounds?.invoke(unit)) {
                is RectF -> Rect().also(rect::roundOut)
                else -> rect as? Rect
            }

            override fun patch_draw(canvas: Canvas) {
                draw.invoke(unit, canvas)
            }
        }
    }
    val owner = ::backgroundPaintUnitOwner.field
    val color = ::backgroundPaintUnitColor.field
    val border = ::backgroundPaintUnitBorder.field
    val drawable = ::backgroundPaintUnitDrawable.field
    ElementHostsPatch.BACKGROUND.register(owner.declaringClass) { unit ->
        object : BackgroundPaintUnitInterface {
            override fun patch_getOwner() = owner.get(unit)
            override fun patch_drawsNothing() = color.getInt(unit) ushr 24 == 0 &&
                    border.get(unit) == null && drawable.get(unit) == null
        }
    }
}

private fun PatchExecutor.registerTextUnits() {
    val layout = ::textLayout.field
    val text = if (is_21_32_or_greater) TextPaintUnitGetTextFingerprint.method else null
    val renderNode = layout.declaringClass.declaredFields.firstOrNull {
        it.type.name == "android.graphics.RenderNode" && !Modifier.isStatic(it.modifiers)
    }?.apply { isAccessible = true }
    ElementHostsPatch.TEXT.register(layout.declaringClass) { unit ->
        object : TextPaintUnitInterface {
            override fun patch_getText() = if (text == null) patch_getLayout()?.text else text.invoke(unit) as? CharSequence
            override fun patch_getLayout() = layout.get(unit) as? Layout
            override fun patch_setLayout(replacement: Layout) {
                layout.set(unit, replacement)
                // A recorded render node must be cleared for the new text to be drawn.
                renderNode?.set(unit, null)
            }
        }
    }
}

private fun PatchExecutor.registerImageUnits() {
    // Before 21.42 icon loading does not receive the image source.
    val sourceType = if (is_21_42_or_greater) {
        ImageSourceIconFingerprint.hookMethod(scopedHook(::imageSourceIconGetter.method) {
            after {
                if (innerDepth != 0 || it.hasThrowable()) return@after
                ElementHostsPatch.setLoadingImageSource(outerParam.args[1])
                ElementHostsPatch.setLoadingIcon(it.result)
            }
        })
        ImageSourceIconFingerprint.method.parameterTypes[1]
    } else null

    for (field in ::imageDrawables.fieldList) {
        val sources = if (sourceType == null) emptyList() else imageSources(field.declaringClass, sourceType)
        ElementHostsPatch.IMAGE.register(field.declaringClass) { unit ->
            object : ImagePaintUnitInterface {
                override fun patch_getDrawable() = field.get(unit) as? Drawable
                override fun patch_getImageSources() = Array(sources.size) { sources[it](unit) }
            }
        }
    }
}

// A unit keeps its image sources directly or in an image with getters for its current and next sources.
private fun imageSources(type: Class<*>, sourceType: Class<*>): List<(Any) -> Any?> =
    type.declaredFields.filterNot { Modifier.isStatic(it.modifiers) }.flatMap { field ->
        if (field.type == sourceType) {
            field.isAccessible = true
            return@flatMap listOf(field::get)
        }
        field.type.methods.filter {
            it.returnType == sourceType && it.parameterCount == 0 && !Modifier.isStatic(it.modifiers)
        }.map { getter ->
            field.isAccessible = true
            getter.isAccessible = true
            { unit: Any -> field.get(unit)?.let { getter.invoke(it) } }
        }
    }

private fun PatchExecutor.registerNodeViews() {
    // The element key path identifies the node, such as the second button of a row.
    if (is_21_23_or_greater) {
        val processor = NodeViewGetProcessorFingerprint.method
        val keyPath = NodeViewGetKeyPathFingerprint.method
        for (layout in ::nodeViewLayouts.dexMethodList) {
            ElementHostsPatch.NODE_VIEW.register(classLoader.loadClass(layout.declaredClassName)) { view ->
                NodeViewInterface { processor.invoke(view)?.let { keyPath.invoke(view, it) as? String } }
            }
        }
    }

    // The native processor knows the element from 21.13. Remember it for root views and styled texts.
    if (!is_21_13_or_greater) return
    val relayout = NodeTreeProcessorRelayoutNodeFingerprint.method
    ElementHostsPatch.NODE_TREE_PROCESSOR.register(relayout.declaringClass) { processor ->
        ElementHostsPatch.NodeTreeProcessorInterface { nodeId -> relayout.invoke(processor, nodeId, null) }
    }
    val setters = ::setMeasuredElements.dexMethodList.toMutableList()
    // 21.28+ also passes the element without a width. 21.17–21.26 have two measured setters.
    if (is_21_28_or_greater) setters.add(::setUnmeasuredElement.dexMethod)
    setters.forEach { setter ->
        setter.hookMethod {
            if (setter.isConstructor) {
                before { ElementHostsPatch.setProcessorElement(it.args[0], it.args[1] as ByteArray) }
            } else {
                before { ElementHostsPatch.setProcessorElement(it.thisObject, it.args[0] as ByteArray) }
            }
        }
    }
    NodeTreeProcessorAttachFingerprint.hookMethod {
        before { ElementHostsPatch.setProcessorRootView(it.thisObject, it.args[0] as View) }
    }
    ::nodeTreeProcessorNativeCalls.dexMethodList.forEach { method ->
        method.hookMethod {
            before { ElementHostsPatch.setRunningProcessor(it.thisObject) }
        }
    }
}

/**
 * Calls the hook with the RenderNext view group, the root view of an element or a node view group in it,
 * once it has laid out its children.
 *
 * @param hook A method that takes a [android.view.ViewGroup] and returns void.
 */
internal fun PatchExecutor.hookRenderNextLayout(hook: (ViewGroup) -> Unit) {
    ::paintUnitOwnerLayouts.dexMethodList.forEach { method ->
        method.hookMethod {
            after { if (!it.hasThrowable()) hook(it.thisObject as ViewGroup) }
        }
    }
}

/**
 * Calls the hook with the touches of the RenderNext view groups, before they are given to their children.
 * The view groups dispatch their touches themselves since 20.51. The patch must depend on [renderNextHookPatch].
 *
 * @param hook A method that takes the [android.view.ViewGroup] and the [android.view.MotionEvent],
 *                         and returns if the touch was handled and must not be given to the children.
 */
internal fun PatchExecutor.hookRenderNextTouch(hook: (ViewGroup, MotionEvent) -> Boolean) {
    if (!is_20_51_or_greater) return
    ::paintUnitOwnerTouches.dexMethodList.forEach { method ->
        method.hookMethod {
            before { if (hook(it.thisObject as ViewGroup, it.args[0] as MotionEvent)) it.result = true }
        }
    }
}

/**
 * Hooks the texts that RenderNext lays out, like [io.github.nexalloy.morphe.shared.misc.textcomponent.hookLithoSpannableString]
 * does for Litho. The extension method gets the context of the whole element, see
 * ElementHostsPatch.getRunningProcessorContext(), and is not called for a text without one.
 * The patch must depend on [renderNextHookPatch].
 */
internal fun PatchExecutor.hookRenderNextSpannableString(hook: (ContextInterface, CharSequence) -> CharSequence) {
    if (!is_21_13_or_greater) return
    ::renderNextStyledTexts.dexMethodList.forEach { method ->
        method.hookMethod {
            after {
                val text = it.result as? CharSequence ?: return@after
                val context = ElementHostsPatch.getRunningProcessorContext() ?: return@after
                it.result = hook(context, text)
            }
        }
    }
}
