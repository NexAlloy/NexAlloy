/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.timeline

import app.morphe.extension.crimera.settings.SettingsRegistry
import io.github.nexalloy.hookMethod
import io.github.nexalloy.patch

internal const val SHOW_SENSITIVE_MEDIA = "newx.content.show_sensitive_media"

internal val ShowSensitiveMedia = patch(
    name = "NewX: Show sensitive media",
    description = "Shows sensitive and age-restricted media without confirmation in NewX.",
) {
    for (target in ::ContextualPostConstructors.dexMethodList.map { it.toConstructor() }) {
        val gates = target.parameterTypes.indices.filter {
            target.parameterTypes[it].name.startsWith("com.x.models.interstitial.")
        }
        target.hookMethod {
            before {
                if (SettingsRegistry.getBooleanOrDefault(SHOW_SENSITIVE_MEDIA, true)) {
                    for (gate in gates) it.args[gate] = null
                }
            }
        }
    }
}
