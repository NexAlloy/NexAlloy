package io.github.nexalloy.morphe.youtube.misc.fix.delayedping

import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_28_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_32_or_greater
import io.github.nexalloy.patch

internal val fixDelayedPingCrashPatch = patch {
    dependsOn(VersionCheck)
    if (!is_21_28_or_greater || is_21_32_or_greater) return@patch

    // The Void branch checks a necessarily null response before forwarding it (#5032).
    val branch = ::responseCase.field
    val callback = ::responseCallback.field
    val deliver = ::deliverResponse.method
    DelayedPingResponseListenerFingerprint.hookMethod {
        before {
            if (it.args[0] != null || branch.getInt(it.thisObject) != 2) return@before
            deliver.invoke(callback.get(it.thisObject), null)
            it.result = null
        }
    }
}
