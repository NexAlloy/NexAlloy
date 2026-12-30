package io.github.nexalloy.morphe.youtube.layout.buttons.action

import android.view.View
import android.view.ViewGroup
import app.morphe.extension.shared.ResourceUtils.getIdIdentifier
import app.morphe.extension.youtube.patches.PortraitActionButtonsPatch
import app.morphe.extension.youtube.patches.QuickActionsMarginPatch
import app.morphe.extension.youtube.patches.components.QuickActionButtonsFilter
import app.morphe.extension.youtube.patches.components.VideoActionButtonsFilter
import app.morphe.extension.youtube.settings.Settings
import io.github.nexalloy.morphe.setExtensionIsPatchIncluded
import io.github.nexalloy.morphe.shared.misc.litho.filter.addLithoFilter
import io.github.nexalloy.morphe.shared.misc.proto.hookElement
import io.github.nexalloy.morphe.shared.misc.settings.preference.ListPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceCategory
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceScreenPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.seekBarPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.switchesDialogPreference
import io.github.nexalloy.morphe.shared.misc.textcomponent.hookLithoSpannableString
import io.github.nexalloy.morphe.shared.misc.textcomponent.lithoSpannableStringPatch
import io.github.nexalloy.morphe.youtube.misc.feedcards.hookComponentHostLayout
import io.github.nexalloy.morphe.youtube.misc.fix.videoactionbar.restoreOldVideoActionBarPatch
import io.github.nexalloy.morphe.youtube.misc.litho.filter.LithoFilter
import io.github.nexalloy.morphe.youtube.misc.litho.rendernext.hookRenderNextSpannableString
import io.github.nexalloy.morphe.youtube.misc.litho.rendernext.renderNextHookPatch
import io.github.nexalloy.morphe.youtube.misc.proto.elementProtoParserHookPatch
import io.github.nexalloy.morphe.youtube.misc.settings.PreferenceScreen
import io.github.nexalloy.morphe.youtube.video.information.VideoInformationPatch
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook

val HideVideoActionButtons = patch(
    name = "Hide video action buttons",
    description = "Adds options to customize portrait action buttons and hide buttons in portrait and fullscreen modes.",
) {
    dependsOn(
        LithoFilter,
        elementProtoParserHookPatch,
        restoreOldVideoActionBarPatch,
        VideoInformationPatch,
        lithoSpannableStringPatch,
        renderNextHookPatch,
    )

    // Inject a configurable top margin into the quick actions container view.
    val quickActions = getIdIdentifier("quick_actions_element_container")
    val findViewById = View::class.java.getDeclaredMethod("findViewById", Int::class.javaPrimitiveType)
    QuickActionsElementSyntheticFingerprint.hookMethod(scopedHook(findViewById) {
        after {
            if (!it.hasThrowable() && innerDepth == 0 && it.args[0] == quickActions) {
                QuickActionsMarginPatch.setQuickActionsMargin(it.result as? ViewGroup ?: return@after)
            }
        }
    })

    PreferenceScreen.PLAYER.addPreferences(
        PreferenceScreenPreference(
            key = "morphe_action_buttons_screen",
            preferences = setOf(
                PreferenceCategory(
                    titleKey = "morphe_portrait_buttons",
                    preferences = setOf(
                        SwitchPreference("morphe_customize_portrait_buttons"),
                        SwitchPreference("morphe_show_action_bar_subscribers", summary = true),
                        SwitchPreference("morphe_portrait_subscribers_suffix", summary = true),
                        SwitchPreference("morphe_portrait_single_row", summary = true),
                        SwitchPreference("morphe_compact_portrait_single_row", summary = true),
                        ListPreference("morphe_portrait_subscriber_count_position"),
                        ListPreference("morphe_portrait_rating_shape"),
                        ListPreference("morphe_portrait_subscribe_shape"),
                        SwitchPreference("morphe_compact_portrait_bell", summary = true),
                        SwitchPreference("morphe_compact_action_button_spacing", summary = true),
                        SwitchPreference("morphe_hide_action_button_labels", summary = true),
                        ListPreference("morphe_portrait_button_shape"),
                        SwitchPreference("morphe_disable_like_subscribe_glow", summary = true),
                        SwitchPreference("morphe_hide_action_bar"),
                        SwitchPreference("morphe_hide_ask_button"),
                        SwitchPreference("morphe_hide_channel_profile_button", summary = true),
                        SwitchPreference(
                            "morphe_hide_channel_profile_subscribe_button",
                            titleKey = "morphe_hide_subscribe_button_title",
                            summary = true
                        ),
                        SwitchPreference("morphe_hide_clip_button", summary = true),
                        SwitchPreference("morphe_hide_comments_button"),
                        SwitchPreference("morphe_hide_connect_button"),
                        SwitchPreference("morphe_hide_disabled_comments_button", summary = true),
                        SwitchPreference("morphe_hide_download_button"),
                        SwitchPreference("morphe_hide_hype_button"),
                        SwitchPreference("morphe_hide_like_count", summary = true),
                        SwitchPreference("morphe_hide_like_dislike_button"),
                        SwitchPreference("morphe_hide_more_button"),
                        SwitchPreference("morphe_hide_promote_button"),
                        SwitchPreference("morphe_hide_remix_button"),
                        SwitchPreference("morphe_hide_report_button"),
                        SwitchPreference("morphe_hide_save_button"),
                        SwitchPreference("morphe_hide_share_button"),
                        SwitchPreference("morphe_hide_shop_button"),
                        SwitchPreference("morphe_hide_stop_ads_button"),
                        SwitchPreference("morphe_hide_thanks_button")
                    )
                ),
                PreferenceCategory(
                    titleKey = "morphe_fullscreen_buttons",
                    preferences = setOf(
                        SwitchPreference("morphe_hide_quick_actions", titleKey = "morphe_hide_action_bar_title"),
                        switchesDialogPreference(
                            key = "morphe_hide_quick_actions_buttons",
                            titleKey = "morphe_buttons_category_title",
                            preferences = setOf(
                                SwitchPreference("morphe_hide_quick_actions_ask_button", titleKey = "morphe_hide_ask_button_title"),
                                SwitchPreference("morphe_hide_quick_actions_comments_button", titleKey = "morphe_hide_comments_button_title"),
                                SwitchPreference("morphe_hide_quick_actions_dislike_button", titleKey = "morphe_hide_dislike_button_title"),
                                SwitchPreference("morphe_hide_quick_actions_like_button", titleKey = "morphe_hide_like_button_title"),
                                SwitchPreference("morphe_hide_quick_actions_live_chat_button"),
                                SwitchPreference("morphe_hide_quick_actions_mix_button"),
                                SwitchPreference("morphe_hide_quick_actions_more_button", titleKey = "morphe_hide_more_button_title"),
                                SwitchPreference("morphe_hide_quick_actions_more_videos_button"),
                                SwitchPreference("morphe_hide_quick_actions_playlist_button"),
                                SwitchPreference("morphe_hide_quick_actions_save_button", titleKey = "morphe_hide_save_button_title"),
                                SwitchPreference("morphe_hide_quick_actions_share_button", titleKey = "morphe_hide_share_button_title")
                            )
                        ),
                        seekBarPreference("morphe_quick_actions_top_margin", selectable = true)
                    )
                )
            )
        )
    )

    addLithoFilter(VideoActionButtonsFilter())
    addLithoFilter(QuickActionButtonsFilter())

    // The hidden buttons are removed from the element of the action bar, for every layout of the action bar.
    hookElement(VideoActionButtonsFilter::hideActionButtons)

    // Before 'Hide view count', which adds a space only if the line below the title has a like count.
    hookElement(VideoActionButtonsFilter::hideSubtitleLikeCount, beforeOtherHooks = true)

    setExtensionIsPatchIncluded(PortraitActionButtonsPatch::class.java)
    if (!Settings.CUSTOMIZE_PORTRAIT_BUTTONS.get()) return@patch
    hookLithoSpannableString(PortraitActionButtonsPatch::onLithoTextLoaded)
    hookRenderNextSpannableString(PortraitActionButtonsPatch::onLithoTextLoaded)
    hookComponentHostLayout(PortraitActionButtonsPatch::onLayout)
}
