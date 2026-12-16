package io.github.nexalloy.morphe.youtube.video.speed.custom

import android.app.Dialog
import android.view.View
import app.morphe.extension.youtube.patches.components.PlaybackSpeedMenuFilter
import app.morphe.extension.youtube.patches.playback.speed.CustomPlaybackSpeedPatch
import app.morphe.extension.youtube.patches.playback.speed.CustomPlaybackSpeedPatch.customPlaybackSpeeds
import de.robv.android.xposed.XC_MethodReplacement
import io.github.nexalloy.invokeOriginalMethod
import io.github.nexalloy.morphe.shared.misc.litho.filter.addLithoFilter
import io.github.nexalloy.morphe.shared.misc.settings.preference.InputType
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.TextPreference
import io.github.nexalloy.morphe.youtube.misc.litho.filter.LithoFilter
import io.github.nexalloy.morphe.youtube.misc.playservice.is_20_34_or_greater
import io.github.nexalloy.morphe.youtube.misc.recyclerviewtree.addRecyclerViewTreeHook
import io.github.nexalloy.morphe.youtube.misc.recyclerviewtree.recyclerViewTreeHook
import io.github.nexalloy.morphe.youtube.shared.SpeedLimiterFingerprint
import io.github.nexalloy.morphe.youtube.shared.SpeedLimiterParentFingerprint
import io.github.nexalloy.morphe.youtube.video.information.PlaybackSpeedOnItemClickFingerprint
import io.github.nexalloy.morphe.youtube.video.speed.settingsMenuVideoSpeedGroup
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook
import java.lang.reflect.Array as ReflectArray

val CustomPlaybackSpeed = patch(
    description = "Adds custom playback speed options.",
) {
    dependsOn(
        LithoFilter, recyclerViewTreeHook
    )

    settingsMenuVideoSpeedGroup.addAll(
        listOf(
            SwitchPreference("morphe_custom_speed_menu"),
            // SwitchPreference("morphe_restore_old_speed_menu"),
            SwitchPreference("morphe_enable_playback_audio_pitch_controls"),
            SwitchPreference("morphe_playback_audio_time_stretching", summary = true),
            TextPreference(
                "morphe_custom_playback_speeds",
                inputType = InputType.TEXT_MULTI_LINE
            ),
        )
    )

    // Override the min/max speeds that can be used.
    setOf(
        SpeedLimiterFingerprint,
        SpeedLimiterParentFingerprint
    ).forEach { fingerprint ->
        fingerprint.hookMethod(scopedHook(::clampFloatFingerprint.member) {
            before {
                if (it.args[1] == 0.25f && it.args[2] == 4.0f){
                    it.args[1] = 0.0f
                    it.args[2] = 8.0f
                }
            }
        })
    }

    // Turn off client side flag that use server provided min/max speeds.
    if (is_20_34_or_greater) {
        ServerSideMaxSpeedFeatureFlagFingerprint.hookMethod(XC_MethodReplacement.returnConstant(false))
    }

    // region Force old playback speed.

    // Replace the speeds float array with custom speeds.

    SpeedArrayGeneratorFingerprint.hookMethod {
        val source = ::speedsFloatArrayField.field.get(null) as FloatArray
        val chunkSize = source.size
        before {
            /*
            * The method hardcoded array length (determined during compilation/obfuscation)
            * to iterate through the playback speed float values in PlayerConfigModel.
            * To bypass this constraint,
            * We divide the custom speeds into chunks matching the original array's size,
            * repeatedly populate the original static float array,
            * Invoke the original method for each chunk to transform raw floats into the expected Model objects.
            * */
            val result = customPlaybackSpeeds.asIterable().chunked(chunkSize).map { chunk ->
                chunk.forEachIndexed { index, value -> source[index] = value }
                (it.invokeOriginalMethod() as Array<*>)
            }.flatMap { it.asIterable() }

            val arr = ReflectArray.newInstance(result.first()!!.javaClass, result.size)
            result.forEachIndexed { i, v -> ReflectArray.set(arr, i, v) }

            it.result = arr
        }
    }

    // Fix restore old playback speed menu.
    // TODO

    // endregion

    // The old playback speed menu is a dialog at the bottom of the screen that cannot be dragged,
    // unlike the other menus. Let it be dragged downward to dismiss it.
    // NexAlloy: only intercept the inherited view factory for this menu.
    val menu = PlaybackSpeedOnItemClickFingerprint.method.declaringClass
    val dialog = ::oldSpeedMenuDialog.field
    ::oldSpeedMenuCreateView.hookMethod {
        after {
            if (!it.hasThrowable() && menu.isInstance(it.thisObject)) {
                it.result = CustomPlaybackSpeedPatch.onOldPlaybackSpeedMenuViewCreated(
                    dialog.get(it.thisObject) as Dialog?, it.result as View?
                )
            }
        }
    }

    // Close the unpatched playback dialog and show the custom speeds.
    addRecyclerViewTreeHook(CustomPlaybackSpeedPatch::onFlyoutMenuCreate)

    // Required to check if the playback speed menu is currently shown.
    addLithoFilter(PlaybackSpeedMenuFilter())

    // TODO Custom tap and hold 2x speed.

    // region Disable audio offload if audio pitch controls are enabled.

    // With audio offload, the device hardware decodes the audio
    // and usually does not support changing the pitch, so the selected pitch is ignored.
    AudioOffloadEnabledFingerprint.hookMethod {
        after { it.result = CustomPlaybackSpeedPatch.disableAudioOffload(it.result as Boolean) }
    }

    // endregion
}
