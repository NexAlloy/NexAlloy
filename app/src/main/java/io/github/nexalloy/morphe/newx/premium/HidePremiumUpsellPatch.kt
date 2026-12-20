/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.premium

import app.morphe.extension.crimera.settings.SettingsRegistry
import io.github.nexalloy.hookMethod
import io.github.nexalloy.patch
import org.luckypray.dexkit.util.DexSignUtil.getTypeSign

internal const val HIDE_PREMIUM_UPSELL = "newx.content.hide_premium_upsell"

internal val RemovePremiumUpsell = patch(
    name = "NewX: Hide premium upsell",
    description = "Hides the premium upsell chip from the NewX home top bar.",
) {
    val target = HomeNavUpsell.method
    // A null home navigation state skips rendering the upsell chip.
    val state = homeNavStateParameterIndex(target.parameterTypes.map(::getTypeSign))
        ?: error("NewX home-nav upsell composable lost its state parameter")
    target.hookMethod {
        before {
            if (SettingsRegistry.getBooleanOrDefault(HIDE_PREMIUM_UPSELL, true)) it.args[state] = null
        }
    }
}
