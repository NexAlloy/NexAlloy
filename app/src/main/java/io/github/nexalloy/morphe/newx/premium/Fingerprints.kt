/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.premium

import io.github.nexalloy.morphe.Fingerprint

private const val HOME = "Lcom/x/home/"
private const val TABBED = "${HOME}tabbed/"
// NexAlloy: The navigation title stays in the top-bar composable when its parameters change.
internal object HomeNavUpsell : Fingerprint(
    definingClass = TABBED,
    isStatic = true,
    returnType = "V",
    strings = listOf("home_navigation_bar_title"),
)
