/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.premium

import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.isObjectDescriptor
import io.github.nexalloy.morphe.parameters
import org.luckypray.dexkit.result.MethodData

private const val HOME = "Lcom/x/home/"
private const val TABBED = "${HOME}tabbed/"
private const val FUNCTION = "Lkotlin/jvm/functions/Function"

// The nullable home navigation state can move when Compose adds parameters before it.
internal fun homeNavStateParameterIndex(parameters: List<String>): Int? {
    val callbacks = parameters.filter { it.startsWith(FUNCTION) }
    if (callbacks.size < 3 || callbacks.any { it != "${FUNCTION}0;" }) return null
    val states = parameters.indices.filter { parameters[it].startsWith(HOME) && !parameters[it].startsWith(TABBED) }
    if (states.size > 1) error("Multiple NewX home-nav state parameters: $states")
    return states.firstOrNull()
}

// SexAlloy: X 12.54 moved the home navigation bar composable out of com.x.home.tabbed, so anchor on its own title tag.
// Other home composables also take the home navigation state, but use callbacks that accept arguments.
internal object HomeNavUpsell : Fingerprint(
    returnType = "V",
    strings = listOf("home_navigation_bar_title"),
) {
    override fun matchesMethod(method: MethodData): Boolean {
        val parameters = method.parameters
        return parameters.lastOrNull() == "I" && parameters.first().isObjectDescriptor() &&
            "Landroidx/compose/ui/Modifier;" in parameters &&
            "Landroidx/compose/runtime/Composer;" in parameters &&
            homeNavStateParameterIndex(parameters) != null
    }
}
