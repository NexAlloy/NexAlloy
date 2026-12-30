/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.timeline

import app.morphe.extension.newx.timeline.NewXTimelineFilter
import io.github.nexalloy.Patch
import io.github.nexalloy.morphe.newx.models.TimelineModelAdapter
import io.github.nexalloy.patch

/** Installs the shared single-pass timeline filter hook used by individual features. */
internal val FilterTimelineEntries: Patch = patch {
    dependsOn(TimelineModelAdapter)

    NewXTimelineSuccessFingerprint.hookMethod {
        // The filter needs the timeline type to preserve the opened post and its parents.
        before { it.args[1] = NewXTimelineFilter.filterTimelineItems(it.args[0], it.args[1]) }
    }
}
