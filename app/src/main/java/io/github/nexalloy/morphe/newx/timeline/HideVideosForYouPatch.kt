/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.timeline

import io.github.nexalloy.Patch
import io.github.nexalloy.patch

internal const val HIDE_VIDEOS_FOR_YOU = "newx.content.hide_videos_for_you"

internal val HideVideosForYou: Patch = patch(
    name = "NewX: Hide Videos for you",
    description = "Removes the Videos for you carousel from NewX timelines.",
) {
    dependsOn(FilterTimelineEntries)
}
