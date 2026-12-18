/*
 * Copyright 2026 Morphe.
 *
 * https://github.com/MorpheApp/morphe-patches/pull/3905
 * https://github.com/MorpheApp/morphe-patches/pull/4890
 * https://github.com/MorpheApp/morphe-patches/pull/4909
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 */

package io.github.nexalloy.morphe.music.interaction.downloads

import app.morphe.extension.music.patches.DownloadsPatch
import app.morphe.extension.music.patches.components.PlaylistPageFilter
import app.morphe.extension.music.patches.components.SongMenuFilter
import app.morphe.extension.shared.patches.DownloadMode
import app.morphe.extension.shared.settings.SharedYouTubeSettings
import app.morphe.extension.shared.settings.preference.ExternalDownloaderPreference
import io.github.nexalloy.ScopedHook
import io.github.nexalloy.callMethod
import io.github.nexalloy.morphe.music.misc.litho.filter.lithoFilterPatch
import io.github.nexalloy.morphe.music.misc.settings.PreferenceScreen
import io.github.nexalloy.morphe.music.video.information.musicVideoInformationPatch
import io.github.nexalloy.morphe.shared.misc.downloads.ResolveCommandFingerprint
import io.github.nexalloy.morphe.shared.misc.downloads.offlineCommandDefaultInstance
import io.github.nexalloy.morphe.shared.misc.litho.filter.addLithoFilter
import io.github.nexalloy.morphe.shared.misc.litho.relayout.lithoRelayoutPatch
import io.github.nexalloy.morphe.shared.misc.proto.GeneratedRegistryFingerprint
import io.github.nexalloy.morphe.shared.misc.proto.ProtobufClassParseByteArrayWithRegistryFingerprint
import io.github.nexalloy.morphe.shared.misc.settings.preference.ListPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.TextPreference
import io.github.nexalloy.morphe.shared.misc.textcomponent.hookSpannableStringResult
import io.github.nexalloy.morphe.shared.misc.textcomponent.textComponentPatch
import io.github.nexalloy.patch

internal val downloadsPatch = patch(
    name = "Downloads",
    description = "Uses the Download button for songs, albums and playlists in YouTube Music " +
            "or with an external downloader. Shows downloaded songs in menus."
) {
    dependsOn(textComponentPatch, lithoFilterPatch, lithoRelayoutPatch, musicVideoInformationPatch)

    PreferenceScreen.DOWNLOADS.addPreferences(
        ListPreference(
            "morphe_download_mode",
            entriesKey = "nexalloy_music_download_mode_entries",
            entryValuesKey = "nexalloy_music_download_mode_entry_values"
        ),
        SwitchPreference("morphe_music_sync_in_app_downloads", summary = true),
        // TODO: Add the quality picker and stream pairing before offering higher resolutions.
        // SwitchPreference("morphe_download_force_4k", summary = true),
        // TODO: Add the export menu to the downloads list before offering export to documents.
        // exportDownloadFolderPreference(),
        SwitchPreference("morphe_external_downloader_menu", summary = true),
        TextPreference("morphe_external_downloader_name", tag = ExternalDownloaderPreference::class.java)
    )

    // Captures the localized download button label, and marks the Download labels of menus.
    hookSpannableStringResult(DownloadsPatch::onLithoTextLoaded)

    // Finds the song of a menu, and the playlist or album of a page.
    addLithoFilter(SongMenuFilter())
    addLithoFilter(PlaylistPageFilter())

    // The module and host use separate protobuf implementations.
    DownloadsPatch.setMessageSerializer { it.callMethod("toByteArray") as ByteArray }
    val parseFrom = ProtobufClassParseByteArrayWithRegistryFingerprint.method
    val registry = GeneratedRegistryFingerprint.method.invoke(null)
    val commandDefault = ::offlineCommandDefaultInstance.field.get(null)!!
    fun parseCommand(bytes: ByteArray): Any = parseFrom.invoke(null, commandDefault, bytes, registry)!!

    // NexAlloy: native menus dispatch on the same thread without an Elements sender view.
    val menuClick = ScopedHook()
    MenuItemClickFingerprint.hookMethod(menuClick)

    // Resolve the selected download action through Music's own offline engine.
    // Leave stream requests, download eligibility and offline playback policies to Music.
    ResolveCommandFingerprint.hookMethod {
        before {
            // A setting imported from YouTube can refer to the unsupported export mode.
            if (SharedYouTubeSettings.DOWNLOAD_MODE.get() == DownloadMode.EXPORT) return@before
            val command = DownloadsPatch.replaceDownloadCommand(
                it.args[0], it.args[1] as? Map<*, *>, menuClick.outerParam.get() != null
            ) ?: return@before
            if (command.isEmpty()) it.result = null
            else it.args[0] = parseCommand(command)
        }
    }

    hookInAppDownloadState(::parseCommand)
}
