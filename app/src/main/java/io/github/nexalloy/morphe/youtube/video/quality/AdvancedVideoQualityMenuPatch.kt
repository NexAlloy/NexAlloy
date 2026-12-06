package io.github.nexalloy.morphe.youtube.video.quality

import android.app.Activity
import android.view.View
import android.view.Window
import app.morphe.extension.youtube.patches.components.AdvancedVideoQualityMenuFilter
import app.morphe.extension.youtube.patches.playback.quality.AdvancedVideoQualityMenuPatch
import app.morphe.extension.youtube.patches.playback.quality.AdvancedVideoQualityMenuPatch.QualityMenu
import io.github.nexalloy.morphe.shared.misc.litho.filter.addLithoFilter
import io.github.nexalloy.morphe.shared.misc.proto.hookElement
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.youtube.misc.commandrouter.commandRouterHookPatch
import io.github.nexalloy.morphe.youtube.misc.litho.filter.LithoFilter
import io.github.nexalloy.morphe.youtube.misc.playertype.PlayerTypeHook
import io.github.nexalloy.morphe.youtube.misc.proto.elementProtoParserHookPatch
import io.github.nexalloy.morphe.youtube.misc.recyclerviewtree.addRecyclerViewTreeHook
import io.github.nexalloy.morphe.youtube.misc.recyclerviewtree.recyclerViewTreeHook
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook
import java.lang.ref.WeakReference
import java.util.WeakHashMap

private const val QUALITY_LIST_WITH_CURRENT_QUALITY_STYLE = 3

val AdvancedVideoQualityMenu = patch {
    dependsOn(
        LithoFilter,
        recyclerViewTreeHook,
        elementProtoParserHookPatch,
        commandRouterHookPatch,
        PlayerTypeHook,
    )

    settingsMenuVideoQualityGroup.add(
        SwitchPreference("morphe_advanced_video_quality_menu", summary = true)
    )

    // Each player has its own menu, so use the menu that was tapped if it has qualities.
    val showQualityMenu = ShortsQualityMenuFingerprint.method
    val qualitiesAvailable = ::qualityMenuAvailableField.field
    val menus = WeakHashMap<Any, QualityMenu>()
    QualityMenuConstructorFingerprint.hookMethod {
        after {
            val activity = it.args[0] as Activity
            val reference = WeakReference(it.thisObject)
            val menu = object : QualityMenu {
                override fun patch_isAvailable(): Boolean =
                    reference.get()?.let(qualitiesAvailable::getBoolean) ?: false

                override fun patch_openAdvancedQualityMenu() {
                    reference.get()?.let { menu -> showQualityMenu(menu, true) }
                }
            }
            menus[it.thisObject] = menu
            AdvancedVideoQualityMenuPatch.setQualityMenu(menu, activity)
        }
    }

    ShortsQualityMenuFingerprint.hookMethod {
        before {
            val menu = menus[it.thisObject]
            if (menu != null && AdvancedVideoQualityMenuPatch.openAvailableQualityMenu(menu)) {
                it.result = null
            } else {
                it.args[0] = AdvancedVideoQualityMenuPatch.openAdvancedQualityMenu(it.args[0] as Boolean)
            }
        }
    }

    // The quick quality menu opens its list of the qualities, which it builds from the qualities of the video.
    addRecyclerViewTreeHook(AdvancedVideoQualityMenuPatch::onFlyoutMenuCreate)
    addLithoFilter(AdvancedVideoQualityMenuFilter())

    // The quality item of Shorts shows the quick quality menu of the player menu of regular videos.
    hookElement(AdvancedVideoQualityMenuPatch::setShortsQuickQualityMenu)

    val fragmentField = ::qualityListFragmentField.field
    val styleField = ::qualityListStyleField.field
    val rendererField = ::qualityListRendererField.field
    val currentQualityRenderer = ::currentQualityListRendererConstructor.constructor
    val defaultRenderer = ::defaultQualityListRendererConstructor.constructor
    QualityListStyleFingerprint.hookMethod {
        after {
            if (it.hasThrowable()) return@after
            val fragment = fragmentField.get(it.thisObject) ?: return@after
            val style = AdvancedVideoQualityMenuPatch.getQualityListStyle(styleField.getInt(fragment))
            val renderer = if (style == QUALITY_LIST_WITH_CURRENT_QUALITY_STYLE) {
                currentQualityRenderer
            } else {
                defaultRenderer
            }
            // NexAlloy swaps the renderer after the host stores its style.
            if (!renderer.declaringClass.isInstance(rendererField.get(fragment))) {
                rendererField.set(fragment, renderer.newInstance(fragment))
            }
        }
    }

    // The list of the qualities has the drag handle of the other sheets.
    QualityListMenuViewFingerprint.hookMethod {
        after { (it.result as? View)?.let(AdvancedVideoQualityMenuPatch::addDragHandle) }
    }

    // On wide screens the list of the qualities is as wide as the other sheets of the player.
    val qualityListMenu = QualityListMenuFingerprint.declaredClass
    SheetWindowLayoutFingerprint.hookMethod(scopedHook(
        Window::class.java.getMethod("setLayout", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
    ) {
        before {
            if (qualityListMenu.isInstance(outerParam.thisObject)) {
                it.args[0] = AdvancedVideoQualityMenuPatch.getQualityListMenuWidth(it.thisObject as Window, it.args[0] as Int)
            }
        }
    })
}
