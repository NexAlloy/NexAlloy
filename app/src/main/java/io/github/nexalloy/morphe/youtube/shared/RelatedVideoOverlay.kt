/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.shared

import io.github.nexalloy.morphe.youtube.insertLiteralOverride

/**
 * Overrides the feature flags of the modern related video overlay, which is broken
 * if the app is changed to show the related videos of an older layout.
 *
 * @param override The extension callback that returns the updated value for each flag.
 */
internal fun overrideRelatedVideoOverlay(override: (Boolean) -> Boolean) {
    insertLiteralOverride(45614162L, override)
    insertLiteralOverride(45661108L, override)
}
