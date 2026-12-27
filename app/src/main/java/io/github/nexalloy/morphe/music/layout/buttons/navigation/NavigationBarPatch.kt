/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/4542
 *
 * Original hard forked code:
 * https://github.com/ReVanced/revanced-patches/commit/724e6d61b2ecd868c1a9a37d465a688e83a74799
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 */

package io.github.nexalloy.morphe.music.layout.buttons.navigation

import android.view.Menu
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import app.morphe.extension.music.patches.NavigationBarPatch
import app.morphe.extension.music.settings.Settings
import app.morphe.extension.music.settings.preference.NavigationButtonsOrderPreference
import app.morphe.extension.shared.Logger
import app.morphe.extension.shared.ResourceUtils
import app.morphe.extension.shared.innertube.GuideResponseOuterClass.ButtonRenderer
import io.github.nexalloy.callMethod
import io.github.nexalloy.createProxy
import io.github.nexalloy.hookMethod
import io.github.nexalloy.morphe.music.layout.subscriptions.subscriptionsFeedPatch
import io.github.nexalloy.morphe.music.misc.playservice.is_9_30_or_greater
import io.github.nexalloy.morphe.music.misc.playservice.is_9_38_or_greater
import io.github.nexalloy.morphe.music.misc.playservice.is_9_50_or_greater
import io.github.nexalloy.morphe.music.misc.playservice.versionCheckPatch
import io.github.nexalloy.morphe.music.misc.settings.PreferenceScreen
import io.github.nexalloy.morphe.music.misc.toolbar.MusicActivityOnCreateOptionsMenuFingerprint
import io.github.nexalloy.morphe.music.misc.toolbar.ToolbarServerButtonsFingerprint
import io.github.nexalloy.morphe.resourceMappings
import io.github.nexalloy.morphe.shared.misc.proto.parseWithRegistry
import io.github.nexalloy.morphe.shared.misc.settings.preference.NonInteractivePreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceCategory
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceScreenPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceScreenPreference.Sorting
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.settingsButtonPreference
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook
import java.lang.reflect.Modifier

val navigationBarPatch = patch(
    name = "Navigation bar",
    description = "Adds options to hide and change the bottom navigation bar (such as the Upgrade button) "
            + "and the upper navigation toolbar."
) {
    dependsOn(versionCheckPatch, subscriptionsFeedPatch)

    PreferenceScreen.NAVIGATION.addPreferences(
        PreferenceScreenPreference(
            key = "morphe_navigation_bar_screen",
            sorting = Sorting.UNSORTED,
            preferences = setOf(
                PreferenceCategory(
                    key = "morphe_music_navigation_bar_buttons_category",
                    titleKey = "morphe_buttons_category_title",
                    sorting = Sorting.UNSORTED,
                    preferences = setOf(
                        SwitchPreference("morphe_music_hide_navigation_bar_home_button"),
                        SwitchPreference("morphe_music_hide_navigation_bar_samples_button"),
                        SwitchPreference("morphe_music_hide_navigation_bar_explore_button"),
                        SwitchPreference("morphe_music_hide_navigation_bar_library_button"),
                        SwitchPreference("morphe_music_hide_navigation_bar_upgrade_button"),
                        SwitchPreference("morphe_music_restore_navigation_bar_samples_tab", summary = true),
                        SwitchPreference("morphe_music_show_navigation_bar_subscriptions_button", summary = true),
                        SwitchPreference("morphe_music_show_navigation_bar_downloads_button"),
                        settingsButtonPreference("morphe_music_navigation_bar_settings_button"),
                        NonInteractivePreference(
                            "morphe_music_navigation_buttons_order",
                            titleKey = "morphe_navigation_buttons_order_title",
                            summaryKey = "morphe_navigation_buttons_order_summary",
                            tag = NavigationButtonsOrderPreference::class.java,
                            selectable = true
                        )
                    )
                ),
                PreferenceCategory(
                    key = "morphe_music_navigation_bar_appearance_category",
                    titleKey = "morphe_appearance_title",
                    sorting = Sorting.UNSORTED,
                    preferences = setOf(
                        SwitchPreference("morphe_music_hide_navigation_bar", titleKey = "morphe_hide_navigation_bar_title"),
                        SwitchPreference("morphe_music_hide_navigation_bar_labels", titleKey = "morphe_hide_navigation_button_labels_title")
                    )
                ),
                // TODO: Port the glass navigation bar and its selection indicator hook.
                // PreferenceCategory(
                //     key = "morphe_music_navigation_bar_glass_category",
                //     titleKey = "morphe_glass_category_title",
                //     sorting = Sorting.UNSORTED,
                //     preferences = setOf(
                //         SwitchPreference("morphe_music_navigation_bar_glass", titleKey = "morphe_navigation_bar_glass_title", summary = true),
                //         // Height, width, button spacing, opacity and rim brightness, with a preview.
                //         NonInteractivePreference(
                //             key = "morphe_music_navigation_bar_glass_height",
                //             titleKey = "morphe_music_navigation_bar_glass_size_title",
                //             summaryKey = "morphe_music_navigation_bar_glass_size_summary",
                //             tag = MusicGlassNavigationBarPreference::class.java,
                //             selectable = true
                //         ),
                //         SwitchPreference("morphe_music_navigation_bar_glass_full_width", summary = true),
                //         SwitchPreference("morphe_music_navigation_bar_glass_round", summary = true),
                //         seekBarPreference("morphe_music_navigation_bar_glass_blur"),
                //         SwitchPreference("morphe_music_navigation_bar_glass_light", summary = true),
                //         SwitchPreference("morphe_music_navigation_bar_glass_album_tint", summary = true),
                //         SwitchPreference("morphe_music_navigation_bar_glass_hide_indicator", summary = true)
                //     )
                // )
            )
        )
    )

    PreferenceScreen.NAVIGATION.addPreferences(
        SwitchPreference("morphe_music_back_opens_home", summary = true)
    )

    // TODO: Port the glass miniplayer with its album color and playback state hooks.
    // PreferenceScreen.MINIPLAYER_GLASS.addPreferences(
    //     SwitchPreference("morphe_music_miniplayer_glass", summary = true),
    //     SwitchPreference("morphe_music_miniplayer_glass_merge_navigation_bar", summary = true),
    //     SwitchPreference("morphe_music_miniplayer_glass_normal_in_panels", summary = true),
    //     // Corner radius, artwork padding, rim brightness and opacity, with a preview.
    //     NonInteractivePreference(
    //         key = "morphe_music_miniplayer_glass_corner_radius",
    //         titleKey = "morphe_music_miniplayer_glass_style_title",
    //         summaryKey = "morphe_music_miniplayer_glass_style_summary",
    //         tag = app.morphe.extension.music.settings.preference.MusicGlassMiniplayerPreference::class.java,
    //         selectable = true
    //     ),
    //     seekBarPreference(
    //         "morphe_music_miniplayer_glass_blur",
    //         titleKey = "morphe_music_navigation_bar_glass_blur_title"
    //     ),
    //     SwitchPreference(
    //         "morphe_music_miniplayer_glass_light",
    //         titleKey = "morphe_music_navigation_bar_glass_light_title",
    //         summary = true
    //     ),
    //     SwitchPreference(
    //         "morphe_music_miniplayer_glass_album_tint",
    //         titleKey = "morphe_music_navigation_bar_glass_album_tint_title",
    //         summary = true
    //     ),
    //     SwitchPreference("morphe_music_miniplayer_glass_spinning_artwork", summary = true),
    //     SwitchPreference("morphe_music_miniplayer_glass_hide_progress_bar", summary = true),
    // )

    // The time bars of the player and of the miniplayer share an obfuscated class. The time bar
    // of the miniplayer has no id, so the class is marked for the glass miniplayer to find it.
    // TODO: Resolve the shared time bar at runtime instead of adding the marker interface.

    // Set navigation enum and hide navigation buttons.
    val iconTypeLookup = ::navigationEnumMethod.method
    TabLayoutTextFingerprint.hookMethod(scopedHook(iconTypeLookup) {
        after { if (!it.hasThrowable()) NavigationBarPatch.setLastAppNavigationEnum(it.result as Enum<*>?) }
    })

    val tabView = ::navigationTabViewField.field
    val labelId = ResourceUtils.getIdIdentifier("text1")
    // The module also defines R.id.icon. Only the host ID identifies the tab icon.
    val iconId = resourceMappings["id", "icon"]
    TabLayoutTextFingerprint.hookMethod(scopedHook(::navigationAddTabMethod.method) {
        after {
            if (it.hasThrowable()) return@after
            val view = tabView.get(it.args[0]) as? View ?: return@after
            // Ensure the first ImageView has 'layout_weight' to stay properly sized
            // when the TextView is hidden.
            val tabIcon = view.findViewById<ImageView>(iconId)
            tabIcon?.let { icon ->
                val params = icon.layoutParams as? LinearLayout.LayoutParams ?: return@let
                if (params.weight == 0f) {
                    params.weight = 0.5f
                    icon.layoutParams = params
                }
            }

            // Hide navigation labels.
            view.findViewById<TextView>(labelId)?.let(NavigationBarPatch::hideNavigationLabel)

            // Hide navigation buttons.
            NavigationBarPatch.hideNavigationButton(view)
            NavigationBarPatch.setNavigationSettingsButton(view)
            tabIcon?.let(NavigationBarPatch::setNavigationSubscriptionsButton)
            tabIcon?.let(NavigationBarPatch::setNavigationDownloadsButton)
            // TODO: Register the tab with the glass navigation bar.
        }
    })

    // Region for the Samples, Subscriptions, Downloads and Settings buttons in the navigation bar.
    // The buttons are created with the factory of the buttons shown before the guide response is loaded.
    val factory = ::navigationButtonFactory.method
    check(factory.parameterTypes[2] == iconTypeLookup.returnType)
    // 9.50+ the factory is a private instance method. Reflection can call it directly.
    val staticFactory = Modifier.isStatic(factory.modifiers)
    val ownerField = ::navigationButtonOwnerField.field
    val buttonList = ::navigationButtonModelListField.field

    // The endpoint of the Samples button is an extension of its command, which is kept only with the registry.
    val parse = parseWithRegistry()

    // NexAlloy: the renderer copies this list into the navigation bar before creating the tabs.
    // Restore the model afterwards so rendering it again cannot append duplicate buttons.
    NavigationButtonsListFingerprint.hookMethod {
        before {
            val model = it.args[0] ?: return@before
            val buttons = buttonList.get(model) as List<*>?
            val owner = if (staticFactory) null else ownerField.get(it.thisObject)
            // The fields of the enum constants are obfuscated, so the icon type is found by its value.
            val sorted = NavigationBarPatch.addNavigationButtons({ browseId, label, iconType ->
                factory(owner, browseId, label, iconTypeLookup(null, iconType))
            }, buttons.orEmpty(), parse)
            it.setObjectExtra("navigationButtons", model to buttons)
            buttonList.set(model, sorted)
        }
        after {
            val saved = it.getObjectExtra("navigationButtons") as? Pair<*, *> ?: return@after
            buttonList.set(saved.first, saved.second)
        }
    }

    // The glass navigation bar and miniplayer use the floating miniplayer of the app.
    // TODO: Override the floating miniplayer flag on 9.39+ when porting the glass views.

    if (Settings.SHOW_NAVIGATION_BAR_DOWNLOADS_BUTTON.get()) {
        // The app opens the Downloads page in the Library tab, and shows the Library button as selected.
        // With the Downloads button the page has its own tab.
        if (is_9_30_or_greater) {
            // The method returns after the first check if the page is not part of the library.
            LibraryTabPageFingerprint.hookMethod {
                before {
                    if (NavigationBarPatch.isDownloadsButtonPage(it.args[0] as String?)) it.result = false
                }
            }
        } else {
            // 9.15 inlines both checks on the same set. Only intercept that instance while opening a page.
            val pages = checkNotNull(::legacyLibraryPages.field.get(null))
            val contains = pages.javaClass.getMethod("contains", Any::class.java)
            LibraryTabPageLegacyFingerprint.hookMethod(scopedHook(contains) {
                before {
                    if (it.thisObject === pages && NavigationBarPatch.isDownloadsButtonPage(it.args[0] as? String)) {
                        it.result = false
                    }
                }
            })
        }

        // The chips of the Downloads page show other pages of the library in the same tab,
        // so the Downloads button always opens its page and not the last page of the tab.
        val activeTab = ::activeTabId.field
        OpenTabFingerprint.hookMethod {
            before {
                val id = it.args[0] as String
                // Bypass the reselect branch without hooking String.equals. The host writes the new ID
                // between looking up the outgoing page and looking up the incoming one.
                if (NavigationBarPatch.isDownloadsButtonPage(id) && activeTab.get(it.thisObject) == id) {
                    it.setObjectExtra("reselectDownloads", true)
                    activeTab.set(it.thisObject, null)
                }
            }
        }
        OpenTabFingerprint.hookMethod(scopedHook(::findTabPage.method) {
            before {
                if (outerParam.getObjectExtra("outgoingPage") == null) {
                    outerParam.setObjectExtra("outgoingPage", it)
                    if (outerParam.getObjectExtra("reselectDownloads") == true) {
                        it.args[0] = outerParam.args[0]
                        activeTab.set(outerParam.thisObject, outerParam.args[0])
                    }
                }
            }
            after {
                if (it.hasThrowable() || outerParam.getObjectExtra("outgoingPage") === it) return@after
                val id = outerParam.args[0] as String
                if (it.args[0] != id) return@after
                if (NavigationBarPatch.isDownloadsButtonPage(id)) it.result = null
                if (it.result == null) NavigationBarPatch.openPageOfTab(id)
            }
        })

        // The Library button opens the page of the library that was used last, also after a restart.
        // If that is the Downloads page then open the library, the same as the app does for the old liked page.
        OpenPageFingerprint.hookMethod {
            before { it.args[0] = NavigationBarPatch.openLibraryPage(it.args[0], parse) }
        }
    }

    // The host matches the first tab whose pivot ID prefixes the page ID.
    // Restore the custom icon after the host updates its views, including ImageView subclasses.
    NavigationButtonIconsFingerprint.hookMethod {
        after {
            if (it.hasThrowable()) return@after
            val page = it.args[0] as? String ?: return@after
            val selected = NavigationBarPatch.navigationButtons.firstOrNull { page.startsWith(it) } ?: return@after
            NavigationBarPatch.setSelectedButton(selected, selected)
            NavigationBarPatch.updateNavigationIcons(selected)
            // TODO: Pass the selected state and the icon view to the glass navigation bar.
        }
    }

    // Back opens the Home tab, and closes the app from there if it is used again.
    val update = UpdateBackCallbackFingerprint.method
    update.hookMethod(scopedHook(::setBackCallbackEnabled.method) {
        before {
            val callback = outerParam.thisObject.createProxy { peer ->
                NavigationBarPatch.BackCallback { peer.get()?.let { update.invoke(it) } }
            }
            it.args[0] = NavigationBarPatch.isBackCallbackEnabled(callback, it.args[0] as Boolean)
        }
    })
    BackCallbackFingerprint.hookMethod {
        before { if (NavigationBarPatch.onBack()) it.result = null }
    }

    //
    // Toolbar
    //

    val toolbarPreferences = setOf(
        SwitchPreference("morphe_music_hide_activity_button"),
        SwitchPreference("morphe_music_hide_ask_music_button"),
        SwitchPreference("morphe_music_hide_cast_button", titleKey = "morphe_hide_cast_button_title"),
        SwitchPreference("morphe_music_hide_history_button"),
        SwitchPreference(
            "morphe_music_hide_samples_button",
            titleKey = "morphe_music_hide_navigation_bar_samples_button_title"
        ),
        SwitchPreference("morphe_music_hide_search_button", titleKey = "morphe_hide_search_button_title"),
        SwitchPreference("morphe_music_hide_sound_search_button"),
        SwitchPreference("morphe_music_hide_voice_search_button"),
        settingsButtonPreference("morphe_music_toolbar_settings_button"),
        SwitchPreference(
            "morphe_music_show_toolbar_settings_button_type",
            titleKey = "morphe_show_settings_button_type_title",
            summaryKey = "morphe_music_show_navigation_bar_settings_button_type_summary"
        )
    )

    PreferenceScreen.NAVIGATION.addPreferences(
        PreferenceScreenPreference(
            key = "morphe_toolbar_screen",
            sorting = Sorting.UNSORTED,
            preferences = toolbarPreferences
        )
    )

    // Settings button in the top bar.
    // NexAlloy: the extension adds the item at runtime after the app sets its icons,
    // and again when a page replaces the menu with buttons from the server.
    listOf(MusicActivityOnCreateOptionsMenuFingerprint, ToolbarServerButtonsFingerprint).forEach { menuBuilder ->
        menuBuilder.hookMethod {
            after {
                if (!it.hasThrowable()) NavigationBarPatch.showToolbarSettingsButton(it.args[0] as Menu)
            }
        }
    }

    // Region for hide history button in the top bar.
    val historyId = ResourceUtils.getIdIdentifier("history_menu_item")
    listOf(HistoryMenuItemFingerprint, HistoryMenuItemOfflineTabFingerprint).forEach { fingerprint ->
        fingerprint.hookMethod {
            after {
                if (!it.hasThrowable() && !NavigationBarPatch.hideHistoryButton(true)) {
                    (it.args[0] as Menu).findItem(historyId)?.isVisible = false
                }
            }
        }
    }

    // Region for hide cast and search buttons in the top bar.
    // 9.50+ the player overlay chip was removed.
    if (!is_9_50_or_greater) {
        val chipId = ResourceUtils.getIdIdentifier("player_overlay_chip")
        PlayerOverlayChipFingerprint.hookMethod {
            after {
                (it.result as? View)?.findViewById<View>(chipId)?.let(NavigationBarPatch::hideCastButton)
            }
        }
    }
    SearchActionViewFingerprint.hookMethod {
        after { (it.result as? View)?.let(NavigationBarPatch::hideSearchButton) }
    }

    // Region for hide activity button in the top bar.
    // Every top bar button of a page is built by this one method, for example the search button
    // on an artist page. Only the activity button is created with a notification count
    // key (an Optional field of the class), so that tells it apart from the others.
    val imageId = ResourceUtils.getIdIdentifier("top_bar_menu_item_image_view")
    val notificationKey = ::topBarNotificationCountKey.field
    val isPresent = notificationKey.type.getMethod("isPresent")
    val rendererField = ::topBarButtonRenderer.field
    TopBarMenuItemImageViewFingerprint.hookMethod {
        after {
            val view = (it.result as? View)?.findViewById<View>(imageId) ?: return@after
            val key = notificationKey.get(it.thisObject)
            if (key != null && isPresent.invoke(key) == true) NavigationBarPatch.hideActivityButton(view)

            if (Settings.HIDE_ASK_MUSIC_BUTTON.get() || Settings.HIDE_SAMPLES_BUTTON.get()) {
                val renderer = rendererField.get(it.thisObject) ?: return@after
                try {
                    // The host and the module load different copies of MessageLite.
                    val bytes = renderer.callMethod("toByteArray") as ByteArray
                    NavigationBarPatch.hideTopBarButton(view, ButtonRenderer.parseFrom(bytes))
                } catch (e: Exception) {
                    Logger.printException({ "hideTopBarButton failure" }, e)
                }
            }
        }
    }

    // Region for hide voice search and sound search buttons in the search bar.
    val soundId = ResourceUtils.getIdIdentifier("sound_search")
    val voiceId = ResourceUtils.getIdIdentifier("voice_search")
    ::searchVoiceButtonMethods.dexMethodList.forEach { method ->
        method.hookMethod {
            after {
                if (it.hasThrowable()) return@after
                val root = (if (method.isConstructor) it.thisObject else it.result) as? View ?: return@after
                root.findViewById<View>(soundId)?.let(NavigationBarPatch::hideSoundSearchButton)
                root.findViewById<View>(voiceId)?.let(NavigationBarPatch::hideVoiceSearchButton)
            }
        }
    }

    // Region for hide cast button in the player.
    ::mediaRouteButtonSetVisibility.hookMethod {
        before { it.args[0] = NavigationBarPatch.hideCastButton(it.args[0] as Int) }
    }

    // Region for hide Ask Music button in the player, miniplayer and fullscreen.
    // All three take the button renderer from one method. Without a renderer
    // the app hides the buttons and the space next to them on its own.
    if (is_9_38_or_greater) {
        ::playerAskMusicButtonRendererMethod.hookMethod {
            after {
                if (!it.hasThrowable()) it.result = NavigationBarPatch.hidePlayerAskMusicButton(it.result)
            }
        }
    }

    // The floating miniplayer, used with the glass navigation bar and miniplayer, gets the same room
    // on its sides as the pages and the capsule. The attribute is only read by the floating miniplayer.
    // TODO: Apply the margins to both the regular and deferred watch layouts on 9.39+.
}
