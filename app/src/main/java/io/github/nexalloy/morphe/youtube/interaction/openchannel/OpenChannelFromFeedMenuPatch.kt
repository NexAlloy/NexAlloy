/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/7262
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.interaction.openchannel

import app.morphe.extension.youtube.patches.OpenChannelFromFeedMenuPatch
import io.github.nexalloy.morphe.setExtensionIsPatchIncluded
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.youtube.layout.flyout.flyoutPatch
import io.github.nexalloy.morphe.youtube.misc.commandrouter.commandRouterHookPatch
import io.github.nexalloy.morphe.youtube.misc.settings.PreferenceScreen
import io.github.nexalloy.patch

val openChannelFromFeedMenuPatch = patch(
    name = "Open channel from feed menu",
    description = "Adds an Open channel item to the menu of a video in the feed.",
) {
    dependsOn(
        flyoutPatch,
        // Opens the page of the channel.
        commandRouterHookPatch,
    )

    PreferenceScreen.FEED_VIDEO_MENU.addPreferences(
        SwitchPreference("morphe_feed_menu_open_channel", summary = true)
    )

    setExtensionIsPatchIncluded(OpenChannelFromFeedMenuPatch::class.java)
}
