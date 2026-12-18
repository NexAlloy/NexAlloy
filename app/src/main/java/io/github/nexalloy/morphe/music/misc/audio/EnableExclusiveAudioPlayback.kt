/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3850
 *
 * Original hard forked code:
 * https://github.com/ReVanced/revanced-patches/commit/724e6d61b2ecd868c1a9a37d465a688e83a74799
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 */

package io.github.nexalloy.morphe.music.misc.audio

import de.robv.android.xposed.XC_MethodReplacement
import io.github.nexalloy.morphe.music.misc.playservice.is_9_32_or_greater
import io.github.nexalloy.morphe.music.misc.playservice.versionCheckPatch
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook

val EnableExclusiveAudioPlayback = patch(
    name = "Enable exclusive audio playback",
    description = "Enables the option to play audio without video.",
) {
    dependsOn(
        versionCheckPatch
    )
    val fingerprint = if (is_9_32_or_greater) {
        AllowExclusiveAudioPlaybackFingerprint
    } else {
        AllowExclusiveAudioPlaybackLegacyFingerprint
    }

    fingerprint.hookMethod(XC_MethodReplacement.returnConstant(true))

    // YTM tries to skip podcast episodes marked FEATURE_AVAILABILITY_BLOCKED ("Audio-only not available")
    // and stops playback if the skip request returns "action unavailable" (11). Bypass that restriction
    // so playback can start from Android Auto without pressing Play on the phone.
    // The phone's Audio/Video switch also uses this restriction check, so force false only here.
    ExternalAudioRestrictionFingerprint.hookMethod(scopedHook(::externalAudioRestrictionMethod.method) {
        after { if (!it.hasThrowable()) it.result = false }
    })
}
