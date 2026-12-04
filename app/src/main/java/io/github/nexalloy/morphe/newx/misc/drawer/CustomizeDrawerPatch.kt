/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.misc.drawer

import android.content.Context
import app.morphe.extension.crimera.settings.SettingsRegistry
import app.morphe.extension.newx.misc.DrawerCatalog
import app.morphe.extension.newx.misc.DrawerItemFilter
import app.morphe.extension.newx.settings.PikoSettingsIcon
import io.github.nexalloy.morphe.newx.settings.DrawerFooterRow
import io.github.nexalloy.morphe.newx.settings.DrawerMenuRow
import io.github.nexalloy.morphe.newx.settings.newXToggle
import io.github.nexalloy.patch

private const val NAVIGATION = "newx.navigation"
private const val HIDDEN_ITEMS = "newx.content.hidden_drawer_items"

internal val CustomizeDrawer = patch(
    name = "NewX: Customize drawer items",
    description = "Lets you hide selected items from the NewX navigation drawer, and optionally add Messages and Grok shortcuts.",
) {
    for ((row, title) in listOf(DrawerMenuRow to 0, DrawerFooterRow to 3, DrawerAccountRow to 0, DrawerGroupRow to 1)) {
        row.hookMethod {
            before {
                val hidden = SettingsRegistry.getStringSetOrDefault(HIDDEN_ITEMS)
                if (DrawerItemFilter.shouldHide(it.args[title] as? String, hidden)) it.result = null
            }
        }
    }
    DrawerThemeToggle.hookMethod {
        before {
            if (DrawerItemFilter.shouldHideId("THEME_TOGGLE", SettingsRegistry.getStringSetOrDefault(HIDDEN_ITEMS))) {
                it.result = null
            }
        }
    }
}

internal fun registerDrawerSettings(context: Context) {
    SettingsRegistry.registerCategory(
        NAVIGATION, "piko_newx_category_navigation_title", "piko_newx_category_navigation_summary",
        "ic_vector_menu", 500,
    )
    SettingsRegistry.registerCustomScreen(
        NAVIGATION, "newx.drawer.editor", "piko_newx_drawer_editor_title", "piko_newx_drawer_editor_summary",
        "ic_vector_menu", 90,
    )
    SettingsRegistry.configureCustomScreen(
        "newx.drawer.editor", "Lapp/morphe/extension/newx/misc/DrawerEditorFragment;",
    )
    newXToggle(
        NAVIGATION, "newx.navigation.show_piko_settings_in_drawer", "piko_newx_show_piko_settings_in_drawer",
        100, true, visible = false,
    )
    DrawerCatalog.registerItem("DRAWER_SHORTCUT_PIKO", PikoSettingsIcon.getDrawableId())
    registerDrawerShortcuts(context)
    SettingsRegistry.registerMultiChoice(
        NAVIGATION, HIDDEN_ITEMS, "piko_newx_drawer_title", "piko_newx_drawer_summary", 200, false,
    )
    SettingsRegistry.configureMultiChoice(HIDDEN_ITEMS, false)
    for ((id, title) in listOf("GROK" to "piko_newx_drawer_grok", "THEME_TOGGLE" to "piko_newx_drawer_theme_toggle")) {
        SettingsRegistry.registerChoiceOption(HIDDEN_ITEMS, id, title, false)
        DrawerCatalog.registerItem(id, 0)
    }
    val resources = context.resources
    for ((name, icon) in drawerResources) {
        val titleId = resources.getIdentifier(name, "string", context.packageName)
        if (titleId == 0) continue
        val id = "RESOURCE_NAME_$name"
        SettingsRegistry.registerChoiceOptionResource(HIDDEN_ITEMS, id, titleId, false)
        val drawableId = if (icon == null) 0 else resources.getIdentifier(icon, "drawable", context.packageName)
        DrawerCatalog.registerItem(id, drawableId)
    }
}

// Stable resource names from the NewX item-model drawer.
private val drawerResources = listOf(
    "accounts_title" to "ic_vector_accounts_stroke",
    "subscriptions_drawer_menu_group_analytics" to "ic_vector_bar_chart",
    "drawer_history_title" to "ic_vector_bookmark_stroke",
    "bookmarks_title" to "ic_vector_bookmark_stroke",
    "quick_promote_boost_button_text" to "ic_vector_star_rising_stroke",
    "drawer_calls_title" to "ic_vector_phone_stroke",
    "drawer_communities_title" to "ic_vector_communities_stroke",
    "birdwatch_pivot_header_title" to "ic_vector_people_crowd_stroke",
    "creator_studio_drawer_menu_title" to "ic_vector_rocket_stroke",
    "drawer_debug_menu_title" to "ic_vector_bug_stroke",
    "drawer_feedback_and_issues" to "ic_vector_feedback_stroke",
    "follow_requests_title" to "ic_vector_follow_arrow_left_stroke",
    "drawer_open_grok" to "ic_vector_grok_icon",
    "drawer_get_grok" to "ic_vector_grok_icon",
    "drawer_grok_bot_automate_work" to "ic_vector_ai_agent",
    "drawer_grok_bot_try_ai_teammate" to "ic_vector_ai_agent",
    "drawer_grok_bot_try_grok_bot" to "ic_vector_ai_agent",
    "drawer_grok_bot_hire_a_bot" to "ic_vector_ai_agent",
    "drawer_grok_bot_create_a_bot" to "ic_vector_ai_agent",
    "help_center" to "ic_vector_help_circle",
    "drawer_imprint_title" to null,
    "drawer_lists" to "ic_vector_lists_stroke",
    "drawer_media_transparency_title" to null,
    "monetization_drawer_menu_title" to "ic_vector_money_stroke",
    "drawer_money_title" to "ic_vector_payments_stroke",
    "drawer_offline_hub" to "ic_vector_incoming_stroke",
    "offline_videos_title" to "ic_vector_incoming_stroke",
    "settings_subscription_premium_plus_title" to "ic_vector_verified_stroke",
    "drawer_subscription_title" to "ic_vector_verified_stroke",
    "settings_subscription_title" to "ic_vector_verified_stroke",
    "drawer_profile_title" to "ic_vector_person_stroke",
    "drawer_settings_title" to "ic_vector_settings_stroke",
    "spaces_tab_name" to "ic_vector_spaces_stroke",
    "drawer_sports_title" to "ic_vector_topic_sports",
    "drawer_under_review_label" to null,
)
