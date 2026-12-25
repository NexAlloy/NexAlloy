/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/5895
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.misc.fix.searchfocus

import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_20_51_or_greater
import io.github.nexalloy.patch

internal val fixSearchFocusPatch = patch(
    description = "Fixes the search bar not focused when the app is opened from the Search shortcut."
) {
    dependsOn(VersionCheck)
    if (!is_20_51_or_greater) return@patch

    // If the server enables it, the toolbar is updated after a delay. When the app starts from
    // the Search shortcut, the delayed update of the toolbar comes after the search bar is focused
    // and takes the focus away, so the keyboard is shown but types nothing (#5874).
    // The updates are not delayed, as if the server does not enable it.
    // NexAlloy: the flag is first read after construction. A delayed channel header update
    // can be discarded when the app finishes starting from a channel link.
    val delayedUpdates = ::toolbarDelayedUpdatesField.field
    ToolbarDelayedUpdatesFingerprint.hookMethod {
        after {
            if (!it.hasThrowable()) delayedUpdates.setBoolean(it.thisObject, false)
        }
    }
}
