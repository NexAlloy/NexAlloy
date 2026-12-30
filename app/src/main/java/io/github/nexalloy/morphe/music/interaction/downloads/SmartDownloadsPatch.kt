/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/5782
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 */

package io.github.nexalloy.morphe.music.interaction.downloads

import app.morphe.extension.music.patches.smartdownloads.SmartDownloadsMenuItem
import app.morphe.extension.music.patches.smartdownloads.SmartDownloadsPatch
import app.morphe.extension.music.patches.smartdownloads.SmartDownloadsToolbarButton
import app.morphe.extension.music.patches.smartdownloads.sync.SmartSyncManager
import app.morphe.extension.music.settings.preference.SmartDownloadsCleanupPreference
import app.morphe.extension.music.settings.preference.SmartDownloadsRestoreNowPreference
import app.morphe.extension.music.settings.preference.SmartDownloadsStatusPreference
import app.morphe.extension.music.settings.preference.SmartDownloadsSyncNowPreference
import app.morphe.extension.music.shared.CommandResolvers
import app.morphe.extension.music.shared.CommandResolvers.CommandResolver
import io.github.nexalloy.morphe.music.layout.playlisttags.libraryItemsHookPatch
import io.github.nexalloy.morphe.music.misc.settings.PreferenceScreen
import io.github.nexalloy.morphe.music.misc.toolbar.addToolbarButton
import io.github.nexalloy.morphe.music.video.information.musicVideoInformationPatch
import io.github.nexalloy.morphe.music.video.information.musicVideoTimeHook
import io.github.nexalloy.morphe.setExtensionIsPatchIncluded
import io.github.nexalloy.morphe.shared.layout.returnyoutubedislike.hookVoteRequests
import io.github.nexalloy.morphe.shared.misc.downloads.ResolveCommandFingerprint
import io.github.nexalloy.morphe.shared.misc.mediasession.addSetMetadataWithSessionHook
import io.github.nexalloy.morphe.shared.misc.mediasession.mediaSessionHookPatch
import io.github.nexalloy.morphe.shared.misc.request.buildRequestPatch
import io.github.nexalloy.morphe.shared.misc.request.hookBuildRequest
import io.github.nexalloy.morphe.shared.misc.settings.preference.ListPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.NonInteractivePreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceCategory
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceScreenPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceScreenPreference.Sorting
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.seekBarPreference
import io.github.nexalloy.patch
import java.lang.ref.WeakReference
import java.util.WeakHashMap

internal val smartDownloadsPatch = patch(
    name = "Smart downloads",
    description = "Adds an option to automatically download the songs that are played often, " +
            "and to remove them when they are no longer played.",
) {
    dependsOn(downloadsPatch, musicVideoInformationPatch, mediaSessionHookPatch, buildRequestPatch, libraryItemsHookPatch)

    PreferenceScreen.DOWNLOADS.addPreferences(
        PreferenceScreenPreference(
            key = "morphe_music_smart_downloads_screen",
            sorting = Sorting.UNSORTED,
            preferences = setOf(
                SwitchPreference("morphe_music_smart_downloads", summary = true),
                NonInteractivePreference(
                    key = "morphe_music_smart_downloads_status",
                    tag = SmartDownloadsStatusPreference::class.java,
                    selectable = true
                ),
                ListPreference("morphe_music_smart_downloads_play_threshold"),
                SwitchPreference("morphe_music_smart_downloads_wifi_only", summary = true),
                SwitchPreference("morphe_music_smart_downloads_like_boost", summary = true),
                SwitchPreference("morphe_music_smart_downloads_battery_guard", summary = true),
                SwitchPreference("morphe_music_smart_downloads_recommendations", summary = true),
                SwitchPreference("morphe_music_smart_downloads_toolbar_button", summary = true),
                PreferenceCategory(
                    key = "morphe_music_smart_downloads_storage_category",
                    sorting = Sorting.UNSORTED,
                    preferences = setOf(
                        seekBarPreference("morphe_music_smart_downloads_max_songs", selectable = true),
                        seekBarPreference("morphe_music_smart_downloads_max_storage", selectable = true),
                        ListPreference("morphe_music_smart_downloads_storage_mode"),
                        ListPreference("morphe_music_smart_downloads_cleanup_mode"),
                        ListPreference("morphe_music_smart_downloads_inactivity_days"),
                        ListPreference("morphe_music_smart_downloads_reset_days"),
                        NonInteractivePreference(
                            key = "morphe_music_smart_downloads_cleanup",
                            tag = SmartDownloadsCleanupPreference::class.java,
                            selectable = true
                        )
                    )
                ),
                PreferenceCategory(
                    key = "morphe_music_smart_downloads_sync_category",
                    sorting = Sorting.UNSORTED,
                    preferences = setOf(
                        SwitchPreference("morphe_music_smart_downloads_cloud_sync", summary = true),
                        ListPreference("morphe_music_smart_downloads_sync_schedule"),
                        NonInteractivePreference(
                            key = "morphe_music_smart_downloads_sync_now",
                            tag = SmartDownloadsSyncNowPreference::class.java,
                            selectable = true
                        ),
                        NonInteractivePreference(
                            key = "morphe_music_smart_downloads_restore_now",
                            tag = SmartDownloadsRestoreNowPreference::class.java,
                            selectable = true
                        )
                    )
                )
            )
        )
    )

    setExtensionIsPatchIncluded(SmartDownloadsPatch::class.java)

    // Counts the plays of the songs.
    musicVideoTimeHook(SmartDownloadsPatch::onVideoTimeUpdate)

    // Title, artist and cover of the playing song.
    addSetMetadataWithSessionHook { _, metadata ->
        SmartDownloadsPatch.onSetMetadata(metadata)
        metadata
    }

    // Like, dislike and remove like button clicks.
    hookVoteRequests(SmartDownloadsPatch::onLikeClicked)

    // The resolver of the offline video endpoint is created with the first offline command,
    // so the first download is resolved by the command resolver of the app.
    val parseCommand = offlineCommandParser()
    val resolve = ResolveCommandFingerprint.method
    val resolvers = WeakHashMap<Any, CommandResolver>()
    ResolveCommandFingerprint.hookMethod {
        before {
            // Keep one adapter alive per host resolver. Commands also arrive off the main thread.
            synchronized(resolvers) {
                resolvers.getOrPut(it.thisObject) {
                    val reference = WeakReference(it.thisObject)
                    CommandResolver { bytes ->
                        reference.get()?.let { resolver ->
                            resolve.invoke(resolver, parseCommand(bytes), HashMap<Any, Any>())
                        }
                    }.also(CommandResolvers::setCommandResolver)
                }
            }
        }
    }

    // Removes downloads without the confirmation the offline video endpoint asks for.
    val removeTrack = MusicRemoveOfflineTrackFingerprint.method
    MusicRemoveOfflineTrackConstructorFingerprint.hookMethod {
        after { param ->
            if (param.hasThrowable()) return@after
            val controller = param.thisObject
            SmartDownloadsPatch.setTrackRemover { videoId, playlistId ->
                removeTrack.invoke(controller, videoId, playlistId)
            }
        }
    }

    // The account the cloud backup is made for.
    hookBuildRequest { url, headers ->
        if (url != null && headers != null) SmartSyncManager.setRequestHeaders(url, headers)
        headers
    }

    // Pin item of the song menus.
    addMenuBottomSheetItems(
        SmartDownloadsMenuItem::getSmartDownloadsMenuItems,
        SmartDownloadsMenuItem::onMenuItemClick
    )

    // Top app bar launcher icon (positioned to the left of the notification icon).
    addToolbarButton(SmartDownloadsToolbarButton::showToolbarButton)
}
