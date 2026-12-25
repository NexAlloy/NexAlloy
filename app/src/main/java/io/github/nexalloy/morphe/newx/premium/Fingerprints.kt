/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.premium

import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.isObjectDescriptor
import io.github.nexalloy.morphe.parameters
import io.github.nexalloy.morphe.string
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

// R8 split the header and scaffold across the promoted and subscriptions packages in 12.54.2.
// The title identifies the header. Its nullable home-nav state controls the upsell chip.
internal object HomeNavUpsell : Fingerprint(
    returnType = "V",
    filters = listOf(string("home_navigation_bar_title")),
) {
    override fun matchesMethod(method: MethodData): Boolean {
        val parameters = method.parameters
        return parameters.lastOrNull() == "I" && parameters.first().isObjectDescriptor() &&
            "Landroidx/compose/ui/Modifier;" in parameters &&
            "Landroidx/compose/runtime/Composer;" in parameters &&
            homeNavStateParameterIndex(parameters) != null
    }
}
