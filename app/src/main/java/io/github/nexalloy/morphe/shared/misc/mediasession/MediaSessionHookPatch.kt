package io.github.nexalloy.morphe.shared.misc.mediasession

import android.media.MediaMetadata
import android.media.session.MediaSession
import app.morphe.extension.shared.patches.MediaSessionPatch
import io.github.nexalloy.morphe.shared.MediaSessionSetMetadataFingerprint
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook

private val setMetadataHooks = mutableListOf<(MediaSession, MediaMetadata?) -> MediaMetadata?>()

internal fun addSetMetadataWithSessionHook(hook: (MediaSession, MediaMetadata?) -> MediaMetadata?) {
    setMetadataHooks += hook
}

internal val mediaSessionHookPatch = patch(
    description = "Hooks the metadata that the app gives to its media session and lets extension code control the session."
) {
    val setMetadata = MediaSession::class.java.getMethod("setMetadata", MediaMetadata::class.java)
    MediaSessionSetMetadataFingerprint.hookMethod(scopedHook(setMetadata) {
        before {
            val session = it.thisObject as MediaSession
            var metadata = it.args[0] as? MediaMetadata
            // First, so the other hooks can already use the session.
            MediaSessionPatch.onSetMetadata(session, metadata)
            for (hook in setMetadataHooks) metadata = hook(session, metadata)
            it.args[0] = metadata
        }
    })
}
