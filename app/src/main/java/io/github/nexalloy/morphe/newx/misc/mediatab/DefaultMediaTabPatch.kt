/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.misc.mediatab

import app.morphe.extension.crimera.settings.SettingsRegistry
import app.morphe.extension.newx.misc.MediaTabResolver
import app.morphe.extension.newx.misc.ProfilePhotosGallery
import io.github.nexalloy.hookMethod
import io.github.nexalloy.morphe.newx.settings.newXToggle
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook

private const val CATEGORY = "newx.post_actions_media"
private const val MEDIA_TAB_DEFAULT = "newx.post_actions_media.media_tab_default"
private const val MEDIA_TAB_FEATURE = "x_lite_profile_photos_videos_tabs_enabled"

internal fun registerProfileMediaSettings(galleryEnabled: Boolean) {
    SettingsRegistry.registerCategory(
        CATEGORY, "piko_newx_category_post_actions_media_title", "piko_newx_category_post_actions_media_summary",
        "ic_vector_post_with_media", 400,
    )
    SettingsRegistry.registerSingleChoice(
        CATEGORY, MEDIA_TAB_DEFAULT, "piko_newx_media_tab_default_title", "piko_newx_media_tab_default_summary", 100,
    )
    SettingsRegistry.configureSingleChoice(MEDIA_TAB_DEFAULT, "Photos", false)
    SettingsRegistry.registerChoiceOption(MEDIA_TAB_DEFAULT, "Photos", "piko_newx_media_tab_photos", false)
    SettingsRegistry.registerChoiceOption(MEDIA_TAB_DEFAULT, "Videos", "piko_newx_media_tab_videos", false)
    if (galleryEnabled) {
        newXToggle(CATEGORY, ProfilePhotosGallery.SETTING_ID, "piko_newx_gallery_profile_photos", 105, true)
    }
}

internal val DefaultMediaTab = patch(
    name = "NewX: Set default media tab",
    description = "Lets you choose the default sub-tab (Photos or Videos) for the NewX profile media tab.",
) {
    val pendingTab = ::PendingProfileTab.field
    val constructor = ::CombinedProfileTimelineConstructor.constructor
    constructor.hookMethod(scopedHook(::InitialSubTabFlowFactory.method) {
        before { it.args[0] = MediaTabResolver.getEnumDefault(it.args[0]) }
    })
    constructor.hookMethod {
        after { param ->
            if (param.hasThrowable()) return@after
            val pending = pendingTab.get(param.thisObject)
            val selected = MediaTabResolver.getEnumDefault(pending)
            if (selected !== pending) pendingTab.set(param.thisObject, selected)
        }
    }
    // The server-backed read and local peek both consult this feature switch.
    for (accessor in listOf(ProfileFeatureSwitch.method, ProfileFeatureSwitchPeek.method)) {
        accessor.hookMethod {
            after { if (!it.hasThrowable() && it.args[0] == MEDIA_TAB_FEATURE) it.result = true }
        }
    }
}
