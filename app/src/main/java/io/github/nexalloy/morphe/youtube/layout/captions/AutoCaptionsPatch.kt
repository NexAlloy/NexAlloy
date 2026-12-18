package io.github.nexalloy.morphe.youtube.layout.captions

import app.morphe.extension.youtube.patches.captions.AutoCaptionsPatch
import app.morphe.extension.youtube.settings.preference.captions.CaptionVisibilityPreference
import app.morphe.extension.youtube.settings.preference.captions.CaptionVisibilityResetPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.ListPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.NonInteractivePreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceCategory
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceScreenPreference.Sorting
import io.github.nexalloy.morphe.youtube.insertLiteralOverride
import io.github.nexalloy.morphe.youtube.misc.playertype.PlayerTypeHook
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_30_or_greater
import io.github.nexalloy.morphe.youtube.misc.settings.PreferenceScreen
import io.github.nexalloy.morphe.youtube.shared.hookVideoStarted
import io.github.nexalloy.morphe.youtube.shared.startVideoInformerPatch
import io.github.nexalloy.morphe.youtube.video.information.VideoInformationPatch
import io.github.nexalloy.morphe.youtube.video.information.onCreateHook
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook

val AutoCaptions = patch(
    name = "Auto captions",
    description = "Adds an option to disable captions from being automatically enabled.",
) {
    dependsOn(
        VersionCheck,
        PlayerTypeHook,
        startVideoInformerPatch,
        VideoInformationPatch
    )

    PreferenceScreen.CAPTIONS.addPreferences(
        PreferenceCategory(
            key = "morphe_caption_visibility_group",
            sorting = Sorting.UNSORTED,
            preferences = setOf(
                ListPreference("morphe_auto_captions_style", tag = CaptionVisibilityPreference::class.java),
                // Known languages use the audio accepted for playback, which is hooked in 21.30+.
                // if (is_21_30_or_greater) {
                //     NonInteractivePreference(
                //         "morphe_caption_known_audio_languages",
                //         tag = KnownCaptionLanguagesPreference::class.java,
                //         selectable = true,
                //         summaryKey = "morphe_caption_known_audio_languages_summary",
                //     )
                // },
                NonInteractivePreference("morphe_caption_reset_cc",
                    tag = CaptionVisibilityResetPreference::class.java, selectable = true)
            )
        )
    )

    // TODO: Hook accepted audio formats and the playback timeline for known languages on 21.30+.
    val playerVisibility = if (is_21_30_or_greater) installCaptionPlayerScope() else null

    val reason = ::captionSelectionReasonField.field
    val forced = ::forcedCaptionTrackField.field
    val owners = ::forcedCaptionOwnerFields.fieldList
    SubtitleManagerFingerprint.hookMethod {
        before {
            val owner = owners.fold(it.thisObject) { value, field -> value?.let(field::get) }
            if (owner != null) {
                val original = forced.getBoolean(owner)
                val shown = AutoCaptionsPatch.showForcedCaptions(original)
                if (shown != original) {
                    it.setObjectExtra("forcedCaptionOwner", owner)
                    it.setObjectExtra("forcedCaptionValue", original)
                    forced.setBoolean(owner, shown)
                }
            }
        }
        after {
            it.getObjectExtra("forcedCaptionOwner")?.let { owner ->
                forced.setBoolean(owner, it.getObjectExtra("forcedCaptionValue") as Boolean)
            }
        }
    }

    SubtitleManagerFingerprint.hookMethod(scopedHook(::subtitleTrackIsDisableOptionMethod.method) {
        after {
            if (outerParam.getObjectExtra("autoCaptionsHandled") == true) return@after
            outerParam.setObjectExtra("autoCaptionsHandled", true)
            val event = outerParam.args[0]
            val selectionReason = reason.getInt(event)
            val original = it.result as Boolean
            it.result = if (playerVisibility != null) {
                playerVisibility(outerParam.thisObject, event, selectionReason, original)
            } else {
                AutoCaptionsPatch.disableAutoCaptions(selectionReason, original)
            }
        }
    })

    if (!is_21_30_or_greater) {
        // These dispatchers expose no controller. Retain the original startup window.
        installViewerCaptionCommands { _, _, _ -> AutoCaptionsPatch.shortsInFront() }
        onCreateHook(AutoCaptionsPatch::newVideoStarted)
        hookVideoStarted(AutoCaptionsPatch::videoInformationLoaded)
    }

    // Modern hosts also read the switch while constructing listeners, before a player
    // is known. Apply manual CC choices only when the owning manager selects a track.
    val muteHook = if (is_21_30_or_greater) AutoCaptionsPatch::enableMuteListener
        else AutoCaptionsPatch::disableMuteAutoCaptions
    insertLiteralOverride(45692436L, muteHook)
}
