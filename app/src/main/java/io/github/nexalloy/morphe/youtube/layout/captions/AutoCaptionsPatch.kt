package io.github.nexalloy.morphe.youtube.layout.captions

import app.morphe.extension.youtube.patches.captions.AutoCaptionsPatch
import app.morphe.extension.youtube.settings.preference.captions.CaptionChannelMemoryResetPreference
import app.morphe.extension.youtube.settings.preference.captions.CaptionVisibilityPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.ListPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.NonInteractivePreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceCategory
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceScreenPreference.Sorting
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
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
        captionsPatch,
        VersionCheck,
        PlayerTypeHook,
        startVideoInformerPatch,
        VideoInformationPatch
    )

    PreferenceScreen.CAPTIONS.addPreferences(
        PreferenceCategory(
            key = "morphe_caption_visibility_group",
            dependency = CAPTIONS_ENABLED,
            sorting = Sorting.UNSORTED,
            preferences = setOf(
                ListPreference("morphe_auto_captions_style", tag = CaptionVisibilityPreference::class.java),
                SwitchPreference("morphe_caption_channel_memory", summary = true),
                NonInteractivePreference(
                    key = "morphe_caption_channel_memory_reset",
                    tag = CaptionChannelMemoryResetPreference::class.java,
                    selectable = true
                ),
                // Known languages use the audio accepted for playback, which is hooked in 21.30+.
                // if (is_21_30_or_greater) {
                //     NonInteractivePreference(
                //         "morphe_caption_known_audio_languages",
                //         tag = KnownCaptionLanguagesPreference::class.java,
                //         selectable = true,
                //     )
                // },
            )
        )
    )

    // TODO: Hook accepted audio formats and the playback timeline for known languages on 21.30+.
    val playerScope = if (is_21_30_or_greater) installCaptionPlayerScope() else {
        val catalog = ::captionCatalog.field
        val legacy: (Any, Any?) -> CaptionPlayer? = { manager, _ ->
            CaptionPlayer(AutoCaptionsPatch.shortsInFront(), catalog = catalog.get(manager))
        }
        legacy
    }
    installViewerCaptionCommands(playerScope)

    val forced = ::forcedCaptionTrackField.field
    val owners = ::forcedCaptionOwnerFields.fieldList
    SubtitleManagerForcedTrackFingerprint.hookMethod {
        before {
            val owner = owners.fold(it.thisObject) { value, field -> value?.let(field::get) }
            if (owner != null) {
                val original = forced.getBoolean(owner)
                // Forced tracks belong to the current player, independently of the event nonce.
                val player = playerScope(it.thisObject, null) ?: return@before
                val shown = AutoCaptionsPatch.showForcedCaptions(player.shorts, original, player.channelVisibility())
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

    val reason = ::captionSelectionReasonField.field
    SubtitleManagerFingerprint.hookMethod(scopedHook(::subtitleTrackIsDisableOptionMethod.method) {
        after {
            if (it.hasThrowable() || outerParam.getObjectExtra("autoCaptionsHandled") == true) return@after
            outerParam.setObjectExtra("autoCaptionsHandled", true)
            val event = outerParam.args[0]
            val selectionReason = reason.getInt(event)
            val player = playerScope(outerParam.thisObject, event) ?: return@after
            it.result = AutoCaptionsPatch.disableAutoCaptionsForPlayer(
                player.startup, player.shorts, player.visibility(outerParam.thisObject), selectionReason, it.result as Boolean
            )
        }
    })

    if (!is_21_30_or_greater) {
        // These dispatchers expose no controller. Retain the original startup window.
        onCreateHook(AutoCaptionsPatch::newVideoStarted)
        hookVideoStarted(AutoCaptionsPatch::videoInformationLoaded)
    }

    // Modern hosts also read the switch while constructing listeners, before a player
    // is known. Apply manual CC choices only when the owning manager selects a track.
    val muteHook = if (is_21_30_or_greater) AutoCaptionsPatch::enableMuteListener
        else AutoCaptionsPatch::disableMuteAutoCaptions
    insertLiteralOverride(45692436L, muteHook)
}
