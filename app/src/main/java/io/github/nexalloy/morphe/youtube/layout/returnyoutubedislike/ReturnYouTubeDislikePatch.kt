package io.github.nexalloy.morphe.youtube.layout.returnyoutubedislike

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.text.TextPaint
import app.morphe.extension.shared.patches.RenderNextElementsPatch
import app.morphe.extension.youtube.patches.ReturnYouTubeDislikePatch
import app.morphe.extension.youtube.patches.ReturnYouTubeDislikeVideoDetailsPatch
import io.github.nexalloy.morphe.setExtensionIsPatchIncluded
import io.github.nexalloy.morphe.shared.layout.returnyoutubedislike.hookLikeDislikeButtons
import io.github.nexalloy.morphe.shared.layout.returnyoutubedislike.hookVoteRequests
import io.github.nexalloy.morphe.shared.layout.returnyoutubedislike.returnYouTubeDislikePreferences
import io.github.nexalloy.morphe.shared.misc.proto.hookElement
import io.github.nexalloy.morphe.shared.misc.settings.preference.ListPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.shared.misc.textcomponent.hookLithoSpannableString
import io.github.nexalloy.morphe.shared.misc.textcomponent.lithoSpannableStringPatch
import io.github.nexalloy.morphe.shared.misc.textcomponent.textComponentPatch
import io.github.nexalloy.morphe.youtube.misc.feedcards.feedVideoCardsHookPatch
import io.github.nexalloy.morphe.youtube.misc.fix.videoactionbar.restoreOldVideoActionBarPatch
import io.github.nexalloy.morphe.youtube.misc.litho.rendernext.hookRenderNextBackgroundColor
import io.github.nexalloy.morphe.youtube.misc.litho.rendernext.hookRenderNextImageDraw
import io.github.nexalloy.morphe.youtube.misc.litho.rendernext.hookRenderNextLayout
import io.github.nexalloy.morphe.youtube.misc.litho.rendernext.hookRenderNextTouch
import io.github.nexalloy.morphe.youtube.misc.litho.rendernext.renderNextHookPatch
import io.github.nexalloy.morphe.youtube.misc.playertype.PlayerTypeHook
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_23_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_31_or_greater
import io.github.nexalloy.morphe.youtube.misc.proto.elementProtoParserHookPatch
import io.github.nexalloy.morphe.youtube.misc.proto.entityPayloadHookPatch
import io.github.nexalloy.morphe.youtube.misc.proto.hookEntityPayload
import io.github.nexalloy.morphe.youtube.misc.settings.PreferenceScreen
import io.github.nexalloy.morphe.youtube.video.information.VideoInformationPatch
import io.github.nexalloy.morphe.youtube.video.videoid.VideoId
import io.github.nexalloy.morphe.youtube.video.videoid.hookPlayerResponseVideoId
import io.github.nexalloy.morphe.youtube.video.videoid.hookVideoId
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook

val returnYouTubeDislikePatch = patch(
    name = "Return YouTube Dislike",
    description = "Adds an option to show the dislike count of videos with Return YouTube Dislike, " +
            "and the like count and like ratio on the thumbnails of feed videos."
) {
    dependsOn(
        textComponentPatch,
        lithoSpannableStringPatch,
        VideoId,
        VideoInformationPatch,
        PlayerTypeHook,
        restoreOldVideoActionBarPatch,
        // Finds the feed video cards for the like counts on their thumbnails.
        feedVideoCardsHookPatch,
        elementProtoParserHookPatch,
        entityPayloadHookPatch,
        // Finds the like and dislike buttons drawn by RenderNext.
        renderNextHookPatch,
        VersionCheck
    )

    PreferenceScreen.RETURN_YOUTUBE_DISLIKE.addPreferences(
        *returnYouTubeDislikePreferences(
            SwitchPreference("morphe_ryd_feed_like_count"),
            SwitchPreference("morphe_ryd_feed_like_ratio"),
            ListPreference("morphe_ryd_feed_counts_position")
        )
    )

    setExtensionIsPatchIncluded(ReturnYouTubeDislikePatch::class.java)

    // region Inject newVideoLoaded event handler to update dislikes when a new video is loaded.

    hookVideoId(ReturnYouTubeDislikePatch::newVideoLoaded)

    // Hook the player response video ID, to start loading RYD sooner in the background.
    hookPlayerResponseVideoId(ReturnYouTubeDislikePatch::preloadVideoId)

    // endregion

    // Send the votes of the like, dislike and remove like button clicks to the API.
    hookVoteRequests(ReturnYouTubeDislikePatch::sendVote)

    hookLithoSpannableString(ReturnYouTubeDislikePatch::onLithoTextLoaded)

    hookLikeDislikeButtons(
        ReturnYouTubeDislikePatch::onComponentHostContentDescription,
        ReturnYouTubeDislikePatch::onYogaSetWidth
    )

    // The buttons drawn by RenderNext are found by the element keys of their views.
    if (is_21_23_or_greater) {
        hookRenderNextLayout(ReturnYouTubeDislikePatch::onRenderNextLayout)
    }

    // Shows the dislikes after the icon of the dislike button that RenderNext draws. RenderNext measures
    // the like count with room for the dislikes, and the icon is drawn before the room.
    if (is_21_31_or_greater) {
        val paint = ::numberTextPaint.field
        RenderNextRollingNumberMeasureFingerprint.hookMethod(scopedHook(::measureNumber.method) {
            before {
                if (innerDepth == 0) {
                    ReturnYouTubeDislikePatch.onNumberMeasured(paint.get(it.thisObject) as TextPaint, it.args[0] as String)
                }
            }
            after {
                if (innerDepth == 0 && !it.hasThrowable()) {
                    it.result = ReturnYouTubeDislikePatch.getNumberWidth(it.result as Float)
                }
            }
        })

        // NexAlloy: the draw call receives the left bound plus the centering offset.
        // Only move the number bitmap, not the background or border drawn by the same unit.
        RenderNextElementsPatch.rollingNumberPaintUnitClass = RenderNextRollingNumberDrawFingerprint.declaredClass
        val bitmap = ::numberBitmap.field
        val canvases = listOf(Canvas::class.java, Class.forName("android.graphics.RecordingCanvas"))
        canvases.map {
            it.getMethod("drawBitmap", Bitmap::class.java, Float::class.javaPrimitiveType,
                Float::class.javaPrimitiveType, Paint::class.java)
        }.distinct().forEach { drawBitmap ->
            RenderNextRollingNumberDrawFingerprint.hookMethod(scopedHook(drawBitmap) {
                before {
                    val unit = outerParam.thisObject
                    if (innerDepth != 0 || it.thisObject !== outerParam.args[0] || it.args[0] !== bitmap.get(unit)) return@before
                    val bounds = RenderNextElementsPatch.PAINT_UNIT.get(unit)?.patch_getBounds() ?: return@before
                    val offset = (it.args[1] as Float) - bounds.left
                    it.args[1] = bounds.left + ReturnYouTubeDislikePatch.getNumberOffset(unit, offset)
                }
            })
        }

        hookRenderNextImageDraw(ReturnYouTubeDislikePatch::isRenderNextImageHidden)
        hookRenderNextBackgroundColor(ReturnYouTubeDislikePatch::getRenderNextColor)
        hookRenderNextTouch(ReturnYouTubeDislikePatch::onRenderNextTouch)
    }

    // Finds the like counts of the player, and replaces the text shown for hidden likes
    // when Force RenderNext draws the button with RenderNext. Empties them with 'Hide like count'.
    hookEntityPayload(ReturnYouTubeDislikePatch::onLikeCountLoaded)

    // Adds a dislikes row to the 'Video details' section of the description.
    hookElement(ReturnYouTubeDislikeVideoDetailsPatch::addDislikesRow)
}
