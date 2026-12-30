/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/3566
 * Additional adaptations from https://github.com/itolkien/morphe-universal-captions
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.layout.captions

import app.morphe.extension.youtube.patches.captions.AutoTranslateCaptionsPatch
import app.morphe.extension.youtube.patches.captions.AutoTranslateCaptionsPatch.CaptionTrackInterface
import app.morphe.extension.youtube.patches.captions.CaptionOriginalLanguage
import app.morphe.extension.youtube.patches.captions.PreferredCaptionLanguagePatch
import app.morphe.extension.youtube.patches.captions.PreferredCaptionLanguagePatch.SubtitleManagerInterface
import app.morphe.extension.youtube.patches.captions.KnownCaptionLanguages
import app.morphe.extension.youtube.settings.Settings
import app.morphe.extension.youtube.settings.preference.captions.CaptionLanguageOrderPreference
import de.robv.android.xposed.XposedBridge
import io.github.nexalloy.PatchExecutor
import io.github.nexalloy.hookMethod
import io.github.nexalloy.morphe.setExtensionIsPatchIncluded
import io.github.nexalloy.morphe.shared.misc.settings.preference.NonInteractivePreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceCategory
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceScreenPreference.Sorting
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_20_51_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_02_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_23_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_30_or_greater
import io.github.nexalloy.morphe.youtube.misc.settings.PreferenceScreen
import io.github.nexalloy.morphe.youtube.video.format.hookAdaptiveFormat
import io.github.nexalloy.morphe.youtube.video.format.installCaptionAudioFields
import io.github.nexalloy.morphe.youtube.video.format.videoFormatPatch
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook
import java.lang.ref.WeakReference
import java.util.WeakHashMap

internal val captionLanguagesPatch = patch(
    description = "Selects preferred caption languages and arranges the Auto-translate menu."
) {
    dependsOn(AutoCaptions, VersionCheck, videoFormatPatch)
    if (is_21_23_or_greater) {
        installCaptionAudioFields()
        hookAdaptiveFormat { video, formats -> CaptionOriginalLanguage.onFormats(video, formats) }
        setExtensionIsPatchIncluded(CaptionOriginalLanguage::class.java)
    }
    installCaptionLanguages()
    // Let the native downloader save the preferred translation alongside the source.
    setExtensionIsPatchIncluded(AutoTranslateCaptionsPatch::class.java)

    PreferenceScreen.CAPTIONS.addPreferences(
        PreferenceCategory(
            key = "morphe_captions_languages",
            dependency = CAPTIONS_ENABLED,
            sorting = Sorting.UNSORTED,
            preferences = buildSet {
                add(NonInteractivePreference(
                    "morphe_caption_language_order", summaryKey = null,
                    tag = CaptionLanguageOrderPreference::class.java, selectable = true
                ))
                // TODO: Bilingual captions require native track loading, rendering and a player menu toggle.
                // if (is_21_15_or_greater) {
                //     add(ListPreference(
                //         "morphe_secondary_caption_language", tag = CaptionLanguagePreference::class.java,
                //         entriesKey = null, entryValuesKey = null
                //     ))
                //     add(SwitchPreference("morphe_bilingual_caption_channel_memory", summary = true))
                //     add(NonInteractivePreference(
                //         "morphe_bilingual_caption_channel_memory_reset",
                //         tag = CaptionChannelMemoryResetPreference::class.java, selectable = true
                //     ))
                // }
                add(NonInteractivePreference(
                    "morphe_caption_translation_menu", tag = CaptionLanguageOrderPreference::class.java,
                    selectable = true
                ))
                // TODO: Community captions require the NekoCap watch menu and player overlay.
                // if (is_21_15_or_greater) add(SwitchPreference("morphe_community_captions", summary = true))
            }
        )
    )
}

internal interface NativeCaptionTrack : CaptionTrackInterface {
    val native: Any
}

internal interface CaptionAdapters {
    fun track(value: Any?): NativeCaptionTrack?
    fun manager(value: Any): SubtitleManagerInterface
}

internal var captionAdapters: CaptionAdapters? = null

private fun PatchExecutor.installCaptionLanguages() {
    // Add interfaces and helper methods to allow extension code to call obfuscated code.
    val trackVideo = if (is_21_30_or_greater) ::captionTrackVideoId.field else null
    val language = if (is_21_02_or_greater) ::captionLanguage.field else null
    val vss = if (is_21_02_or_greater) ::captionVss.field else null
    val languageGetter = if (language == null) ::captionLanguageLegacy.method else null
    val vssGetter = if (vss == null) ::captionVssLegacy.method else null
    val url = ::captionTrackUrl.field
    val copy = CaptionTrackBuilderCopyConstructorFingerprint.constructor
    val build = CaptionTrackBuilderBuildFingerprint.method
    val setLanguage = ::captionSetLanguage.method
    val setUrl = ::captionSetUrl.method
    val setVss = ::captionSetVss.method
    val label = ::captionBuilderLabel.field

    class Track(override val native: Any) : NativeCaptionTrack {
        // The extension uses this label to collate native and additional languages together.
        override fun toString() = native.toString()
        override fun patch_getLanguageCode() = (language?.get(native) ?: languageGetter?.invoke(native)) as String
        override fun patch_getVssId() = (vss?.get(native) ?: vssGetter?.invoke(native)) as String
        override fun patch_getCaptionTrackVideoId() = trackVideo?.get(native) as String?
        override fun patch_getUrl() = url.get(native) as String

        override fun patch_copyTranslation(languageCode: String, url: String, vssId: String, name: CharSequence): Track {
            val builder = copy.newInstance(native)
            setLanguage.invoke(builder, languageCode)
            setUrl.invoke(builder, url)
            setVss.invoke(builder, vssId)
            label.set(builder, name)
            return Track(build.invoke(builder)!!)
        }
    }

    val catalog = ::captionCatalog.field
    val selected = ::selectedCaptionTrack.field
    val direct = CaptionTracksManagerDirectTracksFingerprint.method
    val translations = CaptionTracksManagerAutoTranslateTracksFingerprint.method
    val defaultSource = CaptionTracksManagerDefaultSourceFingerprint.method
    val metadata = ::captionMetadata.field
    val currentAudio = ::captionCurrentAudio.field
    val sources = ::captionSourceIndices.field
    val indices = ::captionAudioIndices.field
    val tracks = ::captionTracks.field
    val convert = ::convertCaptionTrack.method.apply { isAccessible = true }
    val audioCatalog = if (is_21_23_or_greater) ::captionAudioCatalog.field else null
    val audioId = if (is_21_23_or_greater) ::captionAudioId.field else null

    fun adapt(list: List<*>) = list.map { Track(it!!) }
    // Source YouTube uses to translate captions of the current audio track,
    // or the default caption track of the current audio track.
    fun translationSource(owner: Any): Track? {
        val data = metadata.get(owner) ?: return null
        val audio = currentAudio.get(owner)
        if (audio != null) {
            val available = indices.get(audio) as List<*>
            val index = (sources.get(data) as List<*>).firstOrNull { it in available } as? Int
            if (index != null) {
                val source = (tracks.get(data) as List<*>).getOrNull(index) ?: return null
                return convert.invoke(owner, source)?.let(::Track)
            }
        }
        return defaultSource.invoke(owner)?.let(::Track)
    }

    fun expand(owner: Any, list: List<Track>): List<CaptionTrackInterface> {
        if (!AutoTranslateCaptionsPatch.expandTranslations()) return list
        val originals = if (list.isEmpty()) adapt(direct.invoke(owner) as List<*>) else null
        return AutoTranslateCaptionsPatch.restoreTranslationTracks(list, originals, translationSource(owner)) ?: list
    }

    // Restore a missing menu option only when Morphe can build translations from a
    // direct source. Copy the native Off row, which has the same empty track metadata.
    val blocked = ::captionOptionBlocked.field
    val video = ::captionOptionVideo.field
    val optionLabel = ::captionOptionLabel.field
    val setVideo = ::captionSetVideo.method
    direct.hookMethod {
        after {
            if (it.hasThrowable() || !AutoTranslateCaptionsPatch.expandTranslations()) return@after
            val owner = it.thisObject
            val list = it.result as? List<*> ?: return@after
            val data = metadata.get(owner) ?: return@after
            if (list.isEmpty() || blocked.getBoolean(owner) || (sources.get(data) as List<*>).isNotEmpty()) return@after
            val native = adapt(list)
            val off = native.firstOrNull { row -> row.patch_getLanguageCode() == "DISABLE_CAPTIONS_OPTION" }
                ?: return@after
            if (AutoTranslateCaptionsPatch.getTranslationCount(0, native, translationSource(owner)) == 0) return@after
            val builder = copy.newInstance(off.native)
            setLanguage.invoke(builder, "AUTO_TRANSLATE_CAPTIONS_OPTION")
            setVideo.invoke(builder, video.get(owner))
            setVss.invoke(builder, "")
            label.set(builder, optionLabel.get(owner))
            it.result = list + build.invoke(builder)
        }
    }

    // Favorites change the menu order without changing the automatic track ranking.
    translations.hookMethod {
        after { param ->
            if (param.hasThrowable() || !Settings.CAPTIONS_ACTIVE) return@after
            if (!AutoTranslateCaptionsPatch.expandTranslations() && Settings.CAPTION_FAVORITES.get().isEmpty() &&
                !Settings.CAPTION_SHOW_RECENT_LANGUAGES.get()) return@after
            val original = adapt(param.result as? List<*> ?: return@after)
            val result = AutoTranslateCaptionsPatch.prioritizeMenuTracks(expand(param.thisObject, original))
            if (result != null && result !== original) param.result = result.map { (it as Track).native }
        }
    }

    // The extension holds weak references to each manager. Keep its adapter alive exactly as
    // long as the native owner, without keeping a player alive through the map value.
    open class Manager(value: Any) : SubtitleManagerInterface {
        protected val host = WeakReference(value)
        override fun patch_getCaptionCatalogIdentity() = host.get()?.let(catalog::get)
        override fun patch_getSelectedCaptionTrack() = host.get()?.let(selected::get)?.let(::Track)

        override fun patch_getDirectCaptionTracks() = patch_getCaptionCatalogIdentity()?.let {
            adapt(direct.invoke(it) as List<*>)
        }

        // All caption tracks of the video, including the tracks of other audio tracks.
        // An uploaded track of an output language can belong to another audio track.
        override fun patch_getAllCaptionTracks() = patch_getCaptionCatalogIdentity()?.let { owner ->
            val data = metadata.get(owner) ?: return@let emptyList()
            (tracks.get(data) as List<*>).mapNotNull { convert.invoke(owner, it)?.let(::Track) }
        }

        override fun patch_getAutoTranslateCaptionTracks() = patch_getCaptionCatalogIdentity()?.let {
            val list = XposedBridge.invokeOriginalMethod(translations, it, emptyArray<Any>()) as? List<*>
            list?.let { native -> expand(it, adapt(native)) }
        }

        override fun patch_getCaptionTranslationSource() = patch_getCaptionCatalogIdentity()?.let(::translationSource)
        override fun patch_getCurrentAudioCaptionSource() = patch_getCaptionCatalogIdentity()?.let {
            defaultSource.invoke(it)?.let(::Track)
        }

        override fun patch_hasSingleUnlabelledCaptionAudio(): Boolean {
            val owner = patch_getCaptionCatalogIdentity() ?: return false
            val data = metadata.get(owner) ?: return false
            val audio = currentAudio.get(owner) ?: return false
            return (audioCatalog?.get(data) as? List<*>)?.singleOrNull() === audio &&
                    (audioId?.get(audio) as? String).isNullOrEmpty()
        }
    }

    val managerNonce = if (is_21_30_or_greater) ::captionManagerNonce.method else null
    val dispatch = SubtitleManagerFingerprint.method
    class ScopedManager(value: Any) : Manager(value), KnownCaptionLanguages.Dispatcher {
        override fun patch_getCaptionNativeSession() = host.get()?.let { captionSessionForManager?.invoke(it) }
        override fun patch_captionPlaybackNonce() = host.get()?.let { managerNonce!!.invoke(it) as String? }
        override fun patch_dispatchCaptionEvent(event: KnownCaptionLanguages.Event) {
            host.get()?.let { dispatch.invoke(it, (event as CaptionEvent).native) }
        }
    }

    val adapters = object : CaptionAdapters {
        val managers = WeakHashMap<Any, Manager>()
        override fun track(value: Any?) = value?.let(::Track)
        override fun manager(value: Any) = synchronized(managers) {
            managers.getOrPut(value) { if (managerNonce != null) ScopedManager(value) else Manager(value) }
        }
    }
    // Override the default caption track only at the native selection call site.
    PreferredCaptionsTrackFingerprint.hookMethod(scopedHook(DefaultCaptionTrackFingerprint.method) {
        after {
            if (it.hasThrowable() || it.thisObject !== outerParam.thisObject) return@after
            val preferred = PreferredCaptionLanguagePatch.getPreferredCaptionTrack(
                adapters.manager(it.thisObject), adapters.track(it.result)
            )
            it.result = (preferred as? Track)?.native
        }
    })
    // 20.51+ passes the reason of the selection.
    val hasReason = is_20_51_or_greater
    SetSubtitleTrackFingerprint.hookMethod {
        before {
            val manager = adapters.manager(it.thisObject)
            val track = adapters.track(it.args[0])
            val type = it.args[1] as? Enum<*>
            val result = if (hasReason) {
                val reason = PreferredCaptionLanguagePatch.normalizeSelectionReason(it.args[2] as Int)
                it.args[2] = reason
                PreferredCaptionLanguagePatch.onSetSubtitleTrack(manager, track, type, reason)
            } else PreferredCaptionLanguagePatch.onSetSubtitleTrack(manager, track, type)
            it.args[0] = (result as? Track)?.native
        }
    }
    captionAdapters = adapters
}
