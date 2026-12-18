package io.github.nexalloy.morphe.youtube.interaction.swipecontrols

import android.app.Activity
import android.graphics.Point
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import app.morphe.extension.shared.settings.preference.ColorPickerWithOpacitySliderPreference
import app.morphe.extension.shared.settings.preference.SeekBarPreference
import app.morphe.extension.youtube.settings.preference.PressToSwipeSwitchPreference
import app.morphe.extension.youtube.settings.preference.SwipeVolumeStepsPreference
import app.morphe.extension.youtube.settings.preference.SwipeZonePreference
import app.morphe.extension.youtube.swipecontrols.SwipeControlsHostActivity
import app.morphe.extension.youtube.swipecontrols.controller.SeekbarScrubber
import app.morphe.extension.youtube.swipecontrols.controller.SwipeSeekController
import de.robv.android.xposed.XposedHelpers
import io.github.nexalloy.PatchExecutor
import io.github.nexalloy.createProxy
import io.github.nexalloy.hookMethod
import io.github.nexalloy.morphe.shared.misc.settings.preference.BasePreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.InputType
import io.github.nexalloy.morphe.shared.misc.settings.preference.ListPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.NonInteractivePreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceCategory
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceScreenPreference.Sorting
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.TextPreference
import io.github.nexalloy.morphe.youtube.insertLiteralOverride
import io.github.nexalloy.morphe.youtube.interaction.onthego.onTheGoStateHookPatch
import io.github.nexalloy.morphe.youtube.interaction.seekbar.SeekbarUpdatePointFingerprint
import io.github.nexalloy.morphe.youtube.interaction.seekbar.SlideSeekbarHandlerConstructorFingerprint
import io.github.nexalloy.morphe.youtube.interaction.seekbar.slideSeekbarControllerField
import io.github.nexalloy.morphe.youtube.interaction.seekbar.slideSeekbarModelField
import io.github.nexalloy.morphe.youtube.interaction.seekbar.slideSeekbarViewField
import io.github.nexalloy.morphe.youtube.misc.playertype.PlayerTypeHook
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_20_34_or_greater
import io.github.nexalloy.morphe.youtube.misc.settings.PreferenceScreen
import io.github.nexalloy.morphe.youtube.shared.mainActivityClass
import io.github.nexalloy.morphe.youtube.video.audio.soundBoostPatch
import io.github.nexalloy.morphe.youtube.video.information.VideoInformationPatch
import io.github.nexalloy.patch

private fun swipeCategory(key: String, vararg preferences: BasePreference, titleKey: String = "${key}_title") =
    PreferenceCategory(
        key = key,
        titleKey = titleKey,
        sorting = Sorting.UNSORTED,
        preferences = preferences.toSet()
    )

val SwipeControls = patch(
    name = "Swipe controls",
    description = "Adds options to enable and configure volume, brightness, playback speed and seek swipe controls.",
) {
    dependsOn(
        PlayerTypeHook,
        VideoInformationPatch,
        soundBoostPatch,
        // Swipes are ignored while an On-the-go panel covers the player.
        onTheGoStateHookPatch,
        VersionCheck
    )

    val zonePreferences = mutableSetOf<BasePreference>(
        ListPreference(
            "morphe_swipe_left_zone",
            entriesKey = "morphe_swipe_zone_action_entries",
            entryValuesKey = "morphe_swipe_zone_action_entry_values"
        ),
        ListPreference(
            "morphe_swipe_right_zone",
            entriesKey = "morphe_swipe_zone_action_entries",
            entryValuesKey = "morphe_swipe_zone_action_entry_values"
        ),
        ListPreference(
            "morphe_swipe_top_zone",
            entriesKey = "morphe_swipe_zone_action_entries",
            entryValuesKey = "morphe_swipe_zone_action_entry_values"
        ),
        NonInteractivePreference(
            key = "morphe_swipe_zone_width",
            tag = SeekBarPreference::class.java,
            selectable = true
        ),
        NonInteractivePreference(
            key = "morphe_swipe_speed_zone_height",
            tag = SeekBarPreference::class.java,
            selectable = true
        ),
        NonInteractivePreference(
            key = "morphe_swipe_zone_preview",
            summaryKey = null,
            tag = SwipeZonePreference::class.java
        )
    )

    // If fullscreen swipe is enabled in newer versions the app can crash.
    // It likely is caused by conflicting experimental flags that are never enabled together.
    // Flag was completely removed in 20.34+
    if (!is_20_34_or_greater) {
        zonePreferences += SwitchPreference("morphe_swipe_change_video", summary = true)
    }

    PreferenceScreen.SWIPE_CONTROLS.addPreferences(
        swipeCategory("morphe_swipe_zones_category", *zonePreferences.toTypedArray()),
        swipeCategory(
            "morphe_swipe_seek_category",
            SwitchPreference("morphe_swipe_seek", summary = true),
            NonInteractivePreference(
                key = "morphe_swipe_seek_sensitivity",
                tag = SeekBarPreference::class.java,
                selectable = true
            )
        ),
        swipeCategory(
            "morphe_swipe_brightness_category",
            NonInteractivePreference(
                key = "morphe_swipe_brightness_sensitivity",
                tag = SeekBarPreference::class.java,
                selectable = true
            ),
            SwitchPreference("morphe_swipe_save_and_restore_brightness", summary = true),
            SwitchPreference("morphe_swipe_lowest_value_enable_auto_brightness", summary = true),
            titleKey = "morphe_swipe_zone_label_brightness"
        ),
        swipeCategory(
            "morphe_swipe_volume_category",
            NonInteractivePreference(
                key = "morphe_swipe_volume_distance",
                tag = SeekBarPreference::class.java,
                selectable = true
            ),
            ListPreference(
                "morphe_swipe_volume_steps",
                tag = SwipeVolumeStepsPreference::class.java
            ),
            SwitchPreference("morphe_volume_boost", summary = true),
            titleKey = "morphe_swipe_zone_label_volume"
        ),
        swipeCategory(
            "morphe_swipe_speed_category",
            NonInteractivePreference(
                key = "morphe_swipe_speed_sensitivity",
                tag = SeekBarPreference::class.java,
                selectable = true
            ),
            ListPreference("morphe_swipe_speed_step", titleKey = "morphe_speed_step_title"),
            titleKey = "morphe_swipe_zone_label_speed"
        ),
        swipeCategory(
            "morphe_swipe_behavior_category",
            SwitchPreference("morphe_swipe_ignore_when_locked", summary = true),
            SwitchPreference(
                key = "morphe_swipe_press_to_engage",
                summary = true,
                // Asks which one to keep when the hold gesture is on, which starts with a long press too.
                tag = PressToSwipeSwitchPreference::class.java
            ),
            SwitchPreference("morphe_swipe_haptic_feedback", titleKey = "morphe_haptic_feedback_title", summary = true),
            TextPreference("morphe_swipe_threshold", inputType = InputType.NUMBER)
        ),
        swipeCategory(
            "morphe_swipe_overlay_category",
            ListPreference("morphe_swipe_overlay_style"),
            NonInteractivePreference(
                key = "morphe_swipe_overlay_background_opacity",
                summaryKey = "morphe_opacity_summary",
                tag = SeekBarPreference::class.java,
                selectable = true
            ),
            TextPreference("morphe_swipe_overlay_progress_brightness_color",
                tag = ColorPickerWithOpacitySliderPreference::class.java,
                inputType = InputType.TEXT_CAP_CHARACTERS
            ),
            TextPreference("morphe_swipe_overlay_progress_volume_color",
                tag = ColorPickerWithOpacitySliderPreference::class.java,
                inputType = InputType.TEXT_CAP_CHARACTERS
            ),
            TextPreference("morphe_swipe_overlay_progress_speed_color",
                tag = ColorPickerWithOpacitySliderPreference::class.java,
                inputType = InputType.TEXT_CAP_CHARACTERS
            ),
            NonInteractivePreference(
                key = "morphe_swipe_text_overlay_size",
                tag = SeekBarPreference::class.java,
                selectable = true
            ),
            TextPreference("morphe_swipe_overlay_timeout", inputType = InputType.NUMBER)
        )
    )

    hookSwipeControlsActivity(::mainActivityClass.clazz)

    if (!is_20_34_or_greater) {
        insertLiteralOverride(45631116L, SwipeControlsHostActivity::allowSwipeChangeVideo)
    }

    PlayerOverlayContainerFingerprint.hookMethod {
        val overlayNameField = ::PlayerOverlayNameField.field
        before {
            val overlayName = overlayNameField.get(it.thisObject) as String?
            SwipeControlsHostActivity.setPlayerOverlay(it.thisObject as View, overlayName)
        }
    }

    addSeekbarScrubber()
}

private fun PatchExecutor.hookSwipeControlsActivity(activityClass: Class<*>) {
    val downstream = getInvoker(Activity::class.java.getDeclaredMethod("dispatchTouchEvent", MotionEvent::class.java))
    activityClass.declaredConstructors.forEach { constructor ->
        constructor.hookMethod {
            after {
                val activity = it.thisObject as Activity
                if (XposedHelpers.getAdditionalInstanceField(activity, "swipeControlsHost") == null) {
                    val host = SwipeControlsHostActivity(activity) { event ->
                        downstream.invokeSpecial(activity, event) as Boolean
                    }
                    XposedHelpers.setAdditionalInstanceField(activity, "swipeControlsHost", host)
                }
            }
        }
    }
    fun host(activity: Any) =
        XposedHelpers.getAdditionalInstanceField(activity, "swipeControlsHost") as SwipeControlsHostActivity

    activityClass.getDeclaredMethod("onCreate", Bundle::class.java).hookMethod {
        after { host(it.thisObject).onCreate(it.args[0] as Bundle?) }
    }
    activityClass.getDeclaredMethod("onStart").hookMethod {
        after { host(it.thisObject).onStart() }
    }
    activityClass.getDeclaredMethod("onStop").hookMethod {
        after { host(it.thisObject).onStop() }
    }
    activityClass.getDeclaredMethod("onDestroy").hookMethod {
        after { host(it.thisObject).onDestroy() }
    }
    activityClass.getDeclaredMethod("dispatchTouchEvent", MotionEvent::class.java).hookMethod {
        before {
            val event = it.args[0] as MotionEvent?
            if (event != null && host(it.thisObject).dispatchTouchEvent(event)) it.result = true
        }
    }
    activityClass.getDeclaredMethod("dispatchKeyEvent", KeyEvent::class.java).hookMethod {
        before {
            val event = it.args[0] as KeyEvent?
            if (event != null && host(it.thisObject).dispatchKeyEvent(event)) it.result = true
        }
    }
}

/** Scrubs the time bar through the same host methods as slide to seek. */
private fun PatchExecutor.addSeekbarScrubber() {
    val controller = ::slideSeekbarControllerField.field
    val model = ::slideSeekbarModelField.field
    val timeBar = ::slideSeekbarViewField.field
    val point = ::scrubberPointField.field
    val bounds = ::scrubberBoundsField.field
    val updatePoint = SeekbarUpdatePointFingerprint.method
    val methods = ::scrubberTimeBarMethods.dexMethodList.map { it.toMethod() }
    val getBounds = methods[0]
    val getTime = methods[1]
    val start = methods[2]
    val move = methods[3]
    val complete = methods[4]
    SlideSeekbarHandlerConstructorFingerprint.hookMethod {
        after {
            val proxy = it.thisObject.createProxy { handler ->
                object : SeekbarScrubber {
                    private fun scrubState(): Any = model.get(controller.get(checkNotNull(handler.get())))!!
                    override fun patch_startScrub(): Int {
                        val state = scrubState()
                        val bar = timeBar.get(state)
                        getBounds.invoke(bar, bounds.get(state))
                        updatePoint.invoke(state)
                        val x = (point.get(state) as Point).x
                        start.invoke(bar, x)
                        return x
                    }
                    override fun patch_moveScrub(x: Int): Long {
                        val bar = timeBar.get(scrubState())
                        move.invoke(bar, x)
                        return getTime.invoke(bar) as Long
                    }
                    override fun patch_completeScrub(x: Int) {
                        complete.invoke(timeBar.get(scrubState()), x)
                    }
                }
            }
            SwipeSeekController.setScrubber(proxy)
        }
    }
}
