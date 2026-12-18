/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.music.misc.litho.filter

import io.github.nexalloy.morphe.shared.misc.litho.context.conversionContextPatch
import io.github.nexalloy.morphe.shared.misc.litho.filter.sharedLithoFilterPatch

val lithoFilterPatch = sharedLithoFilterPatch(
    // YT Music does not ship the Upb feature flag.
    overrideUpbFeatureFlag = { false },
    removeFilteredListItems = false,
    hasReorderedListSections = { false }
) {
    dependsOn(conversionContextPatch)
}
