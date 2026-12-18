package io.github.nexalloy.morphe.youtube.video.quality

import app.morphe.extension.youtube.patches.playback.quality.HidePremiumVideoQualityPatch
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.youtube.shared.VideoQualityClass
import io.github.nexalloy.morphe.youtube.video.information.VideoInformationPatch
import io.github.nexalloy.morphe.youtube.video.information.VideoQualityProxy
import io.github.nexalloy.patch
import java.lang.reflect.Array as ReflectArray

internal val hidePremiumVideoQualityPatch = patch {
    dependsOn(VideoInformationPatch)

    settingsMenuVideoQualityGroup.add(
        SwitchPreference("morphe_hide_premium_video_quality")
    )

    // Class name is obfuscated in 21.02+
    val qualityClass = ::VideoQualityClass.clazz
    val parameters = CurrentVideoFormatConstructorFingerprint.constructor.parameterTypes
    val index = parameters.indices.single { parameters[it].componentType == qualityClass }
    CurrentVideoFormatConstructorFingerprint.hookMethod {
        before {
            val qualities = it.args[index] as? Array<*> ?: return@before
            val proxies = qualities.map { quality -> quality?.let(::VideoQualityProxy) }.toTypedArray()
            val filtered = HidePremiumVideoQualityPatch.hidePremiumVideoQuality(proxies)
            if (filtered.size == qualities.size) return@before

            // The app stores the constructor argument directly. Preserve its original array type.
            val result = ReflectArray.newInstance(qualityClass, filtered.size)
            filtered.forEachIndexed { i, proxy -> ReflectArray.set(result, i, (proxy as VideoQualityProxy).quality) }
            it.args[index] = result
        }
    }
}
