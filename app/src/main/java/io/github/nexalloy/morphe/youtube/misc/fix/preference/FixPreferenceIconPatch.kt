package io.github.nexalloy.morphe.youtube.misc.fix.preference

import app.morphe.extension.youtube.patches.FixPreferenceIconPatch
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_14_or_greater
import io.github.nexalloy.patch

internal val fixPreferenceIconPatch = patch {
    dependsOn(VersionCheck)
    if (!is_21_14_or_greater) return@patch

    val fragment = ::settingsFragment.field
    val screen = ::getPreferenceScreen.method
    val children = ::preferences.field
    val reserve = SetPreferenceIconSpaceReservedFingerprint.method
    val setIcon = SetPreferenceIconFingerprint.method
    // Read the screen again after the fragment finishes populating it, including on 21.45+.
    PreferenceScreenSyntheticFingerprint.hookMethod {
        after {
            if (it.hasThrowable() || !FixPreferenceIconPatch.removePreferenceIcon()) return@after
            val target = fragment.get(it.thisObject) ?: return@after
            val group = screen.invoke(target) ?: return@after
            for (child in children.get(group) as List<*>) {
                if (!setIcon.declaringClass.isInstance(child)) continue
                reserve.invoke(child, false)
                setIcon.invoke(child, null)
            }
        }
    }
}
