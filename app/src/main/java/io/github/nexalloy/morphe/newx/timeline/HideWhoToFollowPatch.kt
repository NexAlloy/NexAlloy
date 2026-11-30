/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.timeline

import io.github.nexalloy.Patch
import io.github.nexalloy.patch

internal const val HIDE_WHO_TO_FOLLOW = "newx.content.hide_who_to_follow"

internal val HideWhoToFollow: Patch = patch(
    name = "NewX: Hide who to follow",
    description = "Hides recommended-user sections (\"Who to follow\") from NewX timelines and profile pages.",
) {
    dependsOn(FilterTimelineEntries)
}
