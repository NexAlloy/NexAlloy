/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 */

package io.github.nexalloy.morphe.music.interaction.downloads

import android.graphics.drawable.Drawable
import android.widget.TextView
import app.morphe.extension.music.patches.downloads.InAppDownloadState
import app.morphe.extension.music.patches.downloads.InAppDownloadState.EndpointResolver
import app.morphe.extension.music.patches.downloads.InAppDownloadState.TrackStore
import app.morphe.extension.shared.ResourceUtils
import com.google.common.util.concurrent.ListenableFuture
import io.github.nexalloy.PatchExecutor
import io.github.nexalloy.createProxy
import io.github.nexalloy.morphe.music.layout.hide.flyoutmenu.MenuItemIconFingerprint
import io.github.nexalloy.morphe.shared.misc.litho.context.ConversionContext
import io.github.nexalloy.morphe.shared.misc.textcomponent.TextComponentLookupFingerprint
import io.github.nexalloy.morphe.shared.misc.textcomponent.textComponentTextField
import io.github.nexalloy.scopedHook
import java.util.concurrent.Executor
import java.util.concurrent.Future

/**
 * Shows the downloaded songs in their menus, and asks to remove the download
 * when the download button of a downloaded song is tapped.
 */
internal fun PatchExecutor.hookInAppDownloadState(parseCommand: (ByteArray) -> Any) {
    // The resolver of the offline video endpoint is created when a download is first tapped.
    val resolve = MusicOfflineVideoEndpointFingerprint.method
    MusicOfflineVideoEndpointConstructorFingerprint.hookMethod {
        after {
            if (it.hasThrowable()) return@after
            InAppDownloadState.setEndpointResolver(it.thisObject.createProxy { reference ->
                EndpointResolver { bytes ->
                    reference.get()?.let { resolver ->
                        resolve.invoke(resolver, parseCommand(bytes), HashMap<Any, Any>())
                    }
                }
            })
        }
    }

    val read = ::readTrackStateMethod.method
    val complete = ::trackDownloadCompleteMethod.method
    val addListener = read.returnType.getMethod("addListener", Runnable::class.java, Executor::class.java)
    MusicTrackStoreConstructorFingerprint.hookMethod {
        after { param ->
            if (param.hasThrowable()) return@after
            val store = param.thisObject
            InAppDownloadState.setTrackStore(object : TrackStore {
                override fun patch_readTrackState(videoId: String): ListenableFuture<*> {
                    // Music has its own Guava classes. Only java.util.concurrent.Future is shared.
                    @Suppress("UNCHECKED_CAST")
                    val future = read.invoke(store, videoId) as Future<Any?>
                    return object : ListenableFuture<Any?>, Future<Any?> by future {
                        override fun addListener(listener: Runnable, executor: Executor) {
                            addListener.invoke(future, listener, executor)
                        }
                    }
                }

                override fun patch_isDownloadComplete(state: Any?) = complete.invoke(store, state) as Boolean
            })
        }
    }

    // Ask to remove the download instead of showing "Video already saved".
    val videoId = ::alreadySavedVideoIdField.field
    val alreadySaved = ResourceUtils.getStringIdentifier("video_already_added_to_offline")
    MusicVideoAlreadySavedFingerprint.hookMethod(scopedHook(::showAlreadySavedMessageMethod.method) {
        before {
            if (it.args[0] == alreadySaved &&
                InAppDownloadState.onAlreadySaved { videoId.get(outerParam.thisObject) as String }
            ) it.result = null
        }
    })

    // Native menus, such as the menus of the downloads list, bind their labels to text views.
    val setText = TextView::class.java.getMethod("setText", CharSequence::class.java)
    MenuItemIconFingerprint.hookMethod(scopedHook(setText) {
        after {
            if (!it.hasThrowable()) InAppDownloadState.onNativeMenuLabelBound(it.thisObject as TextView)
        }
    })

    // Litho menus reuse the labels they cached, so the label is updated when it's bound.
    val text = ::textComponentTextField.field
    TextComponentLookupFingerprint.hookMethod {
        after {
            if (it.hasThrowable()) return@after
            val data = it.result ?: return@after
            val original = text.get(data) as? CharSequence ?: return@after
            val updated = InAppDownloadState.onLithoMenuLabelBound(original)
            if (updated !== original) text.set(data, updated)
        }
    }

    hookLithoDownloadIcon()
}

private fun PatchExecutor.hookLithoDownloadIcon() {
    // The converter and Glide target both hold the original Elements image source.
    val resourceId = ::imageSourceResourceIdMethod.method
    val context = ::androidContextField.field
    val image = ::glideImageField.field
    val source = ::imageSourceField.field
    ElementsImageConverterFingerprint.hookMethod {
        after {
            if (it.hasThrowable() || !InAppDownloadState.isMenuSyncEnabled()) return@after
            val builder = it.result ?: return@after
            val imageSource = source.get(image.get(builder) ?: return@after) ?: return@after
            val id = resourceId.invoke(null, context.get(it.args[0]), imageSource) as Int
            InAppDownloadState.markLithoMenuIcon(ConversionContext(it.args[1]), imageSource, id)
        }
    }

    // Wrap the final drawable after the app has applied the native theme and image styling.
    ElementsImageTargetFingerprint.hookMethod {
        after {
            if (!it.hasThrowable()) {
                it.result = InAppDownloadState.wrapLithoMenuIcon(it.result as? Drawable, it.args[1])
            }
        }
    }
}
