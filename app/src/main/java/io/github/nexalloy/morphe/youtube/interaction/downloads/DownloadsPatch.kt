package io.github.nexalloy.morphe.youtube.interaction.downloads

import android.net.Uri
import app.morphe.extension.shared.patches.BaseInAppDownloadsPatch.StreamingDataInterface
import app.morphe.extension.shared.patches.DownloadMode
import app.morphe.extension.shared.settings.SharedYouTubeSettings
import app.morphe.extension.shared.settings.preference.ExportFolderPreference
import app.morphe.extension.shared.settings.preference.ExternalDownloaderPreference
import app.morphe.extension.shared.spoof.SpoofVideoStreamsPatch
import app.morphe.extension.shared.spoof.requests.StreamingDataRequest
import app.morphe.extension.youtube.patches.DownloadsPatch
import app.morphe.extension.youtube.patches.InAppDownloadsPatch
import app.morphe.extension.youtube.settings.preference.DownloadAudioLanguagePreference
import app.morphe.extension.youtube.videoplayer.ExportDownloadButton
import app.morphe.extension.youtube.videoplayer.ExternalDownloadButton
import app.morphe.extension.youtube.videoplayer.PlayerButton
import app.morphe.extension.youtube.videoplayer.ShortsDownloadButton
import de.robv.android.xposed.XC_MethodReplacement.returnConstant
import io.github.nexalloy.ScopedHook
import io.github.nexalloy.callMethod
import io.github.nexalloy.hookMethod
import io.github.nexalloy.morphe.setExtensionIsPatchIncluded
import io.github.nexalloy.morphe.shared.misc.downloads.FormatStreamProxy
import io.github.nexalloy.morphe.shared.misc.downloads.ResolveCommandFingerprint
import io.github.nexalloy.morphe.shared.misc.downloads.formatStreamInterfacePatch
import io.github.nexalloy.morphe.shared.misc.downloads.offlineCommandDefaultInstance
import io.github.nexalloy.morphe.shared.misc.proto.parseWithRegistry
import io.github.nexalloy.morphe.shared.misc.proto.hookElement
import io.github.nexalloy.morphe.shared.misc.request.buildRequestPatch
import io.github.nexalloy.morphe.shared.misc.request.hookBuildRequest
import io.github.nexalloy.morphe.shared.misc.settings.preference.ListPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.NonInteractivePreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceCategory
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceScreenPreference.Sorting
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.TextPreference
import io.github.nexalloy.morphe.shared.misc.spoof.plainStreamRequestsPatch
import io.github.nexalloy.morphe.youtube.layout.flyout.flyoutPatch
import io.github.nexalloy.morphe.youtube.misc.auth.authHookPatch
import io.github.nexalloy.morphe.youtube.misc.commandrouter.commandRouterHookPatch
import io.github.nexalloy.morphe.youtube.misc.navigation.addBrowseIdHook
import io.github.nexalloy.morphe.youtube.misc.navigation.browseIdHookPatch
import io.github.nexalloy.morphe.youtube.misc.playercontrols.addPlayerTopButton
import io.github.nexalloy.morphe.youtube.misc.playercontrols.playerTopButtonsPatch
import io.github.nexalloy.morphe.youtube.misc.proto.elementProtoParserHookPatch
import io.github.nexalloy.morphe.youtube.misc.settings.PreferenceScreen
import io.github.nexalloy.morphe.youtube.video.information.VideoInformationPatch
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook
import org.luckypray.dexkit.wrap.DexMethod

val Downloads = patch(
    name = "Downloads",
    description = "Adds support to download videos with an external downloader app " +
            "using the in-app download button or a video player action button, " +
            "adds an option to download videos in-app, and exports saved videos to the device.",
) {
    dependsOn(
        playerTopButtonsPatch,
        VideoInformationPatch,
        formatStreamInterfacePatch,
        buildRequestPatch,
        plainStreamRequestsPatch,
        authHookPatch,
        elementProtoParserHookPatch,
        flyoutPatch,
        commandRouterHookPatch,
        browseIdHookPatch,
    )

    PreferenceScreen.DOWNLOADS.addPreferences(
        ListPreference("morphe_download_mode"),
        // TODO: Port the video stream selector and content length lookup before forcing 4K.
        // SwitchPreference("morphe_download_force_4k", summary = true),
        ListPreference(
            "morphe_download_audio_language",
            tag = DownloadAudioLanguagePreference::class.java,
            entriesKey = null,
            entryValuesKey = null,
        ),
        // TODO: Show the download quality note when Spoof device dimensions is ported.
        // NonInteractivePreference("morphe_download_quality_about", tag = DownloadQualityAboutPreference::class.java),
        NonInteractivePreference(
            "morphe_export_download_folder",
            summaryKey = null,
            tag = ExportFolderPreference::class.java,
            selectable = true
        ),
        TextPreference(
            "morphe_external_downloader_name",
            tag = ExternalDownloaderPreference::class.java
        ),
        SwitchPreference("morphe_external_downloader_quick_menu", summary = true),
        SwitchPreference("morphe_external_downloader_mark_watched", summary = true),
        PreferenceCategory(
            key = "morphe_external_downloader_buttons_category",
            titleKey = "morphe_buttons_category_title",
            sorting = Sorting.UNSORTED,
            preferences = setOf(
                SwitchPreference("morphe_external_downloader_overlay_button", summary = true),
                SwitchPreference("morphe_feed_download_flyout_button", summary = true),
                SwitchPreference("morphe_shorts_download_flyout_button", summary = true)
            )
        )
    )

    addPlayerTopButton(PlayerButton.EXTERNAL_DOWNLOAD, ExternalDownloadButton::initializeTopButton)

    // Use the selected download mode for saves. Other actions still reach the native downloader.
    OfflineVideoEndpointFingerprint.hookMethod {
        before {
            val action = it.args[3] as? Enum<*> ?: return@before
            if (DownloadsPatch.inAppDownloadButtonOnClick(it.args[2] as String, action)) {
                it.result = null
            }
        }
    }

    setExtensionIsPatchIncluded(DownloadsPatch::class.java)
    setExtensionIsPatchIncluded(ShortsDownloadButton::class.java)
    setExtensionIsPatchIncluded(ExportDownloadButton::class.java)

    // Commands run by the extension have no interaction logger.
    InAppDownloadsPatch::class.java.getDeclaredMethod("getNoOpInteractionLogger")
        .hookMethod(returnConstant(::noOpInteractionLogger.field.get(null)))

    // Open the external downloader with the playlist link, instead of saving the playlist.
    OfflinePlaylistEndpointFingerprint.hookMethod {
        before {
            if (DownloadsPatch.offlinePlaylistEndpointOnClick(it.args[2] as String, it.args[3] as Enum<*>)) {
                it.result = null
            }
        }
    }

    // Add the Download button to the playlist page headers, which only Premium accounts get.
    hookElement(InAppDownloadsPatch::addPlaylistDownloadButton)

    // Show Background & downloads settings before any video has been saved.
    val categoryClass = OfflineSettingCategoryFromProtoFingerprint.method.returnType
    val categoryFromProto = OfflineSettingCategoryFromProtoFingerprint.method
    val categoryDefault = ::offlineSettingCategoryDefaultInstance.field.get(null)
    SettingCategoriesFingerprint.hookMethod {
        after {
            val categories = it.result as List<*>
            if (InAppDownloadsPatch.needsOfflineSettingCategory(categories, categoryClass)) {
                it.result = categories + categoryFromProto.invoke(null, categoryDefault)
            }
        }
    }
    OfflineSettingsConstructorFingerprint.hookMethod {
        before { it.args[2] = InAppDownloadsPatch.getMaxDownloadQualityHeight(it.args[2] as Int) }
    }
    val copyFormats = ::copyOfflineFormatListMethod.method
    OfflineSettingCategoryConstructorFingerprint.hookMethod {
        before {
            it.args[0] = InAppDownloadsPatch.isFullHdFormatOptionAvailable(it.args[0] as Boolean)
            it.args[2] = InAppDownloadsPatch.unlockOfflineSetting(it.args[2] as Boolean)
            val formats = InAppDownloadsPatch.getDownloadQualityFormatTypes(it.args[4] as List<*>, it.args[6])
            it.args[4] = copyFormats.invoke(null, formats)
        }
    }
    FormatTypeLabelFingerprint.hookMethod {
        before {
            val label = InAppDownloadsPatch.getDownloadQualityLabel(it.args[0])
            if (label != 0) it.result = label
        }
    }
    // TODO: Set ShowActionSheetCommand's skip-collapsed field at the download picker command write.
    // TODO: Port OfflinePlaybackWorker.patch_setDownloadStartTime from OfflineDownloadResume.kt.

    // region In-app downloads.

    // The same constructor also pairs cached and finalized streams. Wait for fresh selection.
    val formatStreams = ::downloadFormatStreamsField.field
    DownloadTransferStreamsFingerprint.hookMethod(scopedHook(
        ::downloadSelectedVideoFormatsMethod.method to {
            after {
                if (!it.hasThrowable()) outerParam.setObjectExtra("pairingNewDownloadFormats", true)
            }
        },
        ::downloadFormatPairConstructor.constructor to {
            before {
                if (outerParam.getObjectExtra("pairingNewDownloadFormats") != true) return@before
                outerParam.setObjectExtra("pairingNewDownloadFormats", false)
                if (SharedYouTubeSettings.DOWNLOAD_MODE.get() != DownloadMode.IN_APP) return@before
                val audio = it.args[1]?.let(::FormatStreamProxy) ?: return@before
                val video = it.args[0]?.let(::FormatStreamProxy)
                val data = outerParam.args[4] ?: return@before
                val selected = InAppDownloadsPatch.selectDownloadAudioStream(audio, video, StreamingDataInterface {
                    (formatStreams.get(data) as List<*>).filterNotNull().map(::FormatStreamProxy)
                })
                (selected as? FormatStreamProxy)?.let { stream -> it.args[1] = stream.stream }
            }
        },
    ))

    // The module and host use separate protobuf implementations.
    InAppDownloadsPatch.setMessageSerializer { it.callMethod("toByteArray") as ByteArray }
    val parse = parseWithRegistry()

    // Save the video instead of asking the server for the download action, which answers with the Premium upsell.
    val commandDefault = ::offlineCommandDefaultInstance.field.get(null)!!
    ResolveCommandFingerprint.hookMethod {
        before {
            InAppDownloadsPatch.replaceDownloadActionCommand(it.args[0])?.let { bytes ->
                it.args[0] = parse(commandDefault, bytes)
            }
        }
    }

    // Hook the save methods themselves. The video endpoint can use a video ID or an entity key,
    // and the playlist button on Premium accounts bypasses the endpoint altogether.
    fun unlockOfflineability(saves: List<DexMethod>, defaultInstance: Any) {
        for (save in saves) {
            save.hookMethod {
                before {
                    InAppDownloadsPatch.unlockOfflineability(it.args[1])?.let { bytes ->
                        it.args[1] = parse(defaultInstance, bytes)
                    }
                }
            }
        }
    }

    unlockOfflineability(
        ::saveOfflinePlaylistMethods.dexMethodList, ::playlistOfflineabilityDefaultInstance.field.get(null)!!
    )
    unlockOfflineability(::saveOfflineVideoMethods.dexMethodList, ::offlineabilityDefaultInstance.field.get(null)!!)

    // Saving a playlist that is already saved does nothing, so videos added to the playlist since were not saved.
    val id = ::savedPlaylistId.field
    val controller = ::savedPlaylistController.field
    val account = ::savedPlaylistAccount.field
    val refresh = RefreshOfflinePlaylistsFingerprint.method
    val savedPlaylist = ScopedHook { action ->
        if (!action.hasThrowable() && action.getObjectExtra("alreadySaved") == true) {
            val playlistId = id.get(action.thisObject) as String
            if (InAppDownloadsPatch.refreshSavedPlaylist(playlistId)) {
                // Mode 2 saves every missing video. The result belongs to the only requested playlist.
                val results = refresh.invoke(
                    controller.get(action.thisObject), account.get(action.thisObject), listOf(playlistId),
                    emptyMap<String, Int>(), mapOf(playlistId to 2), true, true
                ) as List<*>
                action.result = results.first()
            }
        }
    }
    savedPlaylist.hookInnerMethod(::savedPlaylistLookup.method, before = {}, after = {
        if (innerDepth == 0 && outerParam.getObjectExtra("alreadySaved") == null &&
            it.args[0] == id.get(outerParam.thisObject)
        ) {
            outerParam.setObjectExtra("alreadySaved", !it.hasThrowable() && it.result != null)
        }
    })
    AddOfflinePlaylistActionFingerprint.hookMethod(savedPlaylist)

    // A sync can add a video to a saved playlist without saving it, leaving later downloads waiting forever.
    // The controller builds an immutable map for both manual and server-initiated refreshes.
    val copyModes = ::copyPlaylistSyncModes.method
    SyncOfflinePlaylistsFingerprint.hookMethod(scopedHook(::playlistSyncDataConstructor.constructor) {
        before {
            if (SharedYouTubeSettings.DOWNLOAD_MODE.get() != DownloadMode.IN_APP) return@before
            val modes = it.args[1] as Map<*, *>
            val updated = modes.mapValues { (key, mode) -> InAppDownloadsPatch.getPlaylistSyncMode(key, mode as Int?) }
            if (updated != modes) it.args[1] = copyModes.invoke(null, updated)
        }
    })

    // The background task reads the same map again for notifications. Override only the first lookup per ID.
    val modesField = ::playlistSyncRunnableModes.field
    SyncOfflinePlaylistsRunnableFingerprint.hookMethod {
        before {
            if (SharedYouTubeSettings.DOWNLOAD_MODE.get() != DownloadMode.IN_APP) return@before
            @Suppress("UNCHECKED_CAST")
            val original = modesField.get(it.thisObject) as Map<String, Int>
            it.setObjectExtra("originalSyncModes", original)
            modesField.set(it.thisObject, object : Map<String, Int> by original {
                private val processed = HashSet<String>()
                override fun get(key: String): Int? {
                    val mode = original[key]
                    return if (processed.add(key)) InAppDownloadsPatch.getPlaylistSyncMode(key, mode) else mode
                }
            })
        }
        after {
            val original = it.getObjectExtra("originalSyncModes") ?: return@after
            modesField.set(it.thisObject, original)
        }
    }

    // The server selects one of two playlist schedulers. Keep the account and the check
    // method paired with the scheduler that actually loaded the saved videos.
    val checks = ::checkOfflinePlaylistsNowMethods.dexMethodList.map { it.toMethod() }.associateBy { it.declaringClass }
    for (schedule in ::scheduleOfflinePlaylistsCheckMethods.dexMethodList) {
        val method = schedule.toMethod()
        val checkNow = checks.getValue(method.declaringClass)
        method.hookMethod {
            before { param ->
                val scheduler = param.thisObject
                val check = InAppDownloadsPatch.PlaylistsCheck { accountId -> checkNow.invoke(scheduler, accountId) }
                InAppDownloadsPatch.setPlaylistsCheck(check, param.args[0] as String)
            }
        }
    }
    SyncOfflinePlaylistsCheckFingerprint.hookMethod {
        before { it.args[2] = InAppDownloadsPatch.syncAllPlaylists(it.args[2] as Boolean) }
    }
    addBrowseIdHook(InAppDownloadsPatch::onBrowsePageShown)

    // Save the video instead of showing the Premium upsell of the offline upsell endpoint.
    val commandField = ::offlineUpsellCommandField.field
    val upsellDefault = ::offlineUpsellDefaultInstance.field.get(null)!!
    OfflineUpsellResponseFingerprint.hookMethod {
        before {
            InAppDownloadsPatch.replaceOfflineUpsell(commandField.get(it.thisObject), it.args[0])?.let { bytes ->
                it.args[0] = parse(upsellDefault, bytes)
            }
        }
    }

    // Keep saved videos playable when a refresh would disable them.
    val offlineStateDefault = ::offlineStateDefaultInstance.field.get(null)!!
    ::updateOfflineVideoPolicyMethods.dexMethodList.forEach { method ->
        method.hookMethod {
            before {
                InAppDownloadsPatch.replaceDisabledOfflineState(it.args[2])?.let { bytes ->
                    it.args[2] = parse(offlineStateDefault, bytes)
                }
            }
        }
    }

    // Keep download authentication headers without starting playback spoof requests.
    hookBuildRequest { url, headers ->
        if (url != null && headers != null && Uri.parse(url).path?.startsWith("/youtubei/") == true) {
            StreamingDataRequest.setAppHeaders(headers)
        }
        headers
    }

    // Save the video with streams of another client, if the server declines to save the video.
    val getter = PlayerResponseGetterFingerprint.method
    val fromBytes = PlayerResponseModelFromBytesFingerprint.method
    ::offlinePlayerResponseFactoryMethods.dexMethodList.forEach { factory ->
        OfflinePlayerResponseFingerprint.hookMethod(scopedHook(factory.toMethod()) {
            after {
                if (it.hasThrowable()) return@after
                val model = it.result ?: return@after
                val bytes = InAppDownloadsPatch.replaceDeclinedOfflinePlayerResponse(getter.invoke(model), true)
                    ?: return@after
                // The playback stream override would replace the streams that can be saved.
                SpoofVideoStreamsPatch.setKeepStreamsOnThread(true)
                val replacement = try {
                    // The response time, used for the expiration of the stream urls.
                    fromBytes.invoke(null, bytes, System.currentTimeMillis())
                } finally {
                    SpoofVideoStreamsPatch.setKeepStreamsOnThread(false)
                }
                InAppDownloadsPatch.onOfflinePlayerResponseReplaced(replacement)
                if (replacement != null) it.result = replacement
            }
        })
    }

    // endregion
}
