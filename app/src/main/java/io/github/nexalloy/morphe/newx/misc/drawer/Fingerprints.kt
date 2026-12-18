/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.misc.drawer

import io.github.nexalloy.AllowAbstract
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.methodCall

private const val DRAWER = "Lcom/x/main/drawer/"
private const val STRING = "Ljava/lang/String;"
private const val ICON = "Lcom/x/icons/"
private const val ACTION = "Lkotlin/jvm/functions/Function0;"
private const val COMPOSER = "Landroidx/compose/runtime/Composer;"

internal object DrawerAccountRow : Fingerprint(
    definingClass = DRAWER,
    isStatic = true,
    returnType = "V",
    parameters = listOf(STRING, ICON, DRAWER, DRAWER, "Z", ACTION, ACTION, ACTION, COMPOSER, "I"),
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

private const val LANDING = "Lcom/x/main/landing/"
private const val OBJECT = "Ljava/lang/Object;"

private object ChangeTab : Fingerprint(
    definingClass = LANDING,
    returnType = "V",
    filters = listOf(
        fieldAccess(definingClass = "this", opcode = Opcode.IGET_OBJECT),
        // NexAlloy: The Spaces action still uses the tab callback after X removed Communities from the drawer.
        fieldAccess(
            definingClass = "Lcom/x/navigation/", name = "SPACES", opcode = Opcode.SGET_OBJECT,
            location = MatchAfterImmediately(),
        ),
        methodCall(name = "invoke", parameters = listOf(OBJECT), returnType = OBJECT, location = MatchAfterImmediately()),
    ),
)

internal val LandingConstructor = findMethodDirect {
    ChangeTab().declaredClass!!.methods.single { it.name == "<init>" }
}

internal val LandingTabCallback = findFieldDirect {
    ChangeTab.instructionMatches.first().instruction.fieldRef!!
}

internal val LandingTabEnum = findFieldDirect {
    ChangeTab.instructionMatches[1].instruction.fieldRef!!
}

// Resolve the close event and dispatcher from the same native drawer-item handler.
private object DispatchDrawerEvent : Fingerprint(
    definingClass = LANDING,
    parameters = emptyList(),
    returnType = "V",
    strings = listOf("dash_settings"),
    filters = listOf(
        fieldAccess(definingClass = "this", type = "Lcom/x/utils/", opcode = Opcode.IGET_OBJECT),
        fieldAccess(definingClass = "Lcom/x/main/api/", type = "Lcom/x/main/api/", opcode = Opcode.SGET_OBJECT),
        methodCall(definingClass = "Lcom/x/utils/", parameters = listOf(OBJECT), returnType = "V"),
    ),
)

internal val DrawerEventDispatcher = findFieldDirect {
    DispatchDrawerEvent.instructionMatches.first().instruction.fieldRef!!
}

internal val CloseDrawerEvent = findFieldDirect {
    DispatchDrawerEvent.instructionMatches[1].instruction.fieldRef!!
}

@get:AllowAbstract
internal val SendDrawerEvent = findMethodDirect {
    DispatchDrawerEvent.instructionMatches.last().instruction.methodRef!!
}
