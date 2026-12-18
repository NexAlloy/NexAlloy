package io.github.nexalloy.morphe.youtube.layout.sponsorblock

import android.graphics.Canvas
import android.graphics.Rect
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import app.morphe.extension.shared.ResourceUtils
import app.morphe.extension.shared.sponsorblock.objects.SegmentCategoryPreference
import app.morphe.extension.shared.sponsorblock.ui.SponsorBlockAboutPreference
import app.morphe.extension.youtube.settings.preference.ChannelWhitelistPreference
import app.morphe.extension.youtube.sponsorblock.SponsorBlockUtils
import app.morphe.extension.youtube.sponsorblock.YouTubeSponsorBlockConfig
import app.morphe.extension.youtube.sponsorblock.preferences.SponsorBlockApiUrlPreference
import app.morphe.extension.youtube.sponsorblock.preferences.SponsorBlockGuidelinesPreference
import app.morphe.extension.youtube.sponsorblock.preferences.SponsorBlockImportExportPreference
import app.morphe.extension.youtube.sponsorblock.preferences.SponsorBlockPlayerButtonSwitchPreference
import app.morphe.extension.youtube.sponsorblock.preferences.SponsorBlockPrivateUserIdPreference
import app.morphe.extension.youtube.sponsorblock.preferences.SponsorBlockSegmentStepPreference
import app.morphe.extension.youtube.sponsorblock.ui.SponsorBlockButton
import app.morphe.extension.youtube.sponsorblock.ui.SponsorBlockStatsPreferenceCategory
import app.morphe.extension.youtube.sponsorblock.ui.SponsorBlockViewController
import app.morphe.extension.youtube.videoplayer.PlayerButton
import io.github.nexalloy.morphe.shared.misc.settings.preference.BasePreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.InputType
import io.github.nexalloy.morphe.shared.misc.settings.preference.ListPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.NonInteractivePreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceCategory
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceScreenPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.TextPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.screenInfoPreferenceCategory
import io.github.nexalloy.morphe.youtube.interaction.downloads.OfflineVideoEndpointFingerprint
import io.github.nexalloy.morphe.youtube.misc.playercontrols.addPlayerTopButton
import io.github.nexalloy.morphe.youtube.misc.playercontrols.disableNewPlayerControlsFeatureFlag
import io.github.nexalloy.morphe.youtube.misc.playercontrols.playerTopButtonsPatch
import io.github.nexalloy.morphe.youtube.misc.playertype.PlayerTypeHook
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_36_or_greater
import io.github.nexalloy.morphe.youtube.misc.settings.PreferenceScreen
import io.github.nexalloy.morphe.youtube.video.information.SeekFingerprint
import io.github.nexalloy.morphe.youtube.video.information.VideoInformationPatch
import io.github.nexalloy.morphe.youtube.video.information.onCreateHook
import io.github.nexalloy.morphe.youtube.video.information.videoTimeHook
import io.github.nexalloy.morphe.youtube.video.videoid.VideoId
import io.github.nexalloy.morphe.youtube.video.videoid.hookBackgroundPlayVideoId
import io.github.nexalloy.morphe.youtube.video.videoid.hookVideoId
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook
import org.luckypray.dexkit.wrap.DexMethod

public fun categoryPreference(settingKey: String): BasePreference =
    object : BasePreference(
        settingKey,
        null,
        null,
        null,
        null,
        null,
        SegmentCategoryPreference::class.java
    ) {}

private val overlayCallbacks = mutableListOf<(ViewGroup) -> Unit>()

internal fun onControlsOverlayCreated(callback: (ViewGroup) -> Unit) {
    overlayCallbacks += callback
}

internal val controlsOverlayHookPatch = patch {
    val layoutId = ResourceUtils.getLayoutIdentifier("size_adjustable_youtube_controls_overlay")
    val overlayId = ResourceUtils.getIdIdentifier("inset_overlay_view_layout")
    val inflate = DexMethod("Landroid/view/LayoutInflater;->inflate(ILandroid/view/ViewGroup;)Landroid/view/View;")
    ControlsOverlayFingerprint.hookMethod(scopedHook(inflate.toMethod()) {
        after {
            if (it.hasThrowable() || it.args[0] != layoutId) return@after
            val overlay = (it.result as View).findViewById<ViewGroup>(overlayId) ?: return@after
            overlayCallbacks.forEach { callback -> callback(overlay) }
        }
    })
}

val SponsorBlock = patch(
    name = "SponsorBlock",
    description = "Adds options to enable and configure SponsorBlock, which can skip undesired video segments such as sponsored content.",
) {
    dependsOn(
        VideoInformationPatch,
        VideoId,
        PlayerTypeHook,
        playerTopButtonsPatch,
        controlsOverlayHookPatch,
        VersionCheck
    )

    PreferenceScreen.SPONSORBLOCK.addPreferences(
        // SB setting is old code with lots of custom preferences and updating behavior.
        // Added as a preference group and not a fragment so the preferences are searchable.
        SwitchPreference("morphe_sb_enabled", summary = true),
        PreferenceCategory(
            key = "morphe_sb_appearance_category",
            titleKey = "morphe_appearance_title",
            sorting = PreferenceScreenPreference.Sorting.UNSORTED,
            preferences = setOf(
                // ListPreference("morphe_sb_chapters"),
                SwitchPreference(
                    key = "morphe_sb_player_button",
                    summary = true,
                    tag = SponsorBlockPlayerButtonSwitchPreference::class.java
                ),
                SwitchPreference("morphe_sb_compact_skip_button", summary = true),
                SwitchPreference("morphe_sb_auto_hide_skip_button", summary = true),
                ListPreference(key = "morphe_sb_auto_hide_skip_button_duration"),
                SwitchPreference("morphe_sb_toast_on_skip", titleKey = "morphe_toast_on_skip_title", summary = true),
                ListPreference(key = "morphe_sb_toast_on_skip_duration"),
                SwitchPreference("morphe_sb_video_length_without_segments", summary = true),
                SwitchPreference("morphe_sb_square_layout", summary = true)
            )
        ),
        PreferenceCategory(
            key = "morphe_sb_diff_segments",
            sorting = PreferenceScreenPreference.Sorting.UNSORTED,
            preferences = setOf(
                categoryPreference("morphe_sb_sponsor_color"),
                categoryPreference("morphe_sb_selfpromo_color"),
                categoryPreference("morphe_sb_interaction_color"),
                categoryPreference("morphe_sb_highlight_color"),
                categoryPreference("morphe_sb_intro_color"),
                categoryPreference("morphe_sb_outro_color"),
                categoryPreference("morphe_sb_preview_color"),
                categoryPreference("morphe_sb_hook_color"),
                categoryPreference("morphe_sb_filler_color"),
                categoryPreference("morphe_sb_music_offtopic_color")
            )
        ),
        PreferenceCategory(
            key = "morphe_sb_create_segment_category",
            sorting = PreferenceScreenPreference.Sorting.UNSORTED,
            preferences = setOf(
                TextPreference(
                    key = "morphe_sb_create_new_segment_step",
                    titleKey = "morphe_time_adjustment_step_title",
                    tag = SponsorBlockSegmentStepPreference::class.java,
                    inputType = InputType.NUMBER
                ),
                NonInteractivePreference(
                    key = "morphe_sb_guidelines",
                    tag = SponsorBlockGuidelinesPreference::class.java,
                    selectable = true
                )
            )
        ),
        PreferenceCategory(
            key = "morphe_sb_general",
            titleKey = "morphe_general_title",
            sorting = PreferenceScreenPreference.Sorting.UNSORTED,
            preferences = setOf(
                SwitchPreference("morphe_sb_offline_segments", summary = true),
                SwitchPreference("morphe_sb_toast_on_connection_error", titleKey = "morphe_toast_on_connection_error_title", summary = true),
                SwitchPreference("morphe_sb_track_skip_count", summary = true),
                TextPreference(
                    key = "morphe_sb_min_segment_duration",
                    inputType = InputType.NUMBER_DECIMAL
                ),
                TextPreference(
                    key = "morphe_sb_private_user_id_Do_Not_Share",
                    titleKey = "morphe_private_user_id_title",
                    tag = SponsorBlockPrivateUserIdPreference::class.java,
                ),
                NonInteractivePreference(
                    key = "morphe_sb_api_url",
                    tag = SponsorBlockApiUrlPreference::class.java,
                    selectable = true
                ),
                NonInteractivePreference(
                    key = "morphe_sb_channel_whitelist",
                    tag = ChannelWhitelistPreference::class.java,
                    selectable = true
                ),
                SwitchPreference("morphe_sb_toast_on_whitelisted_channel", summary = true),
                TextPreference(
                    key = null,
                    titleKey = "morphe_sb_settings_ie_title",
                    summaryKey = "morphe_sb_settings_ie_summary",
                    tag = SponsorBlockImportExportPreference::class.java,
                )
            )
        ),
        PreferenceCategory(
            key = "morphe_sb_stats",
            sorting = PreferenceScreenPreference.Sorting.UNSORTED,
            preferences = emptySet(), // Preferences are added by custom class at runtime.
            tag = SponsorBlockStatsPreferenceCategory::class.java
        ),
        screenInfoPreferenceCategory(
            key = "morphe_sb_about",
            preferences = setOf(
                NonInteractivePreference(
                    key = "morphe_sb_about_api",
                    titleKey = null,
                    tag = SponsorBlockAboutPreference::class.java,
                    selectable = true,
                )
            )
        )
    )

    // Hook the video time methods.
    videoTimeHook(YouTubeSponsorBlockConfig::setVideoTime)

    // A seek to the start of a video lands on its first frame, which some formats have after the start,
    // so the start of a new segment is found by the seeks to the start.
    SeekFingerprint.hookMethod {
        before { SponsorBlockUtils.onVideoSeek(it.args[0] as Long) }
    }

    hookBackgroundPlayVideoId(YouTubeSponsorBlockConfig::setCurrentVideoId)
    // Some app versions do not reach the background play hook for regular playback.
    hookVideoId(YouTubeSponsorBlockConfig::setCurrentVideoId)

    // Seekbar drawing
    var rectSetOnce = false
    ::seekbarOnDrawFingerprint.hookMethod {
        val sponsorBarRectField = ::SponsorBarRect.field
        before { param ->
            // Set seekbar bounds.
            rectSetOnce = false
            SponsorBlockViewController.setSeekbar(param.thisObject as View)
            YouTubeSponsorBlockConfig.setSeekbarRectangle(sponsorBarRectField.get(param.thisObject) as Rect)
        }
    }
    val drawCircle =
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R)
            "Landroid/view/DisplayListCanvas;->drawCircle(FFFLandroid/graphics/Paint;)V"
        else
            "Landroid/graphics/RecordingCanvas;->drawCircle(FFFLandroid/graphics/Paint;)V"
    ::seekbarOnDrawFingerprint.hookMethod(
        scopedHook(
            // Set the thickness of the segment.
            DexMethod("Landroid/graphics/Rect;->set(IIII)V").toMethod() to {
                after { param ->
                    // Only the first call to Rect.set from onDraw sets the segment thickness.
                    if (rectSetOnce) return@after
                    YouTubeSponsorBlockConfig.setSeekbarThickness((param.thisObject as Rect).height())
                    rectSetOnce = true
                }
            },
            // Find the drawCircle call and draw the segment before it.
            DexMethod(drawCircle).toMethod() to {
                before { param ->
                    YouTubeSponsorBlockConfig.drawSegmentTimeBars(
                        param.thisObject as Canvas, param.args[1] as Float
                    )
                }
            },
        )
    )

    addPlayerTopButton(PlayerButton.SPONSOR_BLOCK_CREATE_SEGMENT, SponsorBlockButton::initializeTopButton)

    // Append the new time to the player layout.
    AppendTimeFingerprint.hookMethod {
        before {
            it.args[2] = YouTubeSponsorBlockConfig.appendTimeWithoutSegments(it.args[2].toString())
        }
    }

    // Initialize the player controller.
    onCreateHook(YouTubeSponsorBlockConfig::initialize)

    // Initialize the SponsorBlock view.
    onControlsOverlayCreated(SponsorBlockViewController::initialize)

    AdProgressTextViewVisibilityFingerprint.hookMethod {
        val adProgressTextField = ::AdProgressTextField.field
        after {
            val textView = adProgressTextField.get(it.thisObject) as TextView
            YouTubeSponsorBlockConfig.setAdProgressTextVisibility(textView.visibility)
        }
    }

    // Save and remove the segments of downloaded videos.
    OfflineVideoEndpointFingerprint.hookMethod {
        before { YouTubeSponsorBlockConfig.offlineVideoAction(it.args[2] as String, it.args[3] as Enum<*>) }
    }

    // Show SponsorBlock chapters in the seekbar.
    // TODO: Bridge the host timeline marker store and its update and clear callbacks.

    // Show the chapter title of SponsorBlock chapters as a button.
    // TODO: Supply the empty chapter-list command and intercept the title click.

    // Keep the thumbnails of the original chapters, to show them in the chapter list of combined chapters.
    // TODO: Read the original chapter list when it is constructed.

    // FIXME: Skip buttons do not show in new player controls layout.
    //        Skip buttons may need to be added at runtime like other overlay buttons.
    if (is_21_36_or_greater) {
        disableNewPlayerControlsFeatureFlag()
    }
}
