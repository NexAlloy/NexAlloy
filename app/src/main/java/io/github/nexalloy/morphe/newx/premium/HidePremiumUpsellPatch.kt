/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.premium

import app.morphe.extension.crimera.settings.SettingsRegistry
import io.github.nexalloy.hookMethod
import io.github.nexalloy.patch

internal const val HIDE_PREMIUM_UPSELL = "newx.content.hide_premium_upsell"

internal val RemovePremiumUpsell = patch(
    name = "NewX: Hide premium upsell",
    description = "Hides the premium upsell chip from the NewX home top bar.",
) {
    val target = HomeNavUpsell.method
    val state = target.parameterTypes.indexOfFirst {
        it.name.startsWith("com.x.home.") && !it.name.startsWith("com.x.home.tabbed.")
    }
    check(state >= 0)
    target.hookMethod {
        before {
            if (SettingsRegistry.getBooleanOrDefault(HIDE_PREMIUM_UPSELL, true)) it.args[state] = null
        }
    }
}
