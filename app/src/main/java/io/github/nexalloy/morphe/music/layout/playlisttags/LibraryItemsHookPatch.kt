package io.github.nexalloy.morphe.music.layout.playlisttags

import app.morphe.extension.music.patches.DownloadsPatch
import app.morphe.extension.music.patches.PlaylistTagsPatch
import app.morphe.extension.music.patches.smartdownloads.sync.SmartSyncManager
import io.github.nexalloy.patch

/** The list view and the grid view of the Library each have their own presenter. */
internal val libraryItemsHookPatch = patch {
    val message = classLoader.loadClass("com.google.protobuf.MessageLite")
    val wrapped = ::libraryGridMessage.field
    // Smart downloads only hides the backup playlist. It never rebinds the presenters.
    listOf(GridRendererItemsFingerprint, LibraryGridItemsFingerprint).forEach { items ->
        items.hookMethod {
            after {
                if (it.hasThrowable() || !SmartSyncManager.isHidingPlaylist()) return@after
                val original = it.result as? List<*> ?: return@after
                val filtered = original.filterNot { item ->
                    val proto = if (wrapped.declaringClass.isInstance(item)) wrapped.get(item) else item
                    message.isInstance(proto) && PlaylistTagsPatch.isBackupPlaylist(DownloadsPatch.serializeMessage(proto))
                }
                if (filtered.size != original.size) it.result = filtered
            }
        }
    }
}
