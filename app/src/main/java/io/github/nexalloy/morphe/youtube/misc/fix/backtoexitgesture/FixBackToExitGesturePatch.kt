package io.github.nexalloy.morphe.youtube.misc.fix.backtoexitgesture

import app.morphe.extension.youtube.patches.FixBackToExitGesturePatch
import io.github.nexalloy.hookMethod
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.youtube.insertLiteralOverride
import io.github.nexalloy.morphe.youtube.misc.backgesture.addBackPressedHook
import io.github.nexalloy.morphe.youtube.misc.backgesture.addPredictiveBackGestureHook
import io.github.nexalloy.morphe.youtube.misc.backgesture.backGesturePatch
import io.github.nexalloy.morphe.youtube.misc.playertype.PlayerTypeHook
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_45_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_51_or_greater
import io.github.nexalloy.morphe.youtube.misc.settings.PreferenceScreen
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook

internal val fixBackToExitGesturePatch = patch {
    dependsOn(PlayerTypeHook, backGesturePatch, VersionCheck)
    PreferenceScreen.NAVIGATION.addPreferences(
        SwitchPreference("morphe_back_button_always_exits_feed", summary = true)
    )

    val alwaysScroll = is_21_45_or_greater
    if (!alwaysScroll) {
        insertLiteralOverride(45359221L, FixBackToExitGesturePatch::allowBackButtonToScrollToTopOfFeed)
    }
    RecyclerViewTopScrollingCallingMethodFingerprint.hookMethod {
        before {
            if (alwaysScroll && !FixBackToExitGesturePatch.allowBackButtonToScrollToTopOfFeed(true)) {
                it.result = false
            }
        }
        after {
            // Only the branch that called the scroll controller returns true.
            if (!it.hasThrowable() && it.result == true) FixBackToExitGesturePatch.onTopView()
        }
    }

    val scroll = if (is_21_51_or_greater) ::scrollToTop.method else ::scrollToTopLegacy.method
    val recycler = if (is_21_51_or_greater) ::scrollRecycler.method else ::scrollRecyclerLegacy.method
    scroll.hookMethod(scopedHook(recycler) {
        before { FixBackToExitGesturePatch.onScrollingViews() }
    })
    addBackPressedHook(FixBackToExitGesturePatch::onBackInvoked, afterActivityBackPressed = true)
    addPredictiveBackGestureHook(FixBackToExitGesturePatch::onBackInvoked)
}
