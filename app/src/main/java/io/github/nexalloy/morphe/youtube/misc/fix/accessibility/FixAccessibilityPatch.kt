package io.github.nexalloy.morphe.youtube.misc.fix.accessibility

import android.os.Build
import android.view.MotionEvent
import android.view.TouchDelegate
import android.view.View
import de.robv.android.xposed.XC_MethodReplacement.returnConstant
import io.github.nexalloy.hookMethod
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_20_51_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_23_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_25_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_30_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_42_or_greater
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook

internal val fixAccessibilityPatch = patch {
    dependsOn(VersionCheck)
    if (!is_21_23_or_greater) {
        // YouTube 21.23.492 uses ACCESSIBILITY_LIVE_REGION_POLITE to announce caption updates.
        // Backport it so TalkBack can read changing captions without accessibility focus (#3095).
        CaptionTextViewConstructorFingerprint.hookMethod {
            after { (it.thisObject as View).accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }
        }
    }

    // 21.25+ has the keyboard visibility gate.
    if (is_20_51_or_greater && !is_21_25_or_greater) {
        val visibilityGate = BottomUiVisibilityGateFingerprint.method

        // An empty BottomUiContainer can hide Shorts panels from TalkBack (#3417).
        // Backport the keyboard visibility gate of YouTube 21.25+ to preserve the requested visibility.
        BottomUiKeyboardVisibilityFingerprint.hookMethod(scopedHook(::setBottomUiVisibility.method) {
            before {
                // The gate calls setVisibility itself. Let that call apply the requested visibility.
                if (innerDepth != 0) return@before
                visibilityGate(it.thisObject, it.args[0] == View.VISIBLE)
                it.result = null
            }
        })
    }

    if (is_20_51_or_greater && !is_21_42_or_greater) {
        // The inherited TouchDelegate implementation forwards the event back to the ComponentHost.
        // Return false instead, the same as the flag gated workaround YouTube added in 21.30.
        // Ordinary touch events use the class's own implementation.
        if (is_21_30_or_greater) {
            TouchExplorationHoverEventFingerprint.hookMethod(returnConstant(false))
        } else if (Build.VERSION.SDK_INT >= 29) {
            // Older Android versions have no inherited hover forwarding method.
            val delegateClass = TouchDelegateConstructorFingerprint.declaredClass
            TouchDelegate::class.java.getMethod("onTouchExplorationHoverEvent", MotionEvent::class.java).hookMethod {
                before { if (delegateClass.isInstance(it.thisObject)) it.result = false }
            }
        }
    }
}
