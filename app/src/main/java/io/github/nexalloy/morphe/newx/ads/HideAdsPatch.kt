/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.ads

import app.morphe.extension.crimera.settings.SettingsRegistry
import io.github.nexalloy.Patch
import io.github.nexalloy.morphe.newx.timeline.FilterConvertedEntries
import io.github.nexalloy.morphe.newx.timeline.FilterTimelineEntries
import io.github.nexalloy.morphe.newx.timeline.promotedMatcher
import io.github.nexalloy.morphe.twitter.featureFlag.featureFlagPatch.FeatureFlagHook
import io.github.nexalloy.morphe.twitter.featureFlag.featureFlagPatch.featureFlagOverrides
import io.github.nexalloy.patch

internal const val FILTER_PROMOTED_POSTS = "newx.content.filter_promoted_posts"

private val sspAdFlags = listOf(
    "android_x_lite_ssp_ads_enabled",
    "ssp_ads_google_dsp_client_context_enabled",
    "ssp_ads_debug_mock_ads_enabled",
    "ssp_ads_home_enabled",
    "ssp_ads_tweet_details",
    "ssp_ads_profile",
    "ssp_ads_immersive",
    "ssp_ads_spotlight",
    "ssp_ads_home_client_only_integration",
    "ssp_ads_tweet_details_client_only_integration",
    "ssp_ads_profile_client_only_integration_enabled",
    "ssp_ads_immersive_client_only_integration",
    "ssp_ads_spotlight_client_only_integration",
    "ssp_ads_dsp_client_context_enabled",
)

internal val RemoveAds: Patch = patch(
    name = "NewX: Remove ads",
    description = "Filters promoted posts and modules from NewX timelines.",
    legacyNames = listOf("Remove ads"),
) {
    // SexAlloy: Populate SSP/Google ad flag overrides before installing FeatureFlagHook.
    val disableWhenActive: () -> Any? = {
        if (SettingsRegistry.getBooleanOrDefault(FILTER_PROMOTED_POSTS, true)) false else null
    }
    for (flag in sspAdFlags) {
        featureFlagOverrides[flag] = disableWhenActive
    }
    // SexAlloy: Attempt SSP flag suppression, Piko model adapters, timeline hooks, and promoted user matching independently and report every failure.
    var failure: Throwable? = null
    fun recordFailure(err: Throwable) {
        failure?.addSuppressed(err) ?: run { failure = err }
    }
    fun runStep(step: () -> Unit) {
        runCatching(step).onFailure(::recordFailure)
    }
    runStep { dependsOn(FeatureFlagHook) }
    runStep { dependsOn(TimelineAdModelAdapter) }
    runStep { dependsOn(FilterTimelineEntries) }
    runStep { dependsOn(FilterConvertedEntries) }
    runStep { promotedMatcher = promotedEntryMatcher() }
    failure?.let { throw it }
}
