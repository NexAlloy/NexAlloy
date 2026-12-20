package io.github.nexalloy.morphe.newx.settings

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.os.Bundle
import app.morphe.extension.crimera.settings.PikoSettingsActivity
import app.morphe.extension.crimera.settings.SettingsRegistry
import app.morphe.extension.newx.misc.DrawerTabOpener
import app.morphe.extension.newx.settings.ComposeSettingsHook
import app.morphe.extension.newx.settings.NewXSettingsActivity
import app.morphe.extension.newx.settings.NewXSettingsHost
import app.morphe.extension.newx.settings.PikoSettingsIcon
import io.github.nexalloy.ExtensionResourceHook
import io.github.nexalloy.PatchExecutor
import io.github.nexalloy.addModuleAssets
import io.github.nexalloy.hookExtensionClassLoading
import io.github.nexalloy.hookMethod
import io.github.nexalloy.morphe.newx.misc.drawer.CustomizeDrawer
import io.github.nexalloy.morphe.newx.misc.drawer.DrawerMenu
import io.github.nexalloy.morphe.newx.misc.drawer.DrawerMenuRow
import io.github.nexalloy.morphe.newx.misc.drawer.drawerShortcutRows
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook
import java.lang.reflect.Array as ReflectArray
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.lang.reflect.Proxy

private const val OPEN_PIKO_SETTINGS = "io.github.nexalloy.action.PIKO_SETTINGS"

internal val PikoSettings = patch(name = "<PikoSettings>") {
    val host = ::PikoHostOnCreate.method.declaringClass
    val moduleLoader = NewXSettingsActivity::class.java.classLoader!!
    hookExtensionClassLoading(moduleLoader)
    dependsOn(ExtensionResourceHook)

    NewXSettingsHost.install()
    registerNewXSettings()
    SettingsRegistry.load()

    ComposeSettingsHook::class.java.getDeclaredMethod("getSettingsIntent").hookMethod {
        before {
            it.result = Intent(appContext, host)
                .setAction(OPEN_PIKO_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    // The offline patch declares NewXSettingsActivity in X's manifest. In the runtime module,
    // use an internal Activity component and instantiate the same upstream page for its Intent.
    Instrumentation::class.java.getMethod(
        "newActivity", ClassLoader::class.java, String::class.java, Intent::class.java
    ).hookMethod {
        before { param ->
            if (param.args[1] == host.name &&
                (param.args[2] as? Intent)?.action == OPEN_PIKO_SETTINGS
            ) {
                param.result = NewXSettingsActivity()
            }
        }
    }
    PikoSettingsActivity::class.java.getDeclaredMethod("onCreate", Bundle::class.java).hookMethod {
        before { (it.thisObject as Activity).addModuleAssets() }
    }
    PikoSettingsActivity::class.java.getMethod("getClassLoader").hookMethod {
        before { if (it.thisObject is NewXSettingsActivity) it.result = moduleLoader }
    }
    addPikoSettingsEntry()
}

private fun PatchExecutor.addPikoSettingsEntry() {
    val title = ::SettingsTitleConstructor.constructor.newInstance(ComposeSettingsHook.getSettingsTitleResId())
    val icon = SettingsIconConstructor.constructor.newInstance(PikoSettingsIcon.getDrawableId())
    val item = SettingsItemConstructor.constructor
    val (titleIndex, iconIndex, clickIndex, targetIndex) = ::SettingsRowParameters.result
    val unitType = classLoader.loadClass("kotlin.Unit")
    val unit = unitType.declaredFields.single { it.type == unitType && Modifier.isStatic(it.modifiers) }
        .apply { isAccessible = true }.get(null)
    fun callback(label: String, click: () -> Unit) =
        Proxy.newProxyInstance(classLoader, arrayOf(item.parameterTypes[clickIndex])) { proxy, method, args ->
            when (method.name) {
                "invoke" -> {
                    click()
                    unit
                }
                "toString" -> label
                "hashCode" -> System.identityHashCode(proxy)
                "equals" -> proxy === args?.firstOrNull()
                else -> error("Unexpected settings callback: ${method.name}")
            }
        }

    val onClick = callback(ComposeSettingsHook.getSettingsTitle()) {
        ComposeSettingsHook.getSettingsClickHandler().invoke()
    }
    val destination = SettingsIntentConstructor.constructor.newInstance(ComposeSettingsHook.getSettingsIntent())
    // Piko fills unassigned slots with zero. Reflection needs the boxed default of each primitive.
    val types = item.parameterTypes
    val values = Array<Any?>(types.size) { index ->
        val type = types[index]
        if (type.isPrimitive) ReflectArray.get(ReflectArray.newInstance(type, 1), 0) else null
    }
    values[titleIndex] = title
    values[iconIndex] = icon
    values[clickIndex] = onClick
    values[targetIndex] = destination

    // Append at the same section constructor as Piko, before the host consumes the list.
    val section = ::SettingsSectionConstructor.constructor
    val sectionTypes = section.parameterTypes
    val rows = sectionTypes.indices.single { sectionTypes[it] == List::class.java }
    SettingsMenu.hookMethod(scopedHook(section) {
        before {
            val row = item.newInstance(*values)
            it.args[rows] = ComposeSettingsHook.appendRow(it.args[rows] as List<*>, row)
        }
    })

    val nativeSettingsIcon = ::NativeSettingsIcon.field.get(null)
    val nativeProfileIcon = if (isPatchEnabled(CustomizeDrawer)) ::NativeProfileIcon.field.get(null) else null
    val shortcuts = if (nativeProfileIcon == null) {
        emptyList()
    } else {
        val iconConstructor = SettingsIconConstructor.constructor
        drawerShortcutRows().map { (title, drawable, click) ->
            Triple(title, iconConstructor.newInstance(drawable), callback("Piko drawer shortcut", click))
        }
    }

    fun addDrawerRows(method: Method, args: Array<Any?>, titleIndex: Int, iconIndex: Int, clickIndex: Int) {
        val nativeIcon = args[iconIndex]
        if (nativeIcon !== nativeSettingsIcon && nativeIcon !== nativeProfileIcon) return
        val rows = if (nativeIcon === nativeSettingsIcon) {
            listOf(Triple(DrawerTabOpener::getPikoSettingsTitle, icon, onClick))
        } else shortcuts
        for ((getTitle, rowIcon, rowClick) in rows) {
            val rowTitle = getTitle() ?: continue
            val rowArgs = args.copyOf()
            rowArgs[titleIndex] = rowTitle
            rowArgs[iconIndex] = rowIcon
            rowArgs[clickIndex] = rowClick
            method.invoke(null, *rowArgs)
        }
    }

    val menuRow = DrawerMenuRow.method
    DrawerMenu.method.hookMethod(scopedHook(menuRow) {
        after { addDrawerRows(menuRow, it.args, titleIndex = 0, iconIndex = 1, clickIndex = 2) }
    })
    val footerRow = DrawerFooterRow.method
    DrawerFooter.method.hookMethod(scopedHook(footerRow) {
        after { addDrawerRows(footerRow, it.args, titleIndex = 3, iconIndex = 0, clickIndex = 2) }
    })
}
