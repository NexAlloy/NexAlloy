/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.ads

import io.github.nexalloy.Patch
import io.github.nexalloy.morphe.newx.timeline.FilterTimelineEntries
import io.github.nexalloy.patch

internal const val FILTER_PROMOTED_POSTS = "newx.content.filter_promoted_posts"

internal val RemoveAds: Patch = patch(
    name = "NewX: Remove ads",
    description = "Filters promoted posts and modules from NewX timelines.",
) {
    dependsOn(TimelineAdModelAdapter, FilterTimelineEntries)
}
