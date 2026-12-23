package io.github.nexalloy.morphe.youtube.layout.originaltitles

import android.media.MediaMetadata
import android.media.session.MediaSession
import android.text.Layout
import android.view.View
import android.widget.TextView
import app.morphe.extension.shared.patches.RenderNextRelayoutPatch
import app.morphe.extension.youtube.patches.originaltitles.RestoreOriginalTitlesPatch
import io.github.nexalloy.PatchExecutor
import io.github.nexalloy.morphe.ResourceType
import io.github.nexalloy.morphe.getResourceId
import io.github.nexalloy.morphe.shared.MediaSessionSetMetadataFingerprint
import io.github.nexalloy.morphe.shared.misc.litho.relayout.lithoRelayoutPatch
import io.github.nexalloy.morphe.shared.misc.proto.hookElement
import io.github.nexalloy.morphe.shared.misc.textcomponent.hookLithoSpannableString
import io.github.nexalloy.morphe.shared.misc.textcomponent.lithoSpannableStringPatch
import io.github.nexalloy.morphe.youtube.misc.litho.rendernext.TextPaintUnitSetLayoutFingerprint
import io.github.nexalloy.morphe.youtube.misc.litho.rendernext.hookRenderNextSpannableString
import io.github.nexalloy.morphe.youtube.misc.litho.rendernext.renderNextHookPatch
import io.github.nexalloy.morphe.youtube.misc.litho.rendernext.textPaintUnitDraw
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_13_or_greater
import io.github.nexalloy.morphe.youtube.misc.proto.elementProtoParserHookPatch
import io.github.nexalloy.morphe.youtube.video.videoid.VideoId
import io.github.nexalloy.morphe.youtube.video.videoid.hookBackgroundPlayVideoId
import io.github.nexalloy.morphe.youtube.video.videoid.hookVideoId
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook

internal val videoTitlesHookPatch = patch(
    description = "Hooks the video titles, video descriptions and channel descriptions."
) {
    dependsOn(
        VersionCheck,
        elementProtoParserHookPatch,
        lithoSpannableStringPatch,
        lithoRelayoutPatch,
        renderNextHookPatch,
        VideoId
    )

    // Elements are parsed on the main thread, where the original title cannot be fetched.
    // The element hook finds the translated title and starts fetching the original title,
    // and the text hook replaces the title text when the element is laid out. Titles not yet
    // fetched are shown as loading, and the Litho views are laid out again when fetched.
    hookElement(RestoreOriginalTitlesPatch::restoreOriginalTitle)
    hookLithoSpannableString(RestoreOriginalTitlesPatch::onLithoTextLoaded)
    hookRenderNextSpannableString(RestoreOriginalTitlesPatch::onLithoTextLoaded)

    // RenderNext sizes a title that is loading for the loading text, which is drawn as a placeholder
    // until the title is found. The text hook of RenderNext is used from 21.13.
    if (is_21_13_or_greater) {
        TextPaintUnitSetLayoutFingerprint.hookMethod {
            before {
                // The layout is the last parameter.
                it.args[it.args.lastIndex] = RenderNextRelayoutPatch.onRenderNextTextLayoutSet(it.args.last() as Layout?)
            }
        }

        // An element can be laid out before it's shown, and its title fetched meanwhile,
        // so a placeholder is checked again when it's drawn.
        ::textPaintUnitDraw.hookMethod {
            before { RenderNextRelayoutPatch.onRenderNextTextDrawn(it.thisObject) }
        }
    }

    // The original description is fetched when the video is opened,
    // and replaced when the description panel is opened.
    hookVideoId(RestoreOriginalTitlesPatch::newVideoLoaded)
    hookBackgroundPlayVideoId(RestoreOriginalTitlesPatch::newVideoLoaded)

    // The title of the media notification.
    val setMetadata = MediaSession::class.java.getMethod("setMetadata", MediaMetadata::class.java)
    MediaSessionSetMetadataFingerprint.hookMethod(scopedHook(setMetadata) {
        before {
            it.args[0] = RestoreOriginalTitlesPatch.restoreMediaMetadataTitle(
                it.thisObject as MediaSession, it.args[0] as? MediaMetadata
            )
        }
    })

    // The playlist panel on the watch page does not use Litho.
    hookPlaylistPanelVideoTitle(RestoreOriginalTitlesPatch::restoreOriginalTitle)

    val findViewById = View::class.java.getMethod("findViewById", Int::class.javaPrimitiveType)

    // Compact videos do not use Litho, such as the videos of the watch history.
    hookCompactVideoTitle(RestoreOriginalTitlesPatch::restoreOriginalTitle)

    // The suggested video at the end of a video in fullscreen does not use Litho.
    val rendererGetter = ::suggestedVideoRendererGetter.method
    val suggestedId = ::suggestedVideoIdField.field
    val suggestedTitle = ::suggestedVideoTitleField.field
    val setTitle = TextView::class.java.getMethod("setText", CharSequence::class.java)
    SuggestedVideoEndScreenBindFingerprint.hookMethod(scopedHook(rendererGetter) {
        after {
            if (innerDepth == 0 && !it.hasThrowable()) {
                outerParam.setObjectExtra("suggestedVideoRenderer", it.result)
                outerParam.setObjectExtra("suggestedVideoTitleView", suggestedTitle.get(it.thisObject))
            }
        }
    })
    SuggestedVideoEndScreenBindFingerprint.hookMethod(scopedHook(setTitle) {
        after {
            if (innerDepth == 0 && !it.hasThrowable() &&
                it.thisObject === outerParam.getObjectExtra("suggestedVideoTitleView")
            ) {
                val renderer = outerParam.getObjectExtra("suggestedVideoRenderer") ?: return@after
                RestoreOriginalTitlesPatch.restoreOriginalTitle(
                    it.thisObject as TextView, suggestedId.get(renderer) as? String
                )
            }
        }
    })

    // The video information shown while the video is loading shows the title of the element that opened the video,
    // which can be marked with the video id.
    val loadingTitleId = getResourceId(ResourceType.ID, "title")
    LoadingVideoInformationBindFingerprint.hookMethod(scopedHook(findViewById) {
        after {
            if (innerDepth == 0 && it.args[0] == loadingTitleId) {
                RestoreOriginalTitlesPatch.restoreLoadingVideoTitle(it.result as? TextView)
            }
        }
    })

    // The fullscreen engagement overlay shows the title of the opened video without the video id.
    val engagementTitleId = getResourceId(ResourceType.ID, "engagement_title")
    FullscreenEngagementOverlayFingerprint.hookMethod(scopedHook(findViewById) {
        after {
            if (innerDepth == 0 && it.args[0] == engagementTitleId) {
                RestoreOriginalTitlesPatch.restorePlayerTitle(it.result as? TextView)
            }
        }
    })

    // The minimal miniplayer shows the title of the opened video without the video id.
    val floatyTitleId = getResourceId(ResourceType.ID, "floaty_title")
    MinimalMiniplayerTitleViewFingerprint.hookMethod(scopedHook(findViewById) {
        after {
            if (innerDepth == 0 && it.args[0] == floatyTitleId) {
                RestoreOriginalTitlesPatch.restorePlayerTitle(it.result as? TextView)
            }
        }
    })

    // The next video of the collapsed playlist panel does not include the video id.
    val nextVideoTitleId = getResourceId(ResourceType.ID, "next_video_title")
    ::nextVideoTitleViewMethods.dexMethodList.forEach { method ->
        method.hookMethod(scopedHook(findViewById) {
            after {
                if (innerDepth == 0 && it.args[0] == nextVideoTitleId) {
                    RestoreOriginalTitlesPatch.restoreKnownTitles(it.result as? TextView)
                }
            }
        })
    }
}

/** Calls the extension after the title of a video of the playlist panel is set. */
internal fun PatchExecutor.hookPlaylistPanelVideoTitle(callback: (TextView?, String?) -> Unit) {
    val titleFields = ::playlistPanelTitleFields.fieldList
    val videoIdFields = ::playlistPanelVideoIdFields.fieldList
    ::playlistPanelVideoBindMethods.dexMethodList.forEach { method ->
        val holderClass = method.toMethod().declaringClass
        val titleField = titleFields.single { it.declaringClass == holderClass }
        // Video id is stored in a field of the view holder.
        val videoIdField = videoIdFields.single { it.declaringClass == holderClass }
        method.hookMethod {
            after {
                if (it.hasThrowable()) return@after
                callback(
                    titleField.get(it.thisObject) as? TextView,
                    videoIdField.get(it.thisObject) as? String
                )
            }
        }
    }
}

/** Calls the extension after the title of a compact video is set. */
internal fun PatchExecutor.hookCompactVideoTitle(callback: (TextView?, String?) -> Unit) {
    val compactId = ::compactVideoIdField.field
    val compactTitle = ::compactVideoTitleViewField.field
    CompactVideoBindFingerprint.hookMethod(scopedHook(::compactVideoTitleSetter.method) {
        after {
            if (innerDepth == 0 && !it.hasThrowable()) {
                callback(
                    compactTitle.get(it.thisObject) as? TextView,
                    compactId.get(outerParam.args[1]) as? String
                )
            }
        }
    })
}
