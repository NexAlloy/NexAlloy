package io.github.nexalloy.morphe.youtube

import android.app.Activity
import app.morphe.extension.shared.Utils
import io.github.libxposed.api.XposedInterface
import io.github.nexalloy.ExtensionResourceHook
import io.github.nexalloy.addModuleAssets
import io.github.nexalloy.hookExtensionClassLoading
import io.github.nexalloy.injectHostClassLoaderToSelf
import io.github.nexalloy.morphe.shared.misc.CheckRecycleBitmapMediaSession
import io.github.nexalloy.morphe.shared.misc.debugging.directBooleanFeatureFlagIds
import io.github.nexalloy.morphe.shared.misc.debugging.experimentalBooleanFeatureFlagFingerprint
import io.github.nexalloy.morphe.shared.misc.debugging.experimentalIndexedBooleanFeatureFlagFingerprint
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_42_or_greater
import io.github.nexalloy.morphe.youtube.ad.HideAds
import io.github.nexalloy.morphe.youtube.interaction.channelsearch.channelSearchPatch
import io.github.nexalloy.morphe.youtube.interaction.copytext.copyTextPatch
import io.github.nexalloy.morphe.youtube.interaction.copyvideolink.CopyVideoLinkButtonPatch
import io.github.nexalloy.morphe.youtube.interaction.downloads.Downloads
import io.github.nexalloy.morphe.youtube.interaction.openchannel.openChannelFromFeedMenuPatch
import io.github.nexalloy.morphe.youtube.interaction.postimages.postImageDownloadPatch
import io.github.nexalloy.morphe.youtube.interaction.posttranslate.postTranslatePatch
import io.github.nexalloy.morphe.youtube.interaction.seekbar.seekbarPatch
import io.github.nexalloy.morphe.youtube.interaction.swipecontrols.SwipeControls
import io.github.nexalloy.morphe.youtube.layout.branding.header.changeHeaderPatch
import io.github.nexalloy.morphe.youtube.layout.buttons.action.HideVideoActionButtons
import io.github.nexalloy.morphe.youtube.layout.buttons.navigation.NavigationBar
import io.github.nexalloy.morphe.youtube.layout.captions.AutoCaptions
import io.github.nexalloy.morphe.youtube.layout.captions.captionLanguagesPatch
import io.github.nexalloy.morphe.youtube.layout.captions.captionsInPipPatch
import io.github.nexalloy.morphe.youtube.layout.captions.transcriptSearchPatch
import io.github.nexalloy.morphe.youtube.layout.dearrow.deArrowPatch
import io.github.nexalloy.morphe.youtube.layout.flyout.addToQueuePatch
import io.github.nexalloy.morphe.youtube.layout.hide.general.HideLayoutComponents
import io.github.nexalloy.morphe.youtube.layout.hide.shorts.HideShortsComponents
import io.github.nexalloy.morphe.youtube.layout.hide.signintotvpopup.disableSignInToTVPopupPatch
import io.github.nexalloy.morphe.youtube.layout.returnyoutubedislike.returnYouTubeDislikePatch
import io.github.nexalloy.morphe.youtube.layout.sharesheet.openSystemShareSheetPatch
import io.github.nexalloy.morphe.youtube.layout.shortsnoresume.DisableShortsResumingOnStartup
import io.github.nexalloy.morphe.youtube.layout.sponsorblock.SponsorBlock
import io.github.nexalloy.morphe.youtube.layout.startpage.changeStartPagePatch
import io.github.nexalloy.morphe.youtube.layout.thumbnails.BypassImageRegionRestrictionsPatch
import io.github.nexalloy.morphe.youtube.misc.backgroundplayback.BackgroundPlayback
import io.github.nexalloy.morphe.youtube.misc.debugging.EnableDebugging
import io.github.nexalloy.morphe.youtube.misc.privacy.SanitizeSharingLinks
import io.github.nexalloy.morphe.youtube.misc.settings.SettingsHook
import io.github.nexalloy.morphe.youtube.misc.whitelist.channelWhitelistPatch
import io.github.nexalloy.morphe.youtube.shared.YOUTUBE_MAIN_ACTIVITY_CLASS_TYPE
import io.github.nexalloy.morphe.youtube.video.audio.ForceOriginalAudio
import io.github.nexalloy.morphe.youtube.video.audio.ignoreAudioFocusPatch
import io.github.nexalloy.morphe.youtube.video.codecs.DisableVideoCodecs
import io.github.nexalloy.morphe.youtube.video.quality.VideoQuality
import io.github.nexalloy.morphe.youtube.video.speed.PlaybackSpeed
import io.github.nexalloy.patch
import org.luckypray.dexkit.wrap.DexMethod

val ExtensionHook = patch(name = "<ExtensionHook>") {
    injectHostClassLoaderToSelf(this::class.java.classLoader!!, classLoader)
    hookExtensionClassLoading(this::class.java.classLoader!!)
    DexMethod("$YOUTUBE_MAIN_ACTIVITY_CLASS_TYPE->onCreate(Landroid/os/Bundle;)V").hookMethod {
        before {
            val mainActivity = it.thisObject as Activity
            mainActivity.addModuleAssets()
            Utils.setContext(mainActivity)
        }
    }

    ExtensionResourceHook.run(this)
}

private val overrides = mutableMapOf<Long, (Boolean) -> Boolean>()

fun insertLiteralOverride(id: Long, override: Boolean = false) {
    insertLiteralOverride(id) { override }
}

fun insertLiteralOverride(id: Long, override: (Boolean) -> Boolean) {
    // Morphe inserts each override directly after move-result, so the newest runs first.
    overrides.merge(id, override) { previous, added ->
        { original -> previous(added(original)) }
    }
}

val FeatureOverride = patch {
    dependsOn(VersionCheck)

    // NexAlloy: the indexed reader can delegate to the plain reader. On 21.42+
    // keep both if a direct call uses an overridden ID or any ID is unresolved.
    // Check new reader signatures here and in directBooleanFeatureFlagIds together.
    val needsPlainReader = !is_21_42_or_greater || runCatching {
        ::directBooleanFeatureFlagIds.result.any(overrides::containsKey)
    }.getOrDefault(true)
    val methods = buildList {
        if (needsPlainReader) add(::experimentalBooleanFeatureFlagFingerprint.method)
        if (is_21_42_or_greater) add(::experimentalIndexedBooleanFeatureFlagFingerprint.method)
    }
    methods.forEach { method ->
        // NexAlloy: read just the flag ID without copying the arguments on every lookup.
        val flagIndex = method.parameterCount - 2
        hook(method).setPriority(XposedInterface.PRIORITY_DEFAULT - 1).intercept { chain ->
            val original = chain.proceed()
            val override = overrides[chain.getArg(flagIndex) as Long] ?: return@intercept original
            override(original as Boolean)
        }
    }
}

val YouTubePatches = arrayOf(
    ExtensionHook,
    // Return YouTube Dislike caches whether Force RenderNext is included.
    EnableDebugging,
    BackgroundPlayback,
    changeHeaderPatch,
    SanitizeSharingLinks,
    HideAds,
    SponsorBlock,
    copyTextPatch,
    returnYouTubeDislikePatch,
    CopyVideoLinkButtonPatch,
    Downloads,
    postImageDownloadPatch,
    postTranslatePatch,
    HideShortsComponents,
    disableSignInToTVPopupPatch,
    DisableShortsResumingOnStartup,
    NavigationBar,
    SwipeControls,
    VideoQuality,
    HideLayoutComponents,
    HideVideoActionButtons,
    PlaybackSpeed,
    AutoCaptions,
    captionsInPipPatch,
    captionLanguagesPatch,
    transcriptSearchPatch,
    ForceOriginalAudio,
    ignoreAudioFocusPatch,
    DisableVideoCodecs,
    deArrowPatch,
    openSystemShareSheetPatch,
    seekbarPatch,
    addToQueuePatch,
    openChannelFromFeedMenuPatch,
    BypassImageRegionRestrictionsPatch,
    CheckRecycleBitmapMediaSession,
    changeStartPagePatch,
    channelSearchPatch,
    channelWhitelistPatch,
    // make sure settingsHook at end to build preferences
    SettingsHook,
    // NexAlloy: choose readers only after every insertLiteralOverride has registered its ID.
    FeatureOverride
)
