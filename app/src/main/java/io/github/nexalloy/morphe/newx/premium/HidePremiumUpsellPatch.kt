/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.premium

import app.morphe.extension.crimera.settings.SettingsRegistry
import io.github.nexalloy.hookMethod
import io.github.nexalloy.morphe.twitter.featureFlag.featureFlagPatch.FeatureFlagHook
import io.github.nexalloy.morphe.twitter.featureFlag.featureFlagPatch.featureFlagOverrides
import io.github.nexalloy.morphe.twitter.timeline.tweetInfoHook.AvailablePostUpsellHook
import io.github.nexalloy.morphe.twitter.timeline.tweetInfoHook.removePremiumUpsellPredicate
import io.github.nexalloy.patch
import org.luckypray.dexkit.util.DexSignUtil.getTypeSign

internal const val HIDE_PREMIUM_UPSELL = "newx.content.hide_premium_upsell"

private val upsellFlags = listOf(
    "subscriptions_enabled",
    "subscriptions_upsells_api_enabled",
    "subscriptions_upsells_premium_home_nav",
    "subscriptions_upsells_get_verified_profile",
    "subscriptions_upsells_get_verified_profile_card",
    "subscriptions_upsells_get_verified_drawer_card_enabled",
    "subscriptions_upsells_profile_card_enabled",
    "subscriptions_upsells_analytics_profile_enabled",
    "subscriptions_upsells_bookmark_folders_enabled",
    "subscriptions_upsells_quick_display_settings",
    "subscriptions_upsells_track_interactions_enabled",
    "subscriptions_upsells_home_nav_migration_enabled",
)

internal val RemovePremiumUpsell = patch(
    name = "NewX: Hide premium upsell",
    description = "Hides the premium upsell chip from the NewX home top bar, profile, drawer, and posts.",
    legacyNames = listOf("Remove premium upsell"),
) {
    // SexAlloy: Attempt flag overrides, post-upsell clearing, and home-bar chip hooking independently and report every failure.
    val isHideEnabled = { SettingsRegistry.getBooleanOrDefault(HIDE_PREMIUM_UPSELL, true) }
    val disableWhenActive: () -> Any? = { if (isHideEnabled()) false else null }
    for (flag in upsellFlags) {
        featureFlagOverrides[flag] = disableWhenActive
    }
    removePremiumUpsellPredicate = isHideEnabled

    var failure: Throwable? = null
    fun runStep(step: () -> Unit) {
        runCatching(step).onFailure { err ->
            if (failure == null) failure = err else failure!!.addSuppressed(err)
        }
    }
    runStep { dependsOn(FeatureFlagHook) }
    runStep { dependsOn(AvailablePostUpsellHook) }
    runStep {
        val target = HomeNavUpsell.method
        val state = homeNavStateParameterIndex(target.parameterTypes.map(::getTypeSign))
            ?: error("NewX home-nav upsell composable lost its state parameter")
        target.hookMethod {
            before {
                if (isHideEnabled()) it.args[state] = null
            }
        }
    }
    failure?.let { throw it }
}
