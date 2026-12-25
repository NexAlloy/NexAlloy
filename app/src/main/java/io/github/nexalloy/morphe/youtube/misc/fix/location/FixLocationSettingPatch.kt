package io.github.nexalloy.morphe.youtube.misc.fix.location

import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_16_or_greater
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook

internal val fixLocationSettingPatch = patch {
    dependsOn(VersionCheck)
    if (!is_21_16_or_greater) return@patch

    // Ignore the cached country only while choosing the request country (#5071).
    ::requestCountryMethods.dexMethodList.forEach { getter ->
        RequestCountryFingerprint.hookMethod(scopedHook(getter.toMethod()) {
            after {
                if (!it.hasThrowable() && it.args[0] == 0x107fcb) it.result = 0
            }
        })
    }
}
