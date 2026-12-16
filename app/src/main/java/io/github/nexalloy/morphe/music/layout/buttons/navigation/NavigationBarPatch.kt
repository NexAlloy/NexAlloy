package io.github.nexalloy.morphe.music.layout.buttons.navigation

import android.view.Menu
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import app.morphe.extension.music.patches.NavigationBarPatch
import app.morphe.extension.music.settings.preference.NavigationButtonsOrderPreference
import app.morphe.extension.shared.ResourceUtils
import io.github.nexalloy.morphe.music.misc.settings.PreferenceScreen
import io.github.nexalloy.morphe.music.misc.toolbar.MusicActivityOnCreateOptionsMenuFingerprint
import io.github.nexalloy.morphe.music.misc.toolbar.ToolbarServerButtonsFingerprint
import io.github.nexalloy.morphe.shared.misc.settings.preference.NonInteractivePreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceScreenPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook
import java.lang.reflect.Modifier

val navigationBarPatch = patch(
    name = "Navigation bar",
    description = "Adds options to hide navigation bar, labels and buttons.",
) {
    PreferenceScreen.NAVIGATION.addPreferences(
        PreferenceScreenPreference(
            key = "morphe_navigation_bar_screen",
            sorting = PreferenceScreenPreference.Sorting.UNSORTED,
            preferences = setOf(
                SwitchPreference("morphe_music_hide_navigation_bar_home_button"),
                SwitchPreference("morphe_music_hide_navigation_bar_samples_button"),
                SwitchPreference("morphe_music_hide_navigation_bar_explore_button"),
                SwitchPreference("morphe_music_hide_navigation_bar_library_button"),
                SwitchPreference("morphe_music_hide_navigation_bar_upgrade_button"),
                SwitchPreference("morphe_music_show_navigation_bar_downloads_button"),
                SwitchPreference("morphe_music_show_navigation_bar_settings_button", titleKey = "morphe_show_settings_button_title"),
                SwitchPreference("morphe_music_show_navigation_bar_settings_button_type", titleKey = "morphe_show_settings_button_type_title", summary = true),
                SwitchPreference("morphe_music_hide_navigation_bar", titleKey = "morphe_hide_navigation_bar_title"),
                NonInteractivePreference(
                    "morphe_music_navigation_buttons_order",
                    titleKey = "morphe_navigation_buttons_order_title",
                    summaryKey = "morphe_navigation_buttons_order_summary",
                    tag = NavigationButtonsOrderPreference::class.java,
                    selectable = true
                ),
                SwitchPreference("morphe_music_hide_navigation_bar_labels", titleKey = "morphe_hide_navigation_button_labels_title"),
                // TODO: Port the glass navigation bar and its selection indicator hook.
                // SwitchPreference("morphe_music_navigation_bar_glass", summary = true),
                // // Height, width, button spacing, opacity and rim brightness, with a preview.
                // NonInteractivePreference(
                // key = "morphe_music_navigation_bar_glass_height",
                // titleKey = "morphe_music_navigation_bar_glass_size_title",
                // summaryKey = "morphe_music_navigation_bar_glass_size_summary",
                // tag = app.morphe.extension.music.settings.preference.MusicGlassNavigationBarPreference::class.java,
                // selectable = true
                // ),
                // SwitchPreference("morphe_music_navigation_bar_glass_full_width", summary = true),
                // SwitchPreference("morphe_music_navigation_bar_glass_round", summary = true),
                // NonInteractivePreference(
                // key = "morphe_music_navigation_bar_glass_blur",
                // tag = app.morphe.extension.shared.settings.preference.SeekBarPreference::class.java
                // ),
                // SwitchPreference("morphe_music_navigation_bar_glass_light", summary = true),
                // SwitchPreference("morphe_music_navigation_bar_glass_album_tint", summary = true),
                // SwitchPreference("morphe_music_navigation_bar_glass_hide_indicator", summary = true),
            )
        )
    )

    // PreferenceScreen.MINIPLAYER.addPreferences(
    // SwitchPreference("morphe_music_miniplayer_glass", summary = true),
    // // Corner radius, artwork padding, rim brightness and opacity, with a preview.
    // NonInteractivePreference(
    // key = "morphe_music_miniplayer_glass_corner_radius",
    // titleKey = "morphe_music_miniplayer_glass_style_title",
    // summaryKey = "morphe_music_miniplayer_glass_style_summary",
    // tag = app.morphe.extension.music.settings.preference.MusicGlassMiniplayerPreference::class.java,
    // selectable = true
    // ),
    // NonInteractivePreference(
    // key = "morphe_music_miniplayer_glass_blur",
    // tag = app.morphe.extension.shared.settings.preference.SeekBarPreference::class.java
    // ),
    // SwitchPreference("morphe_music_miniplayer_glass_light", summary = true),
    // SwitchPreference("morphe_music_miniplayer_glass_album_tint", summary = true),
    // SwitchPreference("morphe_music_miniplayer_glass_spinning_artwork", summary = true),
    // SwitchPreference("morphe_music_miniplayer_glass_hide_progress_bar", summary = true),
    // )

    PreferenceScreen.NAVIGATION.addPreferences(
        PreferenceScreenPreference(
            key = "morphe_toolbar_screen",
            sorting = PreferenceScreenPreference.Sorting.UNSORTED,
            preferences = setOf(
                SwitchPreference(
                    "morphe_music_show_toolbar_settings_button",
                    titleKey = "morphe_show_settings_button_title"
                ),
                SwitchPreference(
                    "morphe_music_show_toolbar_settings_button_type",
                    titleKey = "morphe_show_settings_button_type_title",
                    summaryKey = "morphe_music_show_navigation_bar_settings_button_type_summary"
                )
            )
        )
    )

    // NexAlloy: the extension adds the item at runtime after the app sets its icons,
    // and again when a page replaces the menu with buttons from the server.
    listOf(MusicActivityOnCreateOptionsMenuFingerprint, ToolbarServerButtonsFingerprint).forEach { menuBuilder ->
        menuBuilder.hookMethod {
            after {
                if (!it.hasThrowable()) NavigationBarPatch.showToolbarSettingsButton(it.args[0] as Menu)
            }
        }
    }

    // The buttons are created with the factory of the buttons shown before the guide response is loaded.
    val factory = ::navigationButtonFactory.method
    val iconTypeLookup = ::navigationEnumMethod.method
    check(factory.parameterTypes[2] == iconTypeLookup.returnType)
    val staticFactory = Modifier.isStatic(factory.modifiers)
    val ownerField = ::navigationButtonOwnerField.field
    val buttonList = ::navigationButtonModelListField.field

    // NexAlloy: the renderer copies this list into the navigation bar before creating the tabs.
    // Restore the model afterwards so rendering it again cannot append duplicate buttons.
    NavigationButtonsListFingerprint.hookMethod {
        before {
            val model = it.args[0] ?: return@before
            val buttons = buttonList.get(model) as List<*>?
            val owner = if (staticFactory) null else ownerField.get(it.thisObject)
            val sorted = NavigationBarPatch.addNavigationButtons({ browseId, label, iconType ->
                factory(owner, browseId, label, iconTypeLookup(null, iconType))
            }, buttons.orEmpty())
            it.setObjectExtra("navigationButtons", model to buttons)
            buttonList.set(model, sorted)
        }
        after {
            val saved = it.getObjectExtra("navigationButtons") as? Pair<*, *> ?: return@after
            buttonList.set(saved.first, saved.second)
        }
    }

    TabLayoutTextFingerprint.hookMethod(scopedHook(iconTypeLookup) {
        after { NavigationBarPatch.setLastAppNavigationEnum(it.result as Enum<*>?) }
    })

    val tabView = ::navigationTabViewField.field
    val labelId = ResourceUtils.getIdIdentifier("text1")
    val iconId = ResourceUtils.getIdIdentifier("icon")
    TabLayoutTextFingerprint.hookMethod(scopedHook(::navigationAddTabMethod.method) {
        after {
            val view = tabView.get(it.args[0]) as? View ?: return@after
            view.findViewById<ImageView>(iconId)?.let { icon ->
                val params = icon.layoutParams as LinearLayout.LayoutParams
                if (params.weight == 0f) {
                    params.weight = 0.5f
                    icon.layoutParams = params
                }
            }
            view.findViewById<TextView>(labelId)?.let(NavigationBarPatch::hideNavigationLabel)
            NavigationBarPatch.hideNavigationButton(view)
            NavigationBarPatch.setNavigationSettingsButton(view)
        }
    })
}
