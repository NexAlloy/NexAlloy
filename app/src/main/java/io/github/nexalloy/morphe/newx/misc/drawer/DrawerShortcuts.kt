/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.misc.drawer

import android.content.Context
import app.morphe.extension.newx.misc.DrawerCatalog
import app.morphe.extension.newx.misc.DrawerTabOpener
import io.github.nexalloy.PatchExecutor
import io.github.nexalloy.hookMethod
import io.github.nexalloy.morphe.newx.settings.newXToggle
import java.util.concurrent.atomic.AtomicReference

private data class Shortcut(
    val option: String,
    val tab: String,
    val icon: String,
    val order: Int,
    val title: () -> String?,
)

private val shortcuts = listOf(
    Shortcut("messages", "DM", "ic_vector_chat_stroke", 110, DrawerTabOpener::getMessagesTitle),
    Shortcut("grok", "GROK", "ic_vector_grok_icon", 120, DrawerTabOpener::getGrokTitle),
    Shortcut(
        "notifications", "NOTIFICATIONS", "ic_vector_notifications_stroke", 130,
        DrawerTabOpener::getNotificationsTitle,
    ),
)

internal fun registerDrawerShortcuts(context: Context) {
    for (shortcut in shortcuts) {
        newXToggle(
            "newx.navigation", "newx.navigation.show_${shortcut.option}_in_drawer",
            "piko_newx_show_${shortcut.option}_in_drawer", shortcut.order, false, visible = false,
        )
        val icon = context.resources.getIdentifier(shortcut.icon, "drawable", context.packageName)
        DrawerCatalog.registerItem("DRAWER_SHORTCUT_${shortcut.option.uppercase()}", icon)
    }
}

internal fun PatchExecutor.drawerShortcutRows(): List<Triple<() -> String?, Int, () -> Unit>> {
    val navigation = ::drawerTabNavigation.result
    val tabCallback = navigation.tabChangeFunctionField.toField()
    val enumType = navigation.communities.toField().declaringClass
    val invoke = tabCallback.type.getMethod("invoke", Any::class.java)
    val dispatcher = navigation.closerField.toField()
    val close = navigation.closerArgField.toField().get(null)
    val send = navigation.closerMethod.toMethod()
    val landing = AtomicReference<Any>()
    navigation.componentConstructor.toConstructor().hookMethod {
        after { if (it.throwable == null) landing.set(it.thisObject) }
    }
    return shortcuts.map { shortcut ->
        val tab = enumType.getField(shortcut.tab).get(null)
        val icon = appContext.resources.getIdentifier(shortcut.icon, "drawable", appContext.packageName)
        val click: () -> Unit = {
            landing.get()?.let { component ->
                invoke.invoke(tabCallback.get(component), tab)
                send.invoke(dispatcher.get(component), close)
            }
        }
        Triple(shortcut.title, icon, click)
    }
}
