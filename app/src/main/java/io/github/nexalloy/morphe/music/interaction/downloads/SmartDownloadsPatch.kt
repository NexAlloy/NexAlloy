/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/5782
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 */

package io.github.nexalloy.morphe.music.interaction.downloads

import android.media.MediaMetadata
import android.media.session.MediaSession
import app.morphe.extension.music.patches.smartdownloads.SmartDownloadsMenuItem
import app.morphe.extension.music.patches.smartdownloads.SmartDownloadsPatch
import app.morphe.extension.music.patches.smartdownloads.SmartDownloadsPatch.CommandResolver
import app.morphe.extension.music.settings.preference.SmartDownloadsCleanupPreference
import app.morphe.extension.music.settings.preference.SmartDownloadsStatusPreference
import app.morphe.extension.shared.settings.preference.SeekBarPreference
import io.github.nexalloy.PatchExecutor
import io.github.nexalloy.morphe.music.misc.settings.PreferenceScreen
import io.github.nexalloy.morphe.music.video.information.musicVideoInformationPatch
import io.github.nexalloy.morphe.music.video.information.musicVideoTimeHook
import io.github.nexalloy.morphe.shared.MediaSessionSetMetadataFingerprint
import io.github.nexalloy.morphe.shared.layout.returnyoutubedislike.hookVoteRequests
import io.github.nexalloy.morphe.shared.misc.downloads.ResolveCommandFingerprint
import io.github.nexalloy.morphe.shared.misc.proto.ProtobufClassParseByteArrayFingerprint
import io.github.nexalloy.morphe.shared.misc.settings.preference.ListPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.NonInteractivePreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceCategory
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceScreenPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceScreenPreference.Sorting
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook
import java.lang.ref.WeakReference
import java.util.WeakHashMap

internal val smartDownloadsPatch = patch(
    name = "Smart downloads",
    description = "Adds an option to automatically download the songs that are played often, " +
            "and to remove them when they are no longer played.",
) {
    dependsOn(downloadsPatch, musicVideoInformationPatch)

    PreferenceScreen.PLAYER.addPreferences(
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
                PreferenceCategory(
                    key = "morphe_music_smart_downloads_storage_category",
                    sorting = Sorting.UNSORTED,
                    preferences = setOf(
                        NonInteractivePreference(
                            key = "morphe_music_smart_downloads_max_songs",
                            tag = SeekBarPreference::class.java,
                            selectable = true
                        ),
                        NonInteractivePreference(
                            key = "morphe_music_smart_downloads_max_storage",
                            tag = SeekBarPreference::class.java,
                            selectable = true
                        ),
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
                )
            )
        )
    )

    // Counts the plays of the songs.
    musicVideoTimeHook(SmartDownloadsPatch::onVideoTimeUpdate)

    // Title, artist and cover of the playing song.
    val setMetadata = MediaSession::class.java.getMethod("setMetadata", MediaMetadata::class.java)
    MediaSessionSetMetadataFingerprint.hookMethod(scopedHook(setMetadata) {
        before { SmartDownloadsPatch.onSetMetadata(it.args[0] as? MediaMetadata) }
    })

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
                    }.also(SmartDownloadsPatch::setCommandResolver)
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

    // Pin item of the song menus.
    addMenuBottomSheetItems(
        SmartDownloadsMenuItem::getSmartDownloadsMenuItems,
        SmartDownloadsMenuItem::onMenuItemClick
    )
}

/** Adds items to the menu bottom sheet of songs and videos. */
private fun PatchExecutor.addMenuBottomSheetItems(
    getItems: (Any?) -> Array<ByteArray>,
    onClick: (Any?) -> Unit
) {
    val menu = ::menuRendererField.field
    val defaultItem = ::menuItemDefaultInstance.field.get(null)
    val parseFrom = ProtobufClassParseByteArrayFingerprint.method
    val addItem = ::addMenuItemMethod.method
    MusicMenuBottomSheetItemsFingerprint.hookMethod {
        after {
            if (it.hasThrowable()) return@after
            val items = it.result ?: return@after
            for (bytes in getItems(menu.get(it.thisObject))) {
                addItem.invoke(items, parseFrom.invoke(null, defaultItem, bytes))
            }
        }
    }

    // The items have no command, so the app only closes the menu when one is clicked.
    val item = ::menuItemField.field
    MenuItemClickFingerprint.hookMethod {
        before { onClick(item.get(it.thisObject)) }
    }
}
