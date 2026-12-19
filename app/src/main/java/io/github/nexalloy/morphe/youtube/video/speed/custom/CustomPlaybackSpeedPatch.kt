package io.github.nexalloy.morphe.youtube.video.speed.custom

import android.app.Dialog
import android.view.View
import app.morphe.extension.youtube.patches.components.PlaybackSpeedMenuFilter
import app.morphe.extension.youtube.patches.playback.speed.CustomPlaybackSpeedPatch
import app.morphe.extension.youtube.patches.playback.speed.CustomPlaybackSpeedPatch.customPlaybackSpeeds
import de.robv.android.xposed.XC_MethodReplacement
import io.github.nexalloy.HookDsl
import io.github.nexalloy.IScopedHookCallback
import io.github.nexalloy.invokeOriginalMethod
import io.github.nexalloy.morphe.shared.misc.litho.filter.addLithoFilter
import io.github.nexalloy.morphe.shared.misc.settings.preference.InputType
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.TextPreference
import io.github.nexalloy.morphe.youtube.misc.litho.filter.LithoFilter
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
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
        LithoFilter,
        recyclerViewTreeHook,
        VersionCheck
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

    // TODO Expose morphe_speed_tap_and_hold once both player paths can override the inlined 2x comparison.
    // settingsMenuVideoSpeedGroup.add(
    //     TextPreference("morphe_speed_tap_and_hold", inputType = InputType.NUMBER_DECIMAL),
    // )

    // Override the min/max speeds that can be used.
    setOf(
        SpeedLimiterFingerprint,
        SpeedLimiterParentFingerprint
    ).forEach { fingerprint ->
        fingerprint.hookMethod(scopedHook(::clampFloatFingerprint.member) {
            before {
                if (it.args[1] == 0.25f && it.args[2] == 4.0f) {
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
        val modelType = SpeedArrayGeneratorFingerprint.method.returnType.componentType!!
        before { param ->
            // A missing player response returns YouTube's empty array.
            if (param.args[0] == null) return@before

            // YouTube builds a fixed number of speed models per call. Keep the shared array
            // unchanged outside the conversion and discard unused slots in the final batch.
            synchronized(source) {
                val original = source.copyOf()
                try {
                    val speeds = customPlaybackSpeeds
                    val models = ReflectArray.newInstance(modelType, speeds.size)
                    for (start in speeds.indices step source.size) {
                        val count = minOf(source.size, speeds.size - start)
                        speeds.copyInto(source, 0, start, start + count)
                        val batch = param.invokeOriginalMethod() as Array<*>
                        // A server-provided list bypasses the generator and reuses its model objects.
                        // For a single partial batch, check before trimming a full server list.
                        if (batch.size != source.size ||
                            (start > 0 && batch[0] === ReflectArray.get(models, 0)) ||
                            (speeds.size < source.size && batch[0] === (param.invokeOriginalMethod() as Array<*>).firstOrNull())
                        ) {
                            param.result = batch
                            return@before
                        }
                        System.arraycopy(batch, 0, models, start, count)
                    }
                    param.result = models
                } finally {
                    original.copyInto(source)
                }
            }
        }
    }

    // The playback speed item of the player settings menu shows the label of the speed in the
    // speeds of the old playback speed menu, and nothing for a speed that is not one of them.
    // NexAlloy: fill the stored label before refresh and replace direct reads of the same register.
    val label = ::playbackSpeedItemLabel.field
    fun updateLabel(item: Any, speed: Float): String? {
        val original = label.get(item) as String?
        if (original != null) return original
        CustomPlaybackSpeedPatch.setPlaybackSpeedItemSpeed(speed)
        return CustomPlaybackSpeedPatch.getPlaybackSpeedItemText(null)?.also { label.set(item, it) }
    }

    val supplyLabel: HookDsl<IScopedHookCallback>.() -> Unit = {
        before {
            if (innerDepth != 1) return@before
            val item = outerParam.getObjectExtra("speedItem") ?: return@before
            when (it.args.size) {
                0 -> if (it.thisObject !== item) return@before
                2 -> if (it.args[0] != "menu_item_playback_speed") return@before
            }
            val text = updateLabel(item, outerParam.args[1] as Float)
            if (it.args.isNotEmpty() && it.args.last() == null) it.args[it.args.lastIndex] = text
        }
    }
    val consumers = ::playbackSpeedItemLabelConsumers.dexMethodList.map { it.toMethod() to supplyLabel }
    PlaybackSpeedItemSpeedFingerprint.hookMethod(scopedHook(
        PlaybackSpeedItemTextFingerprint.method to {
            before {
                if (innerDepth == 0 && it.args[0] === outerParam.args[0]) {
                    outerParam.setObjectExtra("speedItem", it.thisObject)
                }
            }
            after {
                if (innerDepth != 0 || outerParam.getObjectExtra("speedItem") !== it.thisObject) return@after
                // The legacy menu can be detached and skip the refresh.
                if (!it.hasThrowable()) updateLabel(it.thisObject, outerParam.args[1] as Float)
                outerParam.setObjectExtra("speedItem", null)
            }
        },
        *consumers.toTypedArray()
    ))

    // Fix restore old playback speed menu.
    // TODO Bridge the old menu instance and the fragment manager used to reopen it on 21.12+.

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

    // endregion

    // Close the unpatched playback dialog and show the custom speeds.
    addRecyclerViewTreeHook(CustomPlaybackSpeedPatch::onFlyoutMenuCreate)

    // Required to check if the playback speed menu is currently shown.
    addLithoFilter(PlaybackSpeedMenuFilter())

    // region Custom tap and hold 2x speed.

    // TODO: Override the inline comparison before the float setter or playback parameters constructor.

    // endregion

    // region Duplicate tap and hold speed overlay.

    // The player keeps one overlay per key in each of its two overlay layers. Online videos add the
    // overlay that shows the speed while the player is held to the layer the app keeps across videos,
    // and saved videos played without a connection add their own to the layer cleared for each video.
    // A saved video played after an online video then shows the speed twice.
    // TODO: Filter duplicate tap and hold speed overlays at the specific overlay lookup.

    // endregion

    // region Disable audio offload if audio pitch controls are enabled.

    // With audio offload, the device hardware decodes the audio
    // and usually does not support changing the pitch, so the selected pitch is ignored.
    AudioOffloadEnabledFingerprint.hookMethod {
        after {
            if (!it.hasThrowable()) it.result = CustomPlaybackSpeedPatch.disableAudioOffload(it.result as Boolean)
        }
    }

    // endregion
}
