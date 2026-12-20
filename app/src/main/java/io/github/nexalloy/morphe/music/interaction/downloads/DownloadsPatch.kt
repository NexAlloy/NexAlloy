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
import app.morphe.extension.music.patches.downloads.ExportMenuItem
import app.morphe.extension.shared.ResourceUtils
import app.morphe.extension.shared.patches.BaseInAppDownloadsPatch
import app.morphe.extension.shared.patches.BaseInAppDownloadsPatch.StreamingDataInterface
import app.morphe.extension.shared.patches.DownloadMode
import app.morphe.extension.shared.settings.SharedYouTubeSettings
import app.morphe.extension.shared.settings.preference.ExportFolderPreference
import app.morphe.extension.shared.settings.preference.ExternalDownloaderPreference
import io.github.nexalloy.PatchExecutor
import io.github.nexalloy.ScopedHook
import io.github.nexalloy.callMethod
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.music.misc.litho.filter.lithoFilterPatch
import io.github.nexalloy.morphe.music.misc.playservice.is_9_49_or_greater
import io.github.nexalloy.morphe.music.misc.playservice.versionCheckPatch
import io.github.nexalloy.morphe.music.misc.settings.PreferenceScreen
import io.github.nexalloy.morphe.music.video.information.musicVideoInformationPatch
import io.github.nexalloy.morphe.shared.misc.downloads.FormatStreamProxy
import io.github.nexalloy.morphe.shared.misc.downloads.ResolveCommandFingerprint
import io.github.nexalloy.morphe.shared.misc.downloads.formatStreamInterfacePatch
import io.github.nexalloy.morphe.shared.misc.downloads.offlineCommandDefaultInstance
import io.github.nexalloy.morphe.shared.misc.litho.filter.addLithoFilter
import io.github.nexalloy.morphe.shared.misc.litho.relayout.lithoRelayoutPatch
import io.github.nexalloy.morphe.shared.misc.proto.GeneratedRegistryFingerprint
import io.github.nexalloy.morphe.shared.misc.proto.ProtobufClassParseByteArrayFingerprint
import io.github.nexalloy.morphe.shared.misc.proto.ProtobufClassParseByteArrayWithRegistryFingerprint
import io.github.nexalloy.morphe.shared.misc.settings.preference.ListPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.NonInteractivePreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.TextPreference
import io.github.nexalloy.morphe.shared.misc.textcomponent.hookSpannableStringResult
import io.github.nexalloy.morphe.shared.misc.textcomponent.textComponentPatch
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook
import java.lang.reflect.Method

internal val downloadsPatch = patch(
    name = "Downloads",
    description = "Adds support to download songs, albums, and playlists using the in-app " +
            "download button, either inside YouTube Music or with an external downloader app, " +
            "and exports songs and videos saved by the app to the device.",
) {
    dependsOn(
        textComponentPatch,
        lithoFilterPatch,
        lithoRelayoutPatch,
        musicVideoInformationPatch,
        formatStreamInterfacePatch,
        versionCheckPatch,
    )

    PreferenceScreen.DOWNLOADS.addPreferences(
        ListPreference(
            "morphe_download_mode",
            entriesKey = "nexalloy_music_download_mode_entries",
            entryValuesKey = "nexalloy_music_download_mode_entry_values"
        ),
        SwitchPreference("morphe_music_sync_in_app_downloads", summary = true),
        SwitchPreference("morphe_download_force_4k", summary = true),
        NonInteractivePreference(
            "morphe_export_download_folder",
            summaryKey = null,
            tag = ExportFolderPreference::class.java,
            selectable = true
        ),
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
    val parse = protoParser()
    val commandDefault = ::offlineCommandDefaultInstance.field.get(null)!!
    val parseCommand: (ByteArray) -> Any = { bytes -> parse(commandDefault, bytes) }

    // NexAlloy: native menus dispatch on the same thread without an Elements sender view.
    val menuClick = ScopedHook()
    MenuItemClickFingerprint.hookMethod(menuClick)

    // Replace premium upsell and offline commands in CommandResolver with native OfflineCommand
    // so songs, albums, and playlists are saved directly by YouTube Music's offline engine.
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

    // Unlock the offlineability of the songs, albums and playlists the endpoints save.
    val videoOfflineabilityDefault = ::musicVideoOfflineabilityDefaultInstance.field.get(null)!!
    MusicOfflineVideoEndpointFingerprint.hookMethod(scopedHook(::musicOfflineVideoSaveMethod.method) {
        before {
            BaseInAppDownloadsPatch.unlockOfflineability(it.args[1])?.let { bytes ->
                it.args[1] = parse(videoOfflineabilityDefault, bytes)
            }
        }
    })

    val playlistOfflineabilityDefault = ::musicPlaylistOfflineabilityDefaultInstance.field.get(null)!!
    SaveOfflinePlaylistCallFingerprint.hookMethod(scopedHook(::musicOfflinePlaylistSaveMethod.method) {
        before {
            BaseInAppDownloadsPatch.unlockOfflineability(it.args[1])?.let { bytes ->
                it.args[1] = parse(playlistOfflineabilityDefault, bytes)
            }
        }
    })

    // Save the track instead of showing the Premium upsell of the offline upsell endpoint.
    val upsellCommandField = ::musicOfflineUpsellCommandField.field
    val upsellDefault = ::musicOfflineUpsellDefaultInstance.field.get(null)!!
    MusicOfflineUpsellResponseFingerprint.hookMethod {
        before {
            val command = upsellCommandField.get(it.thisObject)
            val bytes = DownloadsPatch.replaceOfflineUpsell(command, it.args[0]) ?: return@before
            it.args[0] = parse(upsellDefault, bytes)
        }
    }

    // Save the track with streams of another client, if the server declines to save the track.
    if (is_9_49_or_greater) {
        hookDeclinedOfflinePlayerResponse(
            MusicOfflinePlayerResponseFingerprint,
            ::musicOfflinePlayerResponseFetchMethodModern.method,
            ::musicPlayerResponseGetterModern.method,
            ::musicPlayerResponseModelFromBytesModern.method,
        )
    } else {
        hookDeclinedOfflinePlayerResponse(
            MusicOfflinePlayerResponseLegacyFingerprint,
            ::musicOfflinePlayerResponseFetchMethodLegacy.method,
            ::musicPlayerResponseGetterLegacy.method,
            ::musicPlayerResponseModelFromBytesLegacy.method,
        )
    }

    // Keep saved tracks playable if the server disables them during background policy refreshes.
    val offlineStateDefault = ::musicOfflineStateDefaultInstance.field.get(null)!!
    ::musicUpdateOfflineVideoPolicyMethods.dexMethodList.forEach { method ->
        method.hookMethod {
            before {
                BaseInAppDownloadsPatch.replaceDisabledOfflineState(it.args[2])?.let { bytes ->
                    it.args[2] = parse(offlineStateDefault, bytes)
                }
            }
        }
    }

    // region Download qualities.

    // Offer up to 2160p on every screen, and label the qualities above 1080p.
    MusicOfflineSettingsConstructorFingerprint.hookMethod {
        before {
            it.args[2] = BaseInAppDownloadsPatch.getMaxDownloadQualityHeight(it.args[2] as Int)
        }
    }
    MusicFormatTypeLabelFingerprint.hookMethod {
        before {
            val label = BaseInAppDownloadsPatch.getDownloadQualityLabel(it.args[0])
            if (label != 0) it.result = label
        }
    }

    // The media quality setting offers only the qualities the app lists for the device.
    // Replace the entries after the app builds them so every quality is offered in-app.
    val peer = ::musicOfflineSettingsPeer.method
    val qualityPreference = ::musicDownloadQualityPreference.field
    val qualityEntriesMethod = ::musicDownloadQualityEntriesMethod.method
    val qualityEntryValuesField = ::musicDownloadQualityEntryValuesField.field
    val qualityLabelMethod = MusicFormatTypeLabelFingerprint.method
    val qualityValueMethod = MusicFormatTypeValueFingerprint.method
    val qualityScope = ScopedHook { outer ->
        if (!outer.hasThrowable() &&
            SharedYouTubeSettings.DOWNLOAD_MODE.get() == DownloadMode.IN_APP
        ) {
            val original = outer.getObjectExtra("offlineQualityFormats") as? List<*> ?: return@ScopedHook
            val preference = qualityPreference.get(peer.invoke(outer.thisObject)) ?: return@ScopedHook
            val formatTypes = DownloadsPatch.getDownloadQualityFormatTypes(original)
            if (formatTypes === original) return@ScopedHook
            val entries = Array<CharSequence>(formatTypes.size) { index ->
                val formatType = formatTypes[index]
                when ((formatType as? Enum<*>)?.name) {
                    "HD_1440" -> ResourceUtils.getString("morphe_offline_video_quality_1440p") ?: ""
                    "HD_2160" -> ResourceUtils.getString("morphe_offline_video_quality_2160p") ?: ""
                    else -> {
                        val label = qualityLabelMethod.invoke(null, formatType) as Int
                        if (label == -1) "" else ResourceUtils.getString(label) ?: ""
                    }
                }
            }
            val entryValues = Array<CharSequence>(formatTypes.size) { index ->
                (qualityValueMethod.invoke(null, formatTypes[index], -1) as Int).toString()
            }

            qualityEntriesMethod.invoke(preference, entries)
            qualityEntryValuesField.set(preference, entryValues)
        }
    }
    // The host calls the label mapper once per element of its selected video list.
    qualityScope.hookInnerMethod(qualityLabelMethod, before = {
        @Suppress("UNCHECKED_CAST")
        val formats = outerParam.getObjectExtra("offlineQualityFormats") as? MutableList<Any>
            ?: mutableListOf<Any>().also { outerParam.setObjectExtra("offlineQualityFormats", it) }
        formats.add(it.args[0])
    }, after = {})
    MusicDownloadQualitySettingFingerprint.hookMethod(qualityScope)

    // Log the download qualities that are not available, and optionally save 1440p and 2160p
    // even if the device or server checks of the app rule out their streams.
    // The audio stream of a download is matched to the container of the video stream,
    // so the download can be exported as one file.
    val formatStreams = ::musicStreamingDataFormatStreamsField.field
    MusicDownloadStreamPairFingerprint.hookMethod(scopedHook(::musicDownloadFormatPairConstructor.constructor) {
        before {
            val data = outerParam.args[0] ?: return@before
            val quality = outerParam.args[2] as Int
            val audioOnly = outerParam.args[5] as Boolean
            val streamingData = StreamingDataInterface {
                (formatStreams.get(data) as? List<*>)?.filterNotNull()?.map(::FormatStreamProxy)
                    ?: emptyList()
            }

            val video = it.args[0]?.let(::FormatStreamProxy)
            val selectedVideo = DownloadsPatch.selectDownloadVideoStream(
                video, quality, streamingData, audioOnly
            )
            (selectedVideo as? FormatStreamProxy)?.let { stream -> it.args[0] = stream.stream }

            val audio = it.args[1]?.let(::FormatStreamProxy)
            val selectedAudio = DownloadsPatch.selectDownloadAudioStream(
                audio, selectedVideo, streamingData
            )
            (selectedAudio as? FormatStreamProxy)?.let { stream -> it.args[1] = stream.stream }
        }
    })

    // endregion

    // region Export to device.

    // Add the export items to the menus of the songs and videos the app saved.
    addExportMenuItems()

    // endregion

    hookInAppDownloadState(parseCommand)
}

private fun PatchExecutor.hookDeclinedOfflinePlayerResponse(
    fingerprint: Fingerprint,
    fetchMethod: Method,
    getterMethod: Method,
    fromBytesMethod: Method,
) {
    fingerprint.hookMethod(scopedHook(fetchMethod) {
        after {
            if (it.hasThrowable()) return@after
            val model = it.result ?: return@after
            val response = getterMethod.invoke(model)
            val bytes = DownloadsPatch.replaceDeclinedOfflinePlayerResponse(response, false)
                ?: return@after
            // The response time, used for the expiration of the stream urls.
            val replacement = fromBytesMethod.invoke(null, bytes, System.currentTimeMillis())
            if (replacement != null) it.result = replacement
        }
    })
}

/** Adds the export items to the menus of the songs and videos the app saved. */
private fun PatchExecutor.addExportMenuItems() {
    val menu = ::menuRendererField.field
    val defaultItem = ::menuItemDefaultInstance.field.get(null)!!
    val parseFrom = ProtobufClassParseByteArrayFingerprint.method
    val addItem = ::addMenuItemMethod.method
    MusicMenuBottomSheetItemsFingerprint.hookMethod {
        after {
            if (it.hasThrowable()) return@after
            val items = it.result ?: return@after
            for (bytes in ExportMenuItem.getExportMenuItems(menu.get(it.thisObject))) {
                addItem.invoke(items, parseFrom.invoke(null, defaultItem, bytes))
            }
        }
    }

    // The items have no command, so the app only closes the menu when one is clicked.
    val item = ::menuItemField.field
    MenuItemClickFingerprint.hookMethod {
        before { ExportMenuItem.onMenuItemClick(item.get(it.thisObject)) }
    }
}

internal fun PatchExecutor.offlineCommandParser(): (ByteArray) -> Any {
    val parse = protoParser()
    val commandDefault = ::offlineCommandDefaultInstance.field.get(null)!!
    return { bytes -> parse(commandDefault, bytes) }
}

private fun PatchExecutor.protoParser(): (Any, ByteArray) -> Any {
    val parseFrom = ProtobufClassParseByteArrayWithRegistryFingerprint.method
    val registry = GeneratedRegistryFingerprint.method.invoke(null)
    return { defaultInstance, bytes -> parseFrom.invoke(null, defaultInstance, bytes, registry)!! }
}
