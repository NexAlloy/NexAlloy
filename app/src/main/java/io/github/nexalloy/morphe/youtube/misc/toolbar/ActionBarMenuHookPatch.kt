/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.misc.toolbar

import android.view.Menu
import app.morphe.extension.youtube.shared.ActionBarMenu
import io.github.nexalloy.hookMethod
import io.github.nexalloy.patch
import java.lang.ref.WeakReference
import java.util.WeakHashMap

internal val actionBarMenuHookPatch = patch(
    description = "Hooks the creation of the action bar menu and the color of its icons."
) {
    // The third parameter tints the icons with the fifth, and is null if the icons keep their own color.
    // The action bar creates its menu again whenever the color changes, such as while a playlist page scrolls.
    ActionBarCreateMenuFingerprint.hookMethod {
        before { ActionBarMenu.setIconColor(it.args[2], it.args[4] as Int) }
        after { if (!it.hasThrowable()) ActionBarMenu.setMenu(it.args[0] as Menu?) }
    }

    // Home and the Shorts player each have an action bar, but the icons of both have one color. An action bar
    // shown again does not set its color if its own did not change, so the icons kept the white of Shorts.
    val setColor = ActionBarIconColorFingerprint.method
    // NexAlloy: the extension uses the adapter as a weak key. Keep it stable for the life of each bar.
    val bars = WeakHashMap<Any, ActionBarMenu.ActionBarInterface>()
    fun adapt(bar: Any) = bars.getOrPut(bar) {
        val ref = WeakReference(bar)
        ActionBarMenu.ActionBarInterface { color -> ref.get()?.let { setColor.invoke(it, color) } }
    }
    setColor.hookMethod {
        before { ActionBarMenu.onActionBarIconColor(adapt(it.thisObject), it.args[0] as Int) }
    }
    ActionBarShowFingerprint.hookMethod {
        before { ActionBarMenu.onActionBarShown(adapt(it.thisObject)) }
    }
}
