/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/7228
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.misc.fix.offlinestartup

import app.morphe.extension.youtube.patches.FixOfflineStartupPatch
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook

internal val fixOfflineStartupPatch = patch(
    description = "Fixes a black screen for several seconds when the app is opened without a connection."
) {
    // The last group of startup tasks waits until a video plays on the first page, or for a timeout.
    // One of these tasks loads the downloads. Without a connection no video plays, and the first page
    // is not shown until the downloads are loaded, so the screen is black until the timeout (#7207).
    // The timeout is 4 seconds in 21.41+. In older versions the server sets the timeout,
    // and if the tasks wait at all.
    // 21.40 and older get the first page twice.
    StartupTasksWaitFingerprint.hookMethod(scopedHook(::firstPageMethod.method) {
        after {
            if (!it.hasThrowable()) it.result = FixOfflineStartupPatch.getFirstPageToWaitFor(it.result as Int)
        }
    })
}
