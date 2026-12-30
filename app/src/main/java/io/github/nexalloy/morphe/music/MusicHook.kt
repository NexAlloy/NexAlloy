package io.github.nexalloy.morphe.music

import io.github.nexalloy.ExtensionResourceHook
import io.github.nexalloy.hookExtensionClassLoading
import io.github.nexalloy.injectHostClassLoaderToSelf
import io.github.nexalloy.morphe.music.ad.hideAdsPatch
import io.github.nexalloy.morphe.music.interaction.downloads.downloadsPatch
import io.github.nexalloy.morphe.music.interaction.downloads.smartDownloadsPatch
import io.github.nexalloy.morphe.music.misc.audio.EnableExclusiveAudioPlayback
import io.github.nexalloy.morphe.music.layout.buttons.navigation.navigationBarPatch
import io.github.nexalloy.morphe.music.misc.backgroundplayback.BackgroundPlayback
import io.github.nexalloy.morphe.music.misc.debugging.EnableDebugging
import io.github.nexalloy.morphe.music.misc.privacy.SanitizeSharingLinks
import io.github.nexalloy.morphe.music.misc.settings.SettingsHook
import io.github.nexalloy.morphe.music.video.audio.ignoreAudioFocusPatch
import io.github.nexalloy.morphe.shared.misc.CheckRecycleBitmapMediaSession
import io.github.nexalloy.patch

// NexAlloy: let Music extension classes resolve host classes, such as AppCheckPatch.
private val ExtensionHook = patch(name = "<ExtensionHook>") {
    injectHostClassLoaderToSelf(this::class.java.classLoader!!, classLoader)
    hookExtensionClassLoading(this::class.java.classLoader!!)
    ExtensionResourceHook.run(this)
}

val YTMusicPatches = arrayOf(
    ExtensionHook,
    BackgroundPlayback,
    navigationBarPatch,
    hideAdsPatch,
    downloadsPatch,
    smartDownloadsPatch,
    EnableExclusiveAudioPlayback,
    ignoreAudioFocusPatch,
    CheckRecycleBitmapMediaSession,
    EnableDebugging,
    SanitizeSharingLinks,
    SettingsHook
)
