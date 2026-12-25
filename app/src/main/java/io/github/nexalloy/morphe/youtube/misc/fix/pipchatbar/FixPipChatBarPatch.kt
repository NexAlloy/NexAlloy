package io.github.nexalloy.morphe.youtube.misc.fix.pipchatbar

import android.app.Activity
import app.morphe.extension.youtube.patches.FixPipChatBarPatch
import io.github.nexalloy.patch

internal val fixPipChatBarPatch = patch {
    PipModeChangedFingerprint.hookMethod {
        before { FixPipChatBarPatch.onPipModeChanged(it.thisObject as Activity, it.args[0] as Boolean) }
    }
}
