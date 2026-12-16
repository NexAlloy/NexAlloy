package io.github.nexalloy.morphe.youtube.misc.fix.guidecache

import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_28_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_36_or_greater
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook

internal val fixGuideCachePatch = patch(
    description = "Fixes startup guide responses not being cached."
) {
    dependsOn(VersionCheck)
    if (!is_21_28_or_greater || is_21_36_or_greater) return@patch

    // An empty guide cache can delay Subscriptions headers and navigation on startup (#4198).
    // From 21.28 to 21.35, 1073815114 can select the account cache while 1073830184
    // is off, leaving fresh responses without the account required for saving.
    // Backport the unconditional account copy from 21.43.523 and 21.44.528 at this check only.
    ::guideAccountCheckMethods.dexMethodList.forEach { accountCheck ->
        GuideResponseAccountFingerprint.hookMethod(scopedHook(accountCheck.toMethod()) {
            after {
                if (it.args[0] == 1073830184) it.result = true
            }
        })
    }
}
