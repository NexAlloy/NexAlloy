/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/5331
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.misc.fix.litholayout

import android.view.MotionEvent
import android.view.View
import app.morphe.extension.youtube.patches.FixLithoLayoutLoopPatch
import io.github.nexalloy.ScopedHook
import io.github.nexalloy.morphe.shared.misc.litho.context.ConversionContext
import io.github.nexalloy.morphe.shared.misc.litho.context.conversionContextPatch
import io.github.nexalloy.morphe.youtube.insertLiteralOverride
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_20_51_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_15_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_23_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_28_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_34_or_greater
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook
import java.util.concurrent.ConcurrentHashMap

/**
 * Some A/B tests of the Litho configuration make the layouts run on the wrong thread, move between threads,
 * or calculate the layouts of list items again in a loop. A loop keeps a layout thread and the main thread busy
 * until the app is closed, also while the app is in the background, which uses much battery.
 * The tests are kept off, as for the users who are not in them.
 */
internal val fixLithoLayoutLoopPatch = patch(
    description = "Fixes the high CPU usage of Litho layouts that are calculated again in a loop.",
) {
    dependsOn(VersionCheck, conversionContextPatch)

    insertLiteralOverride(45532131L) // Layouts on the main thread.
    insertLiteralOverride(45650902L) // Interruptible layouts.
    if (is_21_28_or_greater) insertLiteralOverride(45807884L) // Measure after each layout.
    // The fixes of these A/B tests are always on, as the server can turn them off.
    if (is_21_23_or_greater) insertLiteralOverride(45795775L, true) // Remove released item heights.
    if (is_20_51_or_greater) insertLiteralOverride(45708674L, true) // Detach only the view's own tree.
    // When available, the host flag enables both a concurrent map and a null-safe height lookup.
    insertLiteralOverride(45866719L, true)

    // TODO: Xposed cannot remove just the monitor around item release in RecyclerBinder.unmount.
    // Deferring the whole unmount would also defer detaching the view.

    // Log how long the main thread waits for a layout thread.
    LayoutStateFutureFingerprint.hookMethod(scopedHook(::layoutFutureGet.method) {
        before { FixLithoLayoutLoopPatch.onLayoutWaitStarted() }
        after { FixLithoLayoutLoopPatch.onLayoutWaitFinished() }
    })

    // A component that dispatches a state update each time it's laid out, such as from its render,
    // makes the layouts loop. Litho reports the 50th state update of a layout as a loop, which is an
    // exception only in its debug builds, and the layouts go on. The report is only logged,
    // as a component tree whose later state updates are not laid out can keep showing an old layout.
    ComponentTreeUpdateStateFingerprint.hookMethod(scopedHook(::stateUpdateLoopMessageMethod.method) {
        before {
            if (it.args[1] == STATE_UPDATE_LOOP_MESSAGE) {
                FixLithoLayoutLoopPatch.onStateUpdateLoop(outerParam.args[1] as String?)
            }
        }
    })

    // The height of the Shorts shelf follows its tallest Short, so all of its Shorts are measured one after
    // another by a single layout, and again after each of their layouts. A shelf with many Shorts, such as
    // in the history, keeps the layout threads busy for seconds on a slow device. The page is black until then,
    // and the shelf is an empty space, as it's measured again only after the layouts of its Shorts.
    // All the Shorts of the shelf have the same height, so only the first Short is measured.
    if (is_21_15_or_greater) {
        val context = ::collectionConversionContext.field
        val sizing = ScopedHook()
        ::collectionSizingMethods.dexMethodList.forEach { method ->
            sizing.hookInnerMethod(method.toMethod(), before = {}, after = { param ->
                // Only the first call determines the height. Later calls configure the layout.
                if (!param.hasThrowable() && outerParam.getObjectExtra("collectionSized") == null) {
                    outerParam.setObjectExtra("collectionSized", true)
                    val conversion = ConversionContext(checkNotNull(context.get(outerParam.thisObject)))
                    param.result = FixLithoLayoutLoopPatch.getCollectionSizing(conversion, param.result as Int)
                }
            })
        }
        CollectionComponentFingerprint.hookMethod(sizing)
    }

    // The measure listeners of the list items change the map of the item heights on the layout threads,
    // and the list changes it on the main thread, partly without a lock. A hash map changed by two threads
    // at the same time can break, and a read or a change of a broken map can loop forever on a layout thread.
    // Newer versions create a concurrent map only for the users of an A/B test, so it's always created.
    val heightsField = ::recyclerItemHeightsField.field
    RecyclerBinderConstructorFingerprint.hookMethod {
        after {
            if (it.hasThrowable()) return@after
            @Suppress("UNCHECKED_CAST")
            val heights = heightsField.get(it.thisObject) as? HashMap<Any, Int> ?: return@after
            heightsField.set(it.thisObject, RecyclerItemHeights(heights))
        }
    }

    // The measure listener of a list item checks if the map has the height of the item, and then gets it.
    // The main thread can remove the height in between without a lock, such as when the item is released,
    // and the listener does not check for null. An item whose height was removed meanwhile is handled
    // the same as an item without a height. The A/B test of the concurrent map checks for null instead.
    // Keep the same lookup result if the main thread removes the height between containsKey and get.
    ItemMeasureListenerFingerprint.hookMethod {
        before {
            it.setObjectExtra("previousHeightLookup", heightLookup.get())
            heightLookup.set(HeightLookup())
        }
        after {
            val previous = it.getObjectExtra("previousHeightLookup") as? HeightLookup
            if (previous == null) heightLookup.remove() else heightLookup.set(previous)
        }
    }

    // The light over a pressed button is turned off when the finger is lifted, which the app detects with
    // the window of the activity. A dialog, such as the playback speed menu, has its own window, so there
    // the light is never turned off and the button stays white.
    if (is_21_34_or_greater && android.os.Build.VERSION.SDK_INT >= 33) {
        val turnOff = PressLightTurnOffFingerprint.method
        val captured = ::pressListenerLight.field
        // The generated listener is shared. Only handle the instance capturing this light.
        PressLightTouchFingerprint.hookMethod {
            after {
                if (it.hasThrowable()) return@after
                val event = it.args[1] as MotionEvent
                if (event.actionMasked != MotionEvent.ACTION_DOWN && event.actionMasked != MotionEvent.ACTION_POINTER_DOWN) return@after
                val light = captured.get(it.thisObject)
                if (!turnOff.declaringClass.isInstance(light)) return@after
                val view = it.args[0] as View
                if (FixLithoLayoutLoopPatch.shouldTurnOffPressLight(view, event)) turnOff.invoke(light, view)
            }
        }
    }
}

private val heightLookup = ThreadLocal<HeightLookup>()

private class HeightLookup {
    var map: RecyclerItemHeights? = null
    var key: Any? = null
    var height: Int? = null
}

private class RecyclerItemHeights(heights: Map<Any, Int>) : ConcurrentHashMap<Any, Int>(heights) {
    override fun containsKey(key: Any): Boolean {
        val lookup = heightLookup.get() ?: return super.containsKey(key)
        val height = super.get(key)
        lookup.map = if (height == null) null else this
        lookup.key = key
        lookup.height = height
        return height != null
    }

    override fun get(key: Any): Int? {
        val lookup = heightLookup.get()
        if (lookup?.map === this && lookup.key === key) {
            lookup.map = null
            return lookup.height
        }
        return super.get(key)
    }
}
