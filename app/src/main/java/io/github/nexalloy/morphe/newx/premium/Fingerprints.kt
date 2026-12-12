/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.premium

import io.github.nexalloy.morphe.Fingerprint
import org.luckypray.dexkit.result.MethodData

private const val HOME = "com.x.home."
private const val TABBED = "${HOME}tabbed."
private const val FUNCTION = "kotlin.jvm.functions.Function"

// The nullable home navigation state can move when Compose adds parameters before it.
internal fun homeNavUpsellStateIndex(parameters: List<String>): Int? =
    parameters.indices.singleOrNull { parameters[it].startsWith(HOME) && !parameters[it].startsWith(TABBED) }

// The top bar has the navigation title and only zero-argument callbacks. Its scaffold siblings
// also take the home navigation state, but use callbacks that accept arguments.
internal object HomeNavUpsell : Fingerprint(
    definingClass = "Lcom/x/home/tabbed/",
    isStatic = true,
    returnType = "V",
    strings = listOf("home_navigation_bar_title"),
) {
    override fun matchesMethod(method: MethodData): Boolean {
        val parameters = method.paramTypeNames
        val callbacks = parameters.filter { it.startsWith(FUNCTION) }
        return callbacks.size >= 3 && callbacks.all { it == "${FUNCTION}0" } &&
            homeNavUpsellStateIndex(parameters) != null
    }
}
