/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/1837
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.layout.flyout

import app.morphe.extension.youtube.patches.AddToQueuePatch
import app.morphe.extension.youtube.patches.LocalQueuePatch
import io.github.nexalloy.morphe.setExtensionIsPatchIncluded
import io.github.nexalloy.morphe.shared.misc.settings.preference.ListPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.noTitleUnsortedPreferenceCategory
import io.github.nexalloy.morphe.youtube.layout.hide.general.ContextualMenuItemBuilderOnClickFingerprint
import io.github.nexalloy.morphe.youtube.layout.hide.general.contextualMenuItemMessageField
import io.github.nexalloy.morphe.youtube.layout.playlistautoplay.navigationIntentHook
import io.github.nexalloy.morphe.youtube.layout.playlistautoplay.nextPlayerControl
import io.github.nexalloy.morphe.youtube.layout.playlistautoplay.previousPlayerControl
import io.github.nexalloy.morphe.youtube.misc.auth.authHookPatch
import io.github.nexalloy.morphe.youtube.misc.loadvideo.loadVideoHookPatch
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_05_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_15_or_greater
import io.github.nexalloy.morphe.youtube.misc.settings.PreferenceScreen
import io.github.nexalloy.morphe.youtube.video.information.VideoInformationPatch
import io.github.nexalloy.morphe.youtube.video.information.playerStatusOverrideHook
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook

val addToQueuePatch = patch(
    name = "Add to queue",
    description = "Overrides the feed flyout 'Play next in queue' with the Morphe video queue."
) {
    dependsOn(flyoutPatch, authHookPatch, loadVideoHookPatch, VideoInformationPatch)

    PreferenceScreen.FEED_VIDEO_MENU.addPreferences(
        noTitleUnsortedPreferenceCategory(
            // The native queue requires 21.16+.
            // if (is_21_15_or_greater) {
            //     ListPreference("morphe_queue_type")
            // } else {
            ListPreference(
                key = "morphe_queue_type",
                entriesKey = "morphe_queue_type_legacy_entries",
                entryValuesKey = "morphe_queue_type_legacy_entry_values"
            ),
            // }
            // SwitchPreference("morphe_native_queue_fetch_on_scroll", summary = true),
            // SwitchPreference("morphe_native_queue_thumbnail_button", summary = true),
            // SwitchPreference("morphe_native_queue_thumbnail_swap_actions", summary = true)
        )
    )

    // TODO: Port the native playlist queue engine and paging before exposing its options.
    // Background Next also needs the notification service navigator and playback wrapper
    // to attach the local queue. Until then the extension defers playback until resume.
    val runnableField = ::feedFlyoutButtonRunnableField.field
    fun replaceRunnable(menuItem: Any?) {
        if (runnableField.declaringClass.isInstance(menuItem)) {
            runnableField.set(menuItem, AddToQueuePatch.replaceButtonRunnable(runnableField.get(menuItem) as Runnable?))
        }
    }

    // NexAlloy: the initializer returns Optional.of(item) directly. Unwrap its result
    // here instead of intercepting every Optional.of in the process.
    val resultType = FeedFlyoutButtonsInitializerFingerprint.method.returnType
    if (resultType.name == "j\$.util.Optional") {
        val orElse = resultType.getMethod("orElse", Any::class.java)
        FeedFlyoutButtonsInitializerFingerprint.hookMethod {
            after {
                if (!it.hasThrowable() && it.result != null) replaceRunnable(orElse.invoke(it.result, null))
            }
        }
    } else {
        // Older builds use a different wrapper with no stable accessor.
        FeedFlyoutButtonsInitializerFingerprint.hookMethod(scopedHook(::feedFlyoutMenuItemOptionalMethod.method) {
            before { replaceRunnable(it.args[0]) }
        })
    }

    val messageField = ::contextualMenuItemMessageField.field
    val getSubMessage = ::getSubMessageReference.method
    val enumIntField = ::enumIntField.field
    val enumMethodCall = ::enumMethodCall.method
    ContextualMenuItemBuilderOnClickFingerprint.hookMethod {
        before {
            val message = messageField.get(it.thisObject)
            if (!getSubMessage.parameterTypes.single().isInstance(message)) return@before
            val buttonInfo = getSubMessage(null, message)
            val buttonName = (enumMethodCall(null, enumIntField.get(buttonInfo)) as Enum<*>).name
            if (AddToQueuePatch.replaceOnItemClick(buttonName)) {
                it.result = null
            }
        }
    }

    if (!is_21_05_or_greater) {
        FeedFlyoutButtonsInitializerOnItemClickFingerprint.hookMethod {
            before {
                if (AddToQueuePatch.replaceOnItemClick(it.args[2] as Int)) {
                    it.result = null
                }
            }
        }
    }

    // Morphe installs these player controls with the native playlist queue on 21.15+.
    if (is_21_15_or_greater) {
        ::nextPlayerControl.hookMethod {
            before { if (LocalQueuePatch.onPlayerControlPressed(true)) it.result = null }
        }
        ::previousPlayerControl.hookMethod {
            before { if (LocalQueuePatch.onPlayerControlPressed(false)) it.result = null }
        }
    }

    navigationIntentHook(LocalQueuePatch::shouldCancelNavigation, includePlayerButtons = true)

    playerStatusOverrideHook(LocalQueuePatch::shouldCancelEndOfVideo)

    LocalQueueOnUserLeaveHintFingerprint.hookMethod {
        before { LocalQueuePatch.onUserLeaveHint() }
    }

    setExtensionIsPatchIncluded(AddToQueuePatch::class.java)
}
