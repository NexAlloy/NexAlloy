/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3592
 * https://github.com/MorpheApp/morphe-patches/pull/6375
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.interaction.copytext

import android.view.MotionEvent
import android.view.ViewGroup
import app.morphe.extension.youtube.patches.CopyTextPatch
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.shared.misc.textcomponent.hookLithoSpannableString
import io.github.nexalloy.morphe.shared.misc.textcomponent.lithoSpannableStringPatch
import io.github.nexalloy.morphe.youtube.interaction.feedactions.FeedComponentHostTouchFingerprint
import io.github.nexalloy.morphe.youtube.misc.litho.rendernext.hookRenderNextTouch
import io.github.nexalloy.morphe.youtube.misc.litho.rendernext.renderNextHookPatch
import io.github.nexalloy.morphe.youtube.misc.settings.PreferenceScreen
import io.github.nexalloy.morphe.youtube.video.information.VideoInformationPatch
import io.github.nexalloy.patch

val copyTextPatch = patch(
    name = "Copy text",
    description = "Adds options to copy the video title and comments by tapping and holding them."
) {
    // Reads the texts drawn by the touched views.
    dependsOn(lithoSpannableStringPatch, VideoInformationPatch, renderNextHookPatch)

    PreferenceScreen.GENERAL.addPreferences(
        SwitchPreference("morphe_copy_video_title", summary = true),
        SwitchPreference("morphe_copy_comments", summary = true),
        SwitchPreference("morphe_copy_select_text", summary = true)
    )

    // The shown texts are recognized by the path of their component,
    // and the title can be auto-translated, so it is taken from the text that is drawn.
    hookLithoSpannableString(CopyTextPatch::onLithoTextLoaded)

    // The texts are drawn by Litho and have no view of their own,
    // so the host that draws them is found by its text when touched.
    FeedComponentHostTouchFingerprint.hookMethod {
        before {
            CopyTextPatch.onComponentHostTouch(it.thisObject as ViewGroup, it.args[0] as MotionEvent)
        }
    }

    // RenderNext dispatches touches itself since 20.51 and handles a long press without a
    // long click listener, so the extension detects it and takes the rest of the touch.
    hookRenderNextTouch(CopyTextPatch::onRenderNextTouch)
}
