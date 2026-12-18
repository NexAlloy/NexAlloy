package io.github.nexalloy.morphe.youtube.layout.dearrow

import android.graphics.drawable.Drawable
import android.text.Layout
import android.view.MotionEvent
import android.view.View
import app.morphe.extension.youtube.patches.dearrow.DeArrowPatch
import app.morphe.extension.youtube.patches.dearrow.DeArrowTitleIcon
import app.morphe.extension.youtube.patches.dearrow.DeArrowVoteButton
import app.morphe.extension.youtube.settings.preference.DeArrowAboutPreference
import app.morphe.extension.youtube.settings.preference.DeArrowAccountPreferenceCategory
import app.morphe.extension.youtube.settings.preference.DeArrowGuidelinesPreference
import app.morphe.extension.youtube.settings.preference.DeArrowPrivateUserIdPreference
import app.morphe.extension.youtube.settings.preference.DeArrowTimeStepPreference
import app.morphe.extension.youtube.settings.preference.DeArrowVoteButtonSwitchPreference
import app.morphe.extension.youtube.videoplayer.PlayerButton
import io.github.nexalloy.PatchExecutor
import io.github.nexalloy.morphe.setExtensionIsPatchIncluded
import io.github.nexalloy.morphe.shared.misc.glide.GlideRequestBuilderIntoFingerprint
import io.github.nexalloy.morphe.shared.misc.glide.GlideRequestBuilderLoadGenericFingerprint
import io.github.nexalloy.morphe.shared.misc.glide.GlideViewTargetGetRequestFingerprint
import io.github.nexalloy.morphe.shared.misc.glide.glideBeginRequest
import io.github.nexalloy.morphe.shared.misc.glide.glideClearRequest
import io.github.nexalloy.morphe.shared.misc.glide.glideImageModel
import io.github.nexalloy.morphe.shared.misc.glide.glideTargetView
import io.github.nexalloy.morphe.shared.misc.litho.relayout.lithoRelayoutPatch
import io.github.nexalloy.morphe.shared.misc.settings.preference.InputType
import io.github.nexalloy.morphe.shared.misc.settings.preference.ListPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.NonInteractivePreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceCategory
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceScreenPreference.Sorting
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.TextPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.screenInfoPreferenceCategory
import io.github.nexalloy.morphe.shared.misc.settings.preference.switchesDialogPreference
import io.github.nexalloy.morphe.youtube.interaction.posttranslate.postDrawableLayoutField
import io.github.nexalloy.morphe.youtube.layout.originaltitles.videoTitlesHookPatch
import io.github.nexalloy.morphe.youtube.misc.imageurlhook.addImageUrlErrorCallbackHook
import io.github.nexalloy.morphe.youtube.misc.imageurlhook.addImageUrlHook
import io.github.nexalloy.morphe.youtube.misc.imageurlhook.addImageUrlSuccessCallbackHook
import io.github.nexalloy.morphe.youtube.misc.imageurlhook.cronetImageUrlHookPatch
import io.github.nexalloy.morphe.youtube.misc.litho.rendernext.hookRenderNextTouch
import io.github.nexalloy.morphe.youtube.misc.litho.rendernext.imageDrawables
import io.github.nexalloy.morphe.youtube.misc.navigation.NavigationBarHook
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_12_or_greater
import io.github.nexalloy.morphe.youtube.misc.playercontrols.addPlayerTopButton
import io.github.nexalloy.morphe.youtube.misc.playercontrols.playerTopButtonsPatch
import io.github.nexalloy.morphe.youtube.misc.settings.PreferenceScreen
import io.github.nexalloy.morphe.youtube.video.information.VideoInformationPatch
import io.github.nexalloy.patch
import java.lang.reflect.Modifier

val deArrowPatch = patch(
    name = "DeArrow",
    description = "Adds options to replace video thumbnails and titles using the DeArrow API, " +
            "or replace video thumbnails with image captures from the video.",
) {
    dependsOn(
        VersionCheck,
        NavigationBarHook,
        playerTopButtonsPatch,
        VideoInformationPatch,
        cronetImageUrlHookPatch,
        // Thumbnails that fail to load are loaded again by mounting the Litho views again.
        lithoRelayoutPatch,
        // Titles are replaced by the same hooks that restore the original titles.
        videoTitlesHookPatch,
    )
    fun thumbnailPreference(key: String, titleKey: String) = ListPreference(
        key = key,
        titleKey = titleKey,
        entriesKey = "morphe_dearrow_thumbnail_options_entries",
        entryValuesKey = "morphe_dearrow_thumbnail_options_entry_values"
    )

    PreferenceScreen.DEARROW.addPreferences(
        PreferenceCategory(
            key = "morphe_dearrow_titles_category",
            titleKey = "morphe_dearrow_titles_title",
            sorting = Sorting.UNSORTED,
            preferences = setOf(
                switchesDialogPreference(
                    key = "morphe_dearrow_titles_where",
                    preferences = setOf(
                        SwitchPreference("morphe_dearrow_titles_home"),
                        SwitchPreference("morphe_dearrow_titles_subscription"),
                        SwitchPreference("morphe_dearrow_titles_library"),
                        SwitchPreference("morphe_dearrow_titles_player"),
                        SwitchPreference("morphe_dearrow_titles_search"),
                    )
                ),
                SwitchPreference("morphe_dearrow_titles_icon", summary = true),
                SwitchPreference("morphe_dearrow_clean_up_titles", summary = true),
                SwitchPreference("morphe_dearrow_vote_button", summary = true,
                    tag = DeArrowVoteButtonSwitchPreference::class.java),
                SwitchPreference("morphe_dearrow_casual_mode", summary = true),
                TextPreference("morphe_dearrow_casual_mode_min_votes", inputType = InputType.NUMBER)
            )
        ),
        PreferenceCategory(
            key = "morphe_dearrow_thumbnails_category",
            titleKey = "morphe_dearrow_thumbnails_title",
            sorting = Sorting.UNSORTED,
            preferences = setOf(
                thumbnailPreference("morphe_dearrow_thumbnail_home", "morphe_dearrow_titles_home_title"),
                thumbnailPreference("morphe_dearrow_thumbnail_subscription", "morphe_dearrow_titles_subscription_title"),
                thumbnailPreference("morphe_dearrow_thumbnail_library", "morphe_dearrow_titles_library_title"),
                thumbnailPreference("morphe_dearrow_thumbnail_player", "morphe_dearrow_titles_player_title"),
                thumbnailPreference("morphe_dearrow_thumbnail_search", "morphe_dearrow_titles_search_title"),
                NonInteractivePreference("morphe_dearrow_thumbnail_stills_about"),
                ListPreference("morphe_dearrow_thumbnail_stills_time"),
                SwitchPreference("morphe_dearrow_unblur_thumbnails", summary = true)
            )
        ),
        PreferenceCategory(
            key = "morphe_dearrow_general_category",
            titleKey = "morphe_general_title",
            sorting = Sorting.UNSORTED,
            preferences = setOf(
                TextPreference("morphe_dearrow_api_url"),
                SwitchPreference("morphe_dearrow_anonymize", summary = true),
                SwitchPreference("morphe_dearrow_connection_toast",
                    titleKey = "morphe_toast_on_connection_error_title", summary = true)
            )
        ),
        PreferenceCategory(
            key = "morphe_dearrow_submitting_category",
            titleKey = "morphe_dearrow_submitting_title",
            sorting = Sorting.UNSORTED,
            preferences = setOf(
                NonInteractivePreference("morphe_dearrow_guidelines",
                    tag = DeArrowGuidelinesPreference::class.java,
                    selectable = true),
                TextPreference("morphe_dearrow_vote_time_step", inputType = InputType.NUMBER,
                    titleKey = "morphe_time_adjustment_step_title",
                    tag = DeArrowTimeStepPreference::class.java),
                TextPreference("morphe_sb_private_user_id_Do_Not_Share",
                    titleKey = "morphe_private_user_id_title",
                    summaryKey = "morphe_dearrow_private_user_id_summary",
                    tag = DeArrowPrivateUserIdPreference::class.java)
            ),
            tag = DeArrowAccountPreferenceCategory::class.java
        ),
        screenInfoPreferenceCategory(
            key = "morphe_dearrow_about_category",
            preferences = setOf(
                NonInteractivePreference(
                    "morphe_dearrow_about",
                    titleKey = null,
                    // Custom about preference with link to the DeArrow website.
                    tag = DeArrowAboutPreference::class.java,
                    selectable = true
                )
            )
        )
    )
    // Other patches use DeArrow only if this patch is included.
    setExtensionIsPatchIncluded(DeArrowPatch::class.java)

    addPlayerTopButton(PlayerButton.DEARROW_VOTE, DeArrowVoteButton::initializeTopButton)

    GlideRequestBuilderLoadGenericFingerprint.hookMethod {
        before { it.args[0] = DeArrowPatch.getImageModel(it.args[0]) }
    }
    addImageUrlHook(DeArrowPatch::overrideImageURL)
    addImageUrlSuccessCallbackHook(DeArrowPatch::handleCronetSuccess)
    addImageUrlErrorCallbackHook(DeArrowPatch::handleCronetFailure)

    // The views that load the thumbnails are remembered, so a thumbnail that is loaded again
    // mounts again only the Litho views that show the thumbnail, instead of all the shown Litho views.
    val model = ::glideImageModel.field
    val view = ::glideTargetView.field
    GlideRequestBuilderIntoFingerprint.hookMethod {
        before {
            val target = it.args[0]
            val imageView = if (view.declaringClass.isInstance(target)) view.get(target) as View? else null
            DeArrowPatch.onImageLoadStarted(imageView, target, model.get(it.thisObject))
        }
    }

    // A thumbnail that is loaded again with the same image model clears and begins again
    // the request of its view target, as Glide restarts failed requests.
    val getRequest = GlideViewTargetGetRequestFingerprint.method
    val clear = ::glideClearRequest.method
    val begin = ::glideBeginRequest.method
    DeArrowPatch.IMAGE_TARGET.register(getRequest.declaringClass) { target ->
        DeArrowPatch.ImageTargetInterface {
            val request = getRequest.invoke(target) ?: return@ImageTargetInterface false
            clear.invoke(request)
            begin.invoke(request)
            true
        }
    }

    if (is_21_12_or_greater) registerPaintUnitReload()

    // Litho texts handle touches only inside the bounds of the text, so a touch just above or before
    // the DeArrow icon of a title opens the video. Touches around the icon are moved onto the icon.
    val layoutField = ::postDrawableLayoutField.field
    listOf(
        LithoTextDrawableShouldHandleTouchEventFingerprint,
        LithoTextDrawableOnTouchEventFingerprint
    ).forEach { fingerprint ->
        fingerprint.hookMethod {
            before {
                it.args[0] = DeArrowTitleIcon.iconTouchEvent(
                    it.thisObject as Drawable, it.args[0] as MotionEvent, layoutField.get(it.thisObject) as Layout?
                )
            }
        }
    }

    // RenderNext draws its texts as paint units and handles touches itself,
    // so taps of the DeArrow icon are detected in its view groups instead.
    hookRenderNextTouch(DeArrowTitleIcon::onRenderNextTouch)
}

// RenderNext loads its images in image paint units, with Glide targets that have no view. From 21.12 a paint
// unit does not load again an image source that it loaded, so the thumbnail of a video whose DeArrow icon
// was tapped is not loaded with its new image model when the Litho views are mounted again.
// The paint unit forgets the source that it loaded, and loads its source again.
private fun PatchExecutor.registerPaintUnitReload() {
    val load = ImagePaintUnitLoadImageFingerprint.method
    val drawable = ::imageDrawables.fieldList.single { it.declaringClass == load.declaringClass }
    val loaded = ::loadedImageSource.field
    val pending = load.declaringClass.declaredFields.filter {
        !Modifier.isStatic(it.modifiers) && it.type == loaded.type && it != loaded
    }.onEach { it.isAccessible = true }
    DeArrowPatch.PAINT_UNIT.register(load.declaringClass) { unit ->
        DeArrowPatch.ImagePaintUnitInterface { context ->
            if (drawable.get(unit) == null) return@ImagePaintUnitInterface
            val source = pending.firstNotNullOfOrNull { it.get(unit) }
                ?: loaded.get(unit) ?: return@ImagePaintUnitInterface
            loaded.set(unit, null)
            // The source is loaded at once, like when the paint unit is drawn.
            if (load.parameterCount == 3) load.invoke(unit, context, source, false)
            else load.invoke(unit, context, source)
        }
    }

    val paintUnit = ::targetPaintUnit.field
    DeArrowPatch.PAINT_TARGET.register(paintUnit.declaringClass) { target ->
        DeArrowPatch.ImagePaintUnitTargetInterface { paintUnit.get(target) }
    }
}
