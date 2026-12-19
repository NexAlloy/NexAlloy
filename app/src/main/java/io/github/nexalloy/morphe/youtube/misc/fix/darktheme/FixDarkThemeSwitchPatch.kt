/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.misc.fix.darktheme

import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_24_or_greater
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook

internal val fixDarkThemeSwitchPatch = patch(
    description = "Fixes dark theme setting does nothing on Android 9 and lower."
) {
    dependsOn(VersionCheck)

    if (is_21_24_or_greater) return@patch

    // Android 9 and lower has a dark theme switch in the General settings instead of
    // the appearance list. If the server enables it (usually after the first restart),
    // the theme of the switch is cached and then always read from the cache,
    // but the switch saves only to the theme settings and never updates the cache.
    // Turning the switch on or off then does nothing.
    // The theme is always read from the theme settings, as if the server does not enable it.
    ::darkThemeCacheChecks.dexMethodList.forEach { check ->
        DarkThemeSwitchThemeFingerprint.hookMethod(scopedHook(check.toMethod()) {
            after {
                if (!it.hasThrowable() && (it.args[0] == 0x10011d9e || it.args[0] == 0x40011d9e)) {
                    it.result = false
                }
            }
        })
    }
}
