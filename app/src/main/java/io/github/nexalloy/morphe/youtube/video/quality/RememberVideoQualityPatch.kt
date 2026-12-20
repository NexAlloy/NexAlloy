/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * Original hard forked code:
 * https://github.com/ReVanced/revanced-patches/commit/724e6d61b2ecd868c1a9a37d465a688e83a74799
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 */

package io.github.nexalloy.morphe.youtube.video.quality

import `j$`.util.Optional
import app.morphe.extension.youtube.innertube.ClientAbrStateOuterClass.MediaCapabilities
import app.morphe.extension.youtube.patches.playback.quality.RememberVideoQualityPatch
import io.github.nexalloy.callMethod
import io.github.nexalloy.hookMethod
import io.github.nexalloy.morphe.shared.misc.downloads.FormatStreamProxy
import io.github.nexalloy.morphe.shared.misc.downloads.formatStreamInterfacePatch
import io.github.nexalloy.morphe.shared.misc.proto.GeneratedRegistryFingerprint
import io.github.nexalloy.morphe.shared.misc.proto.ProtobufClassParseByteArrayWithRegistryFingerprint
import io.github.nexalloy.morphe.shared.misc.settings.preference.ListPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.youtube.insertLiteralOverride
import io.github.nexalloy.morphe.youtube.misc.playertype.PlayerTypeHook
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_17_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_43_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_46_or_greater
import io.github.nexalloy.morphe.youtube.shared.VideoQualityChangedFingerprint
import io.github.nexalloy.morphe.youtube.shared.VideoQualityReceiver
import io.github.nexalloy.morphe.youtube.shared.hookVideoIntent
import io.github.nexalloy.morphe.youtube.shared.openVideoIntentPatch
import io.github.nexalloy.morphe.youtube.shared.playbackStartVideoIdMethod
import io.github.nexalloy.morphe.youtube.video.format.hookAdaptiveFormat
import io.github.nexalloy.morphe.youtube.video.format.videoFormatPatch
import io.github.nexalloy.morphe.youtube.video.information.VideoInformationPatch
import io.github.nexalloy.morphe.youtube.video.information.VideoQualityProxy
import io.github.nexalloy.morphe.youtube.video.information.setQualityMenuIndexMethod
import io.github.nexalloy.morphe.youtube.video.videoid.ForegroundVideoIdFingerprint
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook

val RememberVideoQuality = patch {
    dependsOn(
        VideoInformationPatch,
        videoFormatPatch,
        formatStreamInterfacePatch,
        PlayerTypeHook,
        openVideoIntentPatch,
        VersionCheck,
    )

    settingsMenuVideoQualityGroup.addAll(
        listOf(
            ListPreference(
                key = "morphe_video_quality_default_mobile",
                entriesKey = "morphe_video_quality_default_entries",
                entryValuesKey = "morphe_video_quality_default_entry_values"
            ),
            ListPreference(
                key = "morphe_video_quality_default_wifi",
                entriesKey = "morphe_video_quality_default_entries",
                entryValuesKey = "morphe_video_quality_default_entry_values"
            ),
            SwitchPreference("morphe_remember_video_quality_last_selected", summary = true),

            ListPreference(
                key = "morphe_shorts_quality_default_mobile",
                entriesKey = "morphe_shorts_quality_default_entries",
                entryValuesKey = "morphe_shorts_quality_default_entry_values",
            ),
            ListPreference(
                key = "morphe_shorts_quality_default_wifi",
                entriesKey = "morphe_shorts_quality_default_entries",
                entryValuesKey = "morphe_shorts_quality_default_entry_values"
            ),
            SwitchPreference("morphe_remember_shorts_quality_last_selected", summary = true),
            SwitchPreference("morphe_remember_video_quality_last_selected_toast", summary = true)
        )
    )

    // Inject a call to override initial video quality.
    PlaybackStartParametersInitFingerprint.hookMethod {
        val initialResolutionField = ::InitialResolutionField.field
        after {
            val oldValue = initialResolutionField.get(it.thisObject)
            val newValue = RememberVideoQualityPatch.getInitialVideoQuality(oldValue as Optional<Int>)
            initialResolutionField.set(it.thisObject, newValue)
        }
    }

    // The player reloads with its original parameters, so restore the quality for its own video ID.
    val playerField = ::playbackStartPlayerField.field
    val getDescriptor = ::playerPlaybackStartDescriptorMethod.method
    val getVideoId = ::playbackStartVideoIdMethod.method
    PlaybackStartInitialResolutionFingerprint.hookMethod {
        after {
            val descriptor = playerField.get(it.thisObject)?.let { player -> getDescriptor.invoke(player) }
            val id = descriptor?.let { value -> getVideoId.invoke(value) as String? }
            it.result = RememberVideoQualityPatch.getPlaybackStartVideoQuality(it.result as Int?, id)
        }
    }

    // Turn off the YouTube automatic quality selection when the video starts,
    // so the initial video quality is used as a fixed quality.
    insertLiteralOverride(45408049L, RememberVideoQualityPatch::useInitialVideoQuality)

    // Use the 'Advanced' video quality setting instead of the 'Video quality preferences'
    // (Auto, Higher picture quality, Data saver), both on the device and with the SABR requests.
    val advancedMenu = ::advancedVideoQualitySettingField.field.get(null)
    GetVideoQualitySettingFingerprint.hookMethod {
        before {
            if (RememberVideoQualityPatch.useAdvancedVideoQualitySetting()) {
                it.result = advancedMenu
            }
        }
    }

    // The quality menu of regular videos shows a check mark on the quality selected,
    // which is the quality of the last quality event. When the video loads, the event is
    // the video quality setting without a quality, so the default quality is not checked.
    // With the 'Advanced' setting, the quality playing is used as the quality selected.
    // TODO Override only the advanced quality event resolution before the menu filters the list.

    // The server chooses the quality of SABR streams from the client ABR state sent with each request.
    // The first request of a video sends the initial video quality as the sticky resolution,
    // but the requests sent while the video plays have none, so the server can switch to another quality.
    // The quality is sent as if the user just selected it, in every request.
    val parseFrom = ProtobufClassParseByteArrayWithRegistryFingerprint.method
    val registry = GeneratedRegistryFingerprint.method.invoke(null)
    ClientAbrStateFingerprint.hookMethod {
        after {
            val state = it.result ?: return@after
            val bytes = RememberVideoQualityPatch.overrideClientAbrStateBytes(
                state.callMethod("toByteArray") as ByteArray
            ) ?: return@after
            val defaultInstance = state.javaClass.getMethod("getDefaultInstance").invoke(null)
            it.result = parseFrom.invoke(null, defaultInstance, bytes, registry)
        }
    }

    // The initial video quality is only used when the video starts. While the video plays,
    // the player and the SABR requests use the quality last selected in the quality menu,
    // and without one the quality is chosen automatically, such as 720p for the size of the player.
    // The default quality is used as the quality last selected, as if the user just selected it.
    val (selectedTime, videoId, playbackStartTime, resolution, direction) = ::lastSelectedVideoQualityFields.fieldList
    LastSelectedVideoQualityConstructorFingerprint.hookMethod {
        after {
            val quality = RememberVideoQualityPatch.getLastSelectedVideoQuality(null)
            if (quality >= 0 && !it.hasThrowable()) {
                resolution.setInt(it.thisObject, quality)
                direction.setInt(it.thisObject, 0)
                val now = System.currentTimeMillis()
                selectedTime.setLong(it.thisObject, now)
                playbackStartTime.setLong(it.thisObject, now)
                if (videoId.get(it.thisObject) == null) videoId.set(it.thisObject, "")
            }
        }
    }

    // With some accounts, the quality selected in the quality menu is used only for the video
    // it was selected for, and the player of other videos chooses the quality automatically.
    // The default quality is used as if the user selected it for the current video.
    GetVideoQualityConstraintFingerprint.hookMethod(scopedHook(::lastSelectedVideoQualityGetter.method) {
        after {
            val cpn = outerParam.args[2] as String?
            val quality = RememberVideoQualityPatch.getLastSelectedVideoQuality(cpn)
            if (innerDepth == 0 && quality >= 0 && it.result != null) {
                resolution.setInt(it.result, quality)
                videoId.set(it.result, cpn)
            }
        }
    })

    // Lower a default quality whose formats exceed the device's video decoder capabilities.
    val range = ::qualityConstraintRangeField.field
    val (highest, lowest, mode, formats) = ::qualityRangeFields.fieldList
    val rangeConstructor = VideoQualityRangeConstructorFingerprint.constructor
    val last = ::qualityConstraintLastField.field
    val fixed = FixedVideoQualityConstraintFingerprint.method
    val selection = ::sabrFormatSelectionMethod.method
    val selectable = selection.parameterTypes.indexOfFirst { it.name.endsWith("\$SelectableFormats") }
    selection.hookMethod {
        before {
            val constraint = it.args[0]
            val oldRange = range.get(constraint)
            val capabilities = it.args[selectable + 1]?.let { value ->
                MediaCapabilities.parseFrom(value.callMethod("toByteArray") as ByteArray)
            }
            fun streams(index: Int) = (it.args[index] as? List<*>)?.map { stream -> FormatStreamProxy(stream!!) }
            val quality = RememberVideoQualityPatch.getDecodableSabrResolution(
                highest.getInt(oldRange), streams(selectable - 2), streams(selectable - 1), capabilities
            )
            if (quality >= 0) {
                val copy = fixed.invoke(constraint, quality)
                range.set(copy, rangeConstructor.newInstance(
                    quality, minOf(lowest.getInt(oldRange), quality), mode.getInt(oldRange), formats.get(oldRange)
                ))
                last.set(copy, last.get(constraint))
                it.args[0] = copy
            }
        }
    }

    val playingCpn = ::playingVideoCpnField.field
    ForegroundVideoIdFingerprint.hookMethod {
        after { RememberVideoQualityPatch.setPlayingVideoCpn(playingCpn.get(it.thisObject) as String?) }
    }

    // A quality selected by the user is used again if YouTube reloads the video,
    // until another video is opened in the same player.
    hookVideoIntent(detectShorts = false) { map, videoId -> RememberVideoQualityPatch.onVideoIntentLoaded(map, videoId) }
    hookVideoIntent(detectVideo = false) { map, videoId -> RememberVideoQualityPatch.onShortsIntentLoaded(map, videoId) }

    // Inject a call to remember the selected quality for Shorts.
    val menuQualities = ::videoQualityMenuQualitiesField.field
    VideoQualityItemOnClickFingerprint.hookMethod {
        before { param ->
            val qualities = (menuQualities.get(param.thisObject) as Array<*>?)
                ?.map { VideoQualityProxy(it!!) }?.toTypedArray()
            param.args[2] = RememberVideoQualityPatch.userChangedShortsQuality(qualities, param.args[2] as Int)
        }
        after { RememberVideoQualityPatch.clearShortsMenuSelectedQuality() }
    }

    // The quality selected is set instead of its resolution, as with regular videos.
    val setQuality = ::setQualityMenuIndexMethod.method
    val setResolution = SetVideoQualityResolutionFingerprint.method
    ::videoQualityItemSetResolutionMethods.dexMethodList.forEach { method ->
        method.hookMethod(scopedHook(setResolution) {
            before {
                val menu = it.thisObject
                if (RememberVideoQualityPatch.setShortsMenuSelectedQuality { quality ->
                        setQuality.invoke(menu, (quality as VideoQualityProxy).quality)
                    }) {
                    it.result = null
                }
            }
        })
    }

    // Inject a call to remember the user selected quality for regular videos.
    // The quality object is used, as its name is needed to get the fixed resolution.
    VideoQualityChangedFingerprint.hookMethod(scopedHook(::VideoQualityReceiver.member) {
        before { param ->
            param.args[0] = (RememberVideoQualityPatch.userChangedQuality(VideoQualityProxy(param.args[0])) as VideoQualityProxy).quality
        }
    })

    hookAdaptiveFormat { id, formats -> RememberVideoQualityPatch.setVideoFormats(id, formats) }
    val currentFormat = ::currentVideoFormatField.field
    CurrentVideoFormatConstructorFingerprint.hookMethod {
        after {
            currentFormat.get(it.thisObject)?.let { format ->
                RememberVideoQualityPatch.setCurrentVideoFormat(FormatStreamProxy(format))
            }
        }
    }

    // If this flag is enabled, Shorts restart whenever the quality changes.
    // The restart uses the initial quality of the Short, so the quality selected by the user is lost.
    insertLiteralOverride(45387052)
    // Keep formats only for the Short for which the user selected the quality.
    insertLiteralOverride(45399743L, RememberVideoQualityPatch::useSelectedQualityFormats)
    insertLiteralOverride(45400072L, true)

    // Clear the buffered video when the quality selected by the user is set.
    if (is_21_17_or_greater) {
        PlaybackControllerSetVideoFormatsFingerprint.hookMethod {
            before { it.args[0] = RememberVideoQualityPatch.clearVideoBufferOnQualityChange(it.args[0] as Boolean) }
        }
        AsyncMediaFetchControllerSetVideoFormatsFingerprint.hookMethod {
            before { it.args[1] = RememberVideoQualityPatch.clearVideoBufferOnQualityChange(it.args[1] as Boolean) }
        }

        val videoTrack = ::videoTrackTypeField.field.get(null)
        val stopRequests = (if (is_21_46_or_greater) ::obfuscatedStopRequestsMethod else ::stopMediaRequestsMethod).method
        val bufferManager = (if (is_21_46_or_greater) ::obfuscatedBufferManagerField else ::playbackBufferManagerField).field
        val discardAfter = (if (is_21_46_or_greater) ::obfuscatedMediaDiscardAfterMethod else ::mediaSegmentHolderDiscardBufferAfterSegmentMethod).method
        val getMedia = if (is_21_46_or_greater) ::obfuscatedMediaGetMethod.method else BufferManagerGetMediaSegmentHolderFingerprint.method
        val firstEnd = (if (is_21_46_or_greater) ::obfuscatedFirstSegmentEndTimeField else ::firstSegmentEndTimeField).field
        val discardBefore = if (is_21_43_or_greater) SampleHolderDiscardBufferBeforeSegmentFingerprint.method
            else SampleHolderDiscardBufferBeforeSegmentLegacyFingerprint.method
        fun discardBeforeSegment(media: Any, time: Long): Boolean {
            val before = firstEnd.getLong(media)
            if (is_21_43_or_greater) discardBefore.invoke(media, time, time, 0L)
            else discardBefore.invoke(media, time)
            return before != firstEnd.getLong(media)
        }
        (if (is_21_46_or_greater) ::obfuscatedClearBufferMethod.method else PlaybackControllerClearBufferFingerprint.method).hookMethod {
            before {
                if (it.args[0] != videoTrack) return@before
                val time = RememberVideoQualityPatch.getClearVideoBufferTime()
                if (time < 0) return@before
                stopRequests.invoke(it.thisObject)
                val manager = bufferManager.get(it.thisObject)
                val media = getMedia.invoke(manager, videoTrack)!!
                discardAfter.invoke(media, time)
                discardBeforeSegment(media, time)
                it.result = null
            }
        }

        // The preparation call can still return through a live-stream guard in 21.50+.
        // Use the actual video track discard, with the original playback time before Math.max.
        val sourceManager = (if (is_21_46_or_greater) ::obfuscatedSourceManagerField else ::mediaSourceBufferManagerField).field
        val sourceDiscard = (if (is_21_46_or_greater) ::ObfuscatedSourceDiscardFingerprint
            else ::MediaPushMediaSourceDiscardBufferFingerprint).method
        val parameters = sourceDiscard.parameterTypes
        val timeIndex = parameters.indices.first { parameters[it] == Long::class.javaPrimitiveType }
        sourceDiscard.hookMethod(scopedHook(discardBefore) {
            before {
                if (innerDepth != 0 || !RememberVideoQualityPatch.shouldClearPlayedVideoSegment()) return@before
                val manager = sourceManager.get(outerParam.thisObject)
                if (it.thisObject !== getMedia.invoke(manager, videoTrack)) return@before
                if (discardBeforeSegment(it.thisObject, outerParam.args[timeIndex] as Long)) {
                    RememberVideoQualityPatch.onPlayedVideoSegmentCleared()
                }
            }
        })
    }

    // When a video loaded online has an offline copy, the player plays only the streams of the copy,
    // so the quality menu has only its quality and the default quality is not used.
    // The offline copies that YouTube saved by itself, without the user downloading the video,
    // are not used for the videos loaded online, such as some Shorts on some accounts.
    // The method returns the player response loaded online when there is no offline copy.
    // TODO Apply ignoreOfflineVideo only to the offline lookup in the online response loader.
}
