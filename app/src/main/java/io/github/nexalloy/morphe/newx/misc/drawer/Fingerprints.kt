/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.misc.drawer

import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.newx.models.resolveNewXIconDescriptor

private const val DRAWER = "Lcom/x/main/drawer/"
private const val STRING = "Ljava/lang/String;"
private const val ACTION = "Lkotlin/jvm/functions/Function0;"
private const val COMPOSER = "Landroidx/compose/runtime/Composer;"

internal object DrawerMenuRow : Fingerprint(
    definingClass = DRAWER,
    returnType = "V",
    parameters = {
        listOf(
            STRING, resolveNewXIconDescriptor(), ACTION, DRAWER, "Landroidx/compose/ui/Modifier;", "Z",
            "Landroidx/compose/runtime/internal/", "Landroidx/compose/runtime/internal/", COMPOSER, "I", "I",
        )
    },
)

internal object DrawerMenu : Fingerprint(
    classFingerprint = DrawerMenuRow,
    isStatic = true,
    returnType = "V",
    filters = listOf(
        // The item renderer maps the landing item to its icon before rendering the row.
        methodCall(reference = DrawerIconMapper),
        methodCall(reference = { DrawerMenuRow() }),
    ),
)

internal object DrawerAccountRow : Fingerprint(
    definingClass = DRAWER,
    isStatic = true,
    returnType = "V",
    parameters = {
        listOf(STRING, resolveNewXIconDescriptor(), DRAWER, DRAWER, "Z", ACTION, ACTION, ACTION, COMPOSER, "I")
    },
)

internal object DrawerGroupRow : Fingerprint(
    definingClass = DRAWER,
    isStatic = true,
    returnType = "V",
    parameters = listOf(
        DRAWER, STRING, "Z", ACTION, "Lkotlin/jvm/functions/Function1;", DRAWER,
        "Landroidx/compose/runtime/internal/", COMPOSER, "I",
    ),
)

internal object DrawerThemeToggle : Fingerprint(
    definingClass = DRAWER,
    isStatic = true,
    returnType = "V",
    parameters = listOf("I", COMPOSER, "Landroidx/compose/ui/Modifier;", ACTION),
    filters = listOf(methodCall(
        definingClass = "Landroidx/compose/material3/",
        parameters = listOf(
            ACTION, "Landroidx/compose/ui/Modifier;", "Z", "L", "L",
            "Lkotlin/jvm/functions/Function2;", COMPOSER, "I", "I",
        ),
        returnType = "V",
    )),
)
