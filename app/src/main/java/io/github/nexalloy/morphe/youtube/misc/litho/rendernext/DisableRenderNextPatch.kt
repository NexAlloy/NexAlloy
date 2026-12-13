package io.github.nexalloy.morphe.youtube.misc.litho.rendernext

import app.morphe.extension.youtube.patches.DisableRenderNextPatch
import de.robv.android.xposed.XC_MethodReplacement
import io.github.nexalloy.hookMethod
import io.github.nexalloy.morphe.youtube.insertLiteralOverride
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_20_29_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_35_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_46_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_49_or_greater
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook

/**
 * RenderNext (ElementsView) renders CSS-styled elements that Litho cannot style.
 * Keep the server choice for those elements, both in the proto and in the config.
 */
val disableRenderNextPatch = patch(
    description = "Disables RenderNext, so the app is rendered with Litho.",
) {

    dependsOn(VersionCheck)

    // Do not provide ElementsServices to the section list, required to convert Litho components.
    // 21.49+ never provides ElementsServices to the section list.
    if (!is_21_49_or_greater) insertLiteralOverride(45661418L)

    // Do not present elements with RenderNext, even if the server enables it.
    // An element is RenderNext if the enablement check of its proto
    // or the RenderNext field of its config is true.
    // The elements styled with CSS keep the check, as Litho cannot style them, and they are
    // presented with RenderNext as the stock app does.
    val enablementCheck = RenderNextEnablementCheckFingerprint.method
    if (enablementCheck.parameterTypes.first() == ByteArray::class.java) {
        enablementCheck.hookMethod {
            before {
                it.args[0] = DisableRenderNextPatch.getRenderNextCheckElement(it.args[0] as ByteArray?)
            }
        }
    } else {
        val bytesField = ::renderNextReaderBytesField.field
        enablementCheck.hookMethod {
            before {
                val reader = it.args[0]
                if (!bytesField.declaringClass.isInstance(reader)) return@before
                val bytes = bytesField.get(reader) as? ByteArray ?: return@before
                // The stock check returns false for the empty element returned by the helper.
                if (DisableRenderNextPatch.getRenderNextCheckElement(bytes) !== bytes) {
                    it.result = false
                }
            }
        }
    }

    // Every read of the config field decides if an element is RenderNext,
    // and the field is kept only for the elements styled with CSS.
    val configParentField = ::RenderNextConfigParentField.field
    val configField = ::RenderNextConfigField.field
    ::RenderNextConfigFieldReadFingerprint.dexMethodList.forEach {
        it.hookMethod {
            before {
                val element = it.args[0] ?: return@before
                val config = configParentField.get(element) ?: return@before
                val enabled = configField.getBoolean(config)
                if (enabled && !DisableRenderNextPatch.isRenderNextConfigEnabled(enabled, element)) {
                    // NexAlloy: limit the override to the reader instead of changing the saved config.
                    it.setObjectExtra("renderNextConfig", config)
                    configField.setBoolean(config, false)
                }
            }
            after {
                val config = it.getObjectExtra("renderNextConfig") ?: return@after
                configField.setBoolean(config, true)
            }
        }
    }

    if (is_20_29_or_greater && !is_21_49_or_greater) {
        // Do not convert Litho components to RenderNext.
        // 21.49+ no longer converts them.
        RenderNextTemplateCheckFingerprint.hookMethod(XC_MethodReplacement.returnConstant(false))
    }

    if (is_21_35_or_greater) {
        // Do not open Home with the page fragment, which renders the whole page with RenderNext.
        PageFragmentRouteFingerprint.hookMethod(scopedHook(::pageFragmentRouteFlagMethod.method) {
            after {
                if (it.args[0] == 1073830434) it.result = false
            }
        })
    }

    if (is_21_46_or_greater) {
        // Do not send the Elements runtime metadata with the requests. With it, the server sends
        // elements materialized by the app from a component template, which can style them with
        // CSS that Litho cannot style.
        // NexAlloy: The metadata provider returns null when its flag is false.
        ElementsRuntimeMetadataFingerprint.hookMethod(XC_MethodReplacement.returnConstant(null))
    }
}
