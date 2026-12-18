package io.github.nexalloy.morphe.youtube.layout.shortsnoresume

import app.morphe.extension.youtube.patches.DisableShortsResumingOnStartupPatch
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.youtube.insertLiteralOverride
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_03_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_30_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_41_or_greater
import io.github.nexalloy.morphe.youtube.misc.settings.PreferenceScreen
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook

val DisableShortsResumingOnStartup = patch(
    name = "Disable Shorts resuming on startup",
    description = "Adds an option to disable Shorts from resuming on app startup when Shorts were last being watched.",
) {
    dependsOn(VersionCheck)

    PreferenceScreen.SHORTS.addPreferences(
        SwitchPreference("morphe_disable_shorts_resuming_on_startup"),
    )

    val override = DisableShortsResumingOnStartupPatch::disableShortsResumingOnStartup
    if (is_21_03_or_greater) {
        val fingerprint = if (is_21_41_or_greater) UserWasInShortsEvaluateFingerprint
            else if (is_21_30_or_greater) UserWasInShortsEvaluateLegacy2130Fingerprint
            else UserWasInShortsEvaluateLegacy2103Fingerprint
        // NexAlloy: override the producer of the constructor's first boolean argument.
        fingerprint.hookMethod(scopedHook(UserWasInShortsEvaluateAnchorFingerprint.method) {
            after {
                if (!it.hasThrowable()) it.result = override(it.result as Boolean)
            }
        })
    } else {
        val receiver = ::shortsListenerReceiverField.field
        val shortsReceiver = ::shortsListenerReceiverClass.clazz
        UserWasInShortsListenerFingerprint.hookMethod {
            before {
                if (it.args[0] is Boolean && shortsReceiver.isInstance(receiver.get(it.thisObject))) {
                    it.args[0] = override(it.args[0] as Boolean)
                }
            }
        }
    }

    // 21.30+ inlines the flag lookup and must patch ~2 places.
    insertLiteralOverride(45358360L, override)
}
