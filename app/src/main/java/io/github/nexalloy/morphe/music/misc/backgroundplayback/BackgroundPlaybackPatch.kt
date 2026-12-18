package io.github.nexalloy.morphe.music.misc.backgroundplayback

import de.robv.android.xposed.XC_MethodReplacement
import io.github.nexalloy.morphe.shared.misc.fix.bitmap.fixRecycledBitmapPatch
import io.github.nexalloy.patch

val BackgroundPlayback = patch(
    name = "Remove background playback restrictions",
    description = "Removes restrictions on background playback, including playing kids videos in the background.",
) {
    dependsOn(fixRecycledBitmapPatch)

    KidsBackgroundPlaybackPolicyControllerFingerprint.hookMethod(XC_MethodReplacement.DO_NOTHING)

    BackgroundPlaybackDisableFingerprint.hookMethod(XC_MethodReplacement.returnConstant(true))
}
