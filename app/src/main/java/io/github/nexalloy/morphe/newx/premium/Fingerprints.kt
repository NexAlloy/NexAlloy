/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.premium

import io.github.nexalloy.morphe.Fingerprint

private const val HOME = "Lcom/x/home/"
private const val TABBED = "${HOME}tabbed/"
private const val FUNCTION0 = "Lkotlin/jvm/functions/Function0;"

internal object HomeNavUpsell : Fingerprint(
    definingClass = TABBED,
    isStatic = true,
    returnType = "V",
    parameters = listOf(
        "Lcom/x/profilepicture/", FUNCTION0, FUNCTION0, TABBED, HOME, FUNCTION0,
        "Landroidx/compose/ui/Modifier;", "Landroidx/compose/runtime/Composer;", "I",
    ),
)
