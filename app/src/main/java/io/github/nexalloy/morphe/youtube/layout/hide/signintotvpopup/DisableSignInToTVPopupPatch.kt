/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * Original hard forked code:
 * https://github.com/ReVanced/revanced-patches/commit/724e6d61b2ecd868c1a9a37d465a688e83a74799
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 */

package io.github.nexalloy.morphe.youtube.layout.hide.signintotvpopup

import app.morphe.extension.youtube.patches.DisableSignInToTVPopupPatch
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.youtube.misc.settings.PreferenceScreen
import io.github.nexalloy.patch

val disableSignInToTVPopupPatch = patch(
    name = "Disable sign in to TV popup",
    description = "Adds options to disable the popups asking to sign into or connect to a TV " +
        "on the same local network.",
) {
    PreferenceScreen.GENERAL_POPUPS.addPreferences(
        SwitchPreference("morphe_disable_sign_in_to_tv_popup"),
        SwitchPreference("morphe_disable_connect_your_devices_popup")
    )

    // Let the popup initialize its layout before calling YouTube's own dismiss method.
    val dismiss = SignInToTVPopupDismissFingerprint.method
    SignInToTVPopupFingerprint.hookMethod {
        after {
            if (!it.hasThrowable() && DisableSignInToTVPopupPatch.disableSignInToTVPopup()) {
                dismiss.invoke(it.thisObject)
            }
        }
    }

    HandoffPromoCommandResolverFingerprint.hookMethod {
        before {
            if (DisableSignInToTVPopupPatch.disableConnectYourDevicesPopup()) {
                it.result = null
            }
        }
    }
}
