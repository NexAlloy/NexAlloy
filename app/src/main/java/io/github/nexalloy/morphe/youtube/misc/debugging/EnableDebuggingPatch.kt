package io.github.nexalloy.morphe.youtube.misc.debugging

import android.media.MediaCodec
import android.media.MediaCrypto
import android.media.MediaFormat
import android.view.Surface
import app.morphe.extension.youtube.patches.BlackVideoLoggingPatch
import app.morphe.extension.youtube.patches.RenderNextLoggingPatch
import app.morphe.extension.youtube.patches.SavePushNotificationsPatch
import app.morphe.extension.youtube.settings.preference.SavedPushNotificationsPreference
import io.github.nexalloy.morphe.shared.misc.debugging.enableDebuggingPatch
import io.github.nexalloy.morphe.shared.misc.settings.preference.ListPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.NonInteractivePreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.youtube.misc.litho.rendernext.forceRenderNextPatch
import io.github.nexalloy.morphe.youtube.misc.litho.rendernext.hookRenderNextLayout
import io.github.nexalloy.morphe.youtube.misc.litho.rendernext.renderNextHookPatch
import io.github.nexalloy.morphe.youtube.misc.playertype.PlayerTypeHook
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_20_40_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_20_41_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_35_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_42_or_greater
import io.github.nexalloy.morphe.youtube.misc.settings.PreferenceScreen
import io.github.nexalloy.morphe.youtube.shared.observePushNotification
import io.github.nexalloy.morphe.youtube.shared.pushNotificationHookPatch
import io.github.nexalloy.morphe.youtube.video.information.VideoInformationPatch
import io.github.nexalloy.morphe.youtube.video.information.videoTimeHook
import org.luckypray.dexkit.wrap.DexMethod

val EnableDebugging = enableDebuggingPatch(
    block = {
        dependsOn(VersionCheck, pushNotificationHookPatch, renderNextHookPatch, forceRenderNextPatch, PlayerTypeHook, VideoInformationPatch)
        hookRenderNextLayout(RenderNextLoggingPatch::onRenderNextLayout)
        // NexAlloy: observers run before filters so notifications are saved before
        // the hooks of other patches can hide them.
        observePushNotification(
            SavePushNotificationsPatch::savePushNotificationBytes
        )

        videoTimeHook(BlackVideoLoggingPatch::setVideoTime)
        // Observe successful decoder calls, including both releaseOutputBuffer overloads.
        fun codecCall(signature: String, callback: (MediaCodec, Array<out Any?>) -> Unit) {
            DexMethod("Landroid/media/MediaCodec;->$signature").hookMethod {
                after { if (!it.hasThrowable()) callback(it.thisObject as MediaCodec, it.args) }
            }
        }
        codecCall("configure(Landroid/media/MediaFormat;Landroid/view/Surface;Landroid/media/MediaCrypto;I)V") { codec, args ->
            BlackVideoLoggingPatch.onDecoderConfigured(
                codec, args[0] as MediaFormat, args[1] as Surface?, args[2] as MediaCrypto?, args[3] as Int
            )
        }
        codecCall("setOutputSurface(Landroid/view/Surface;)V") { codec, args ->
            BlackVideoLoggingPatch.onDecoderSurfaceChanged(codec, args[0] as Surface)
        }
        codecCall("releaseOutputBuffer(IZ)V") { codec, args ->
            BlackVideoLoggingPatch.onDecoderFrame(codec, args[0] as Int, args[1] as Boolean)
        }
        codecCall("releaseOutputBuffer(IJ)V") { codec, args ->
            BlackVideoLoggingPatch.onDecoderFrame(codec, args[0] as Int, args[1] as Long)
        }
        codecCall("release()V") { codec, _ -> BlackVideoLoggingPatch.onDecoderReleased(codec) }
    },
    hookIndexedBooleanFeatureFlag = { is_21_42_or_greater },
    hookStringFeatureFlag = { true },
    // 20.40 has changes not worth supporting.
    hookLongFeatureFlag = { !is_20_40_or_greater || is_20_41_or_greater },
    hookDoubleFeatureFlag = { !is_20_40_or_greater || is_20_41_or_greater },
    hotFeatureFlags = {
        if (is_21_35_or_greater) listOf(::hotBooleanFeatureFlag.method, ::hotDoubleFeatureFlag.method, ::hotLongFeatureFlag.method, ::hotStringFeatureFlag.method)
        else emptyList()
    },
    preferenceScreen = PreferenceScreen.MISC,
    additionalDebugPreferences = listOf(
        ListPreference("morphe_debug_litho"),
        SwitchPreference("morphe_debug_render_next", summary = true),
        SwitchPreference("morphe_force_rendernext", summary = true),
        SwitchPreference("morphe_debug_save_push_notifications", summary = true),
        NonInteractivePreference(
            "morphe_debug_saved_push_notifications",
            tag = SavedPushNotificationsPreference::class.java,
            selectable = true
        )
    )
)
