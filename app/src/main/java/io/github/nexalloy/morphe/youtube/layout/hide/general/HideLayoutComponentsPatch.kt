@file:Suppress("LocalVariableName")

package io.github.nexalloy.morphe.youtube.layout.hide.general

import android.graphics.drawable.Drawable
import android.text.SpannableString
import android.text.StaticLayout
import android.text.TextUtils
import android.util.TypedValue
import android.view.Menu
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import app.morphe.extension.shared.ResourceUtils.getDimenIdentifier
import app.morphe.extension.shared.ResourceUtils.getIdIdentifier
import app.morphe.extension.shared.ResourceUtils.getLayoutIdentifier
import app.morphe.extension.shared.patches.components.ContextInterface
import app.morphe.extension.shared.patches.components.LithoFilterPatch
import app.morphe.extension.shared.settings.preference.BulletPointSwitchPreference
import app.morphe.extension.shared.settings.preference.ExplainedListPreference
import app.morphe.extension.youtube.patches.UnwatchedChannelButton
import app.morphe.extension.youtube.patches.UnwatchedVideosButton
import app.morphe.extension.youtube.patches.components.CommentsFilter
import app.morphe.extension.youtube.patches.components.CustomFilter
import app.morphe.extension.youtube.patches.components.DescriptionComponentsFilter
import app.morphe.extension.youtube.patches.components.ExploreMenuFilter
import app.morphe.extension.youtube.patches.components.FeedTitlePatch
import app.morphe.extension.youtube.patches.components.KeywordContentFilter
import app.morphe.extension.youtube.patches.components.LayoutComponentsFilter
import app.morphe.extension.youtube.patches.components.VideoDurationFilter
import app.morphe.extension.youtube.patches.components.ViewCountFilter
import app.morphe.extension.youtube.patches.components.WatchedVideoFilter
import app.morphe.extension.youtube.patches.spans.SanitizeVideoSubtitleFilter
import app.morphe.extension.youtube.patches.spans.SearchLinksFilter
import app.morphe.extension.youtube.settings.preference.FilterNamesPreference
import app.morphe.extension.youtube.settings.preference.FilterPartialNamesPreference
import app.morphe.extension.youtube.settings.preference.HTMLPreference
import app.morphe.extension.youtube.settings.preference.KeywordContentStatsPreferenceCategory
import de.robv.android.xposed.XposedHelpers
import io.github.nexalloy.PatchExecutor
import io.github.nexalloy.ScopedHook
import io.github.nexalloy.hookMethod
import io.github.nexalloy.morphe.setExtensionIsPatchIncluded
import io.github.nexalloy.morphe.shared.layout.comments.hookCommentsInfoButton
import io.github.nexalloy.morphe.shared.misc.litho.context.ConversionContext
import io.github.nexalloy.morphe.shared.misc.litho.filter.addLithoFilter
import io.github.nexalloy.morphe.shared.misc.litho.filter.emptyComponentClass
import io.github.nexalloy.morphe.shared.misc.litho.node.hookTreeNodeResult
import io.github.nexalloy.morphe.shared.misc.proto.hookElement
import io.github.nexalloy.morphe.shared.misc.settings.preference.InputType
import io.github.nexalloy.morphe.shared.misc.settings.preference.ListPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.NonInteractivePreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceCategory
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceScreenPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceScreenPreference.Sorting
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.TextPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.bulletPointPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.noTitleUnsortedPreferenceCategory
import io.github.nexalloy.morphe.shared.misc.settings.preference.screenInfoPreferenceCategory
import io.github.nexalloy.morphe.shared.misc.settings.preference.seekBarPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.switchesDialogPreference
import io.github.nexalloy.morphe.shared.misc.spans.addSpanFilter
import io.github.nexalloy.morphe.shared.misc.spans.inclusiveSpanPatch
import io.github.nexalloy.morphe.shared.misc.textcomponent.hookLithoSpannableString
import io.github.nexalloy.morphe.shared.misc.textcomponent.hookSpannableStringResult
import io.github.nexalloy.morphe.shared.misc.textcomponent.lithoSpannableStringPatch
import io.github.nexalloy.morphe.youtube.insertLiteralOverride
import io.github.nexalloy.morphe.youtube.layout.hide.shelves.HideHorizontalShelves
import io.github.nexalloy.morphe.youtube.layout.originaltitles.hookCompactVideoTitle
import io.github.nexalloy.morphe.youtube.layout.originaltitles.hookPlaylistPanelVideoTitle
import io.github.nexalloy.morphe.youtube.misc.aislist.aiSListPatch
import io.github.nexalloy.morphe.youtube.misc.engagement.EngagementPanelHook
import io.github.nexalloy.morphe.youtube.misc.fix.videoactionbar.lithoLayoutParams
import io.github.nexalloy.morphe.youtube.misc.fix.videoactionbar.lithoLayoutText
import io.github.nexalloy.morphe.youtube.misc.litho.filter.LithoFilter
import io.github.nexalloy.morphe.youtube.misc.litho.node.TreeNodeElementHook
import io.github.nexalloy.morphe.youtube.misc.litho.rendernext.hookRenderNextSpannableString
import io.github.nexalloy.morphe.youtube.misc.litho.rendernext.hookRenderNextTouch
import io.github.nexalloy.morphe.youtube.misc.litho.rendernext.renderNextHookPatch
import io.github.nexalloy.morphe.youtube.misc.navigation.NavigationBarHook
import io.github.nexalloy.morphe.youtube.misc.navigation.addBrowseIdHook
import io.github.nexalloy.morphe.youtube.misc.navigation.addBrowseResponseTabsHook
import io.github.nexalloy.morphe.youtube.misc.navigation.addSearchResultsHook
import io.github.nexalloy.morphe.youtube.misc.navigation.browseIdHookPatch
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_20_31_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_11_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_13_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_23_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_25_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_35_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_46_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_49_or_greater
import io.github.nexalloy.morphe.youtube.misc.proto.elementProtoParserHookPatch
import io.github.nexalloy.morphe.youtube.misc.proto.entityPayloadHookPatch
import io.github.nexalloy.morphe.youtube.misc.proto.hookEntityPayload
import io.github.nexalloy.morphe.youtube.misc.sectionlist.sectionListHookPatch
import io.github.nexalloy.morphe.youtube.misc.settings.PreferenceScreen
import io.github.nexalloy.morphe.youtube.misc.toolbar.hookToolBar
import io.github.nexalloy.morphe.youtube.misc.toolbar.toolBarHookPatch
import io.github.nexalloy.morphe.youtube.shared.overrideRelatedVideoOverlay
import io.github.nexalloy.morphe.youtube.video.speed.custom.TapAndHoldSpeedFingerprint
import io.github.nexalloy.new
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook
import java.util.function.Function
import org.luckypray.dexkit.wrap.DexMethod

val HideLayoutComponents = patch(
    name = "Hide layout components",
    description = "Adds options to hide general layout components.",
) {
    dependsOn(
        browseIdHookPatch,
        sectionListHookPatch,
        toolBarHookPatch,
        aiSListPatch,
        LithoFilter,
        EngagementPanelHook,
        NavigationBarHook,
        VersionCheck,
        HideHorizontalShelves,
        elementProtoParserHookPatch,
        entityPayloadHookPatch,
        TreeNodeElementHook,
        inclusiveSpanPatch,
        lithoSpannableStringPatch,
        renderNextHookPatch,
    )

    setExtensionIsPatchIncluded(LayoutComponentsFilter::class.java)

    PreferenceScreen.PLAYER.addPreferences(
        PreferenceScreenPreference(
            key = "morphe_hide_description_components_screen",
            preferences = setOf(
                SwitchPreference("morphe_hide_ai_generated_video_summary_section"),
                SwitchPreference("morphe_hide_ask_section"),
                SwitchPreference("morphe_hide_attributes_section", summary = true),
                SwitchPreference("morphe_hide_chapters_section"),
                SwitchPreference("morphe_hide_corrections_section"),
                SwitchPreference("morphe_hide_explore_section", summary = true),
                SwitchPreference("morphe_hide_explore_podcast_section"),
                SwitchPreference("morphe_hide_hashtag_section"),
                SwitchPreference("morphe_hide_how_this_was_made_section"),
                SwitchPreference("morphe_hide_hype_points"),
                SwitchPreference("morphe_hide_info_cards_section"),
                SwitchPreference("morphe_hide_search_inside_this_video_section"),
                SwitchPreference("morphe_hide_subscribe_button"),
                SwitchPreference("morphe_hide_transcript_section"),
                SwitchPreference("morphe_hide_video_details_section"),
                switchesDialogPreference(
                    key = "morphe_hide_description_featured_category",
                    preferences = setOf(
                        SwitchPreference("morphe_hide_featured_videos_section"),
                        SwitchPreference("morphe_hide_featured_playlists_section"),
                        SwitchPreference("morphe_hide_featured_channels_section"),
                        SwitchPreference("morphe_hide_featured_links_section"),
                        SwitchPreference("morphe_hide_channel_links_section")
                    )
                ),
                switchesDialogPreference(
                    key = "morphe_hide_description_learning_category",
                    preferences = setOf(
                        SwitchPreference("morphe_hide_course_progress_section"),
                        SwitchPreference("morphe_hide_explore_course_section"),
                        SwitchPreference("morphe_hide_key_concepts_section"),
                        SwitchPreference("morphe_hide_quizzes_section")
                    )
                )
            )
        )
    )

    PreferenceScreen.COMMENTS_SECTION.addPreferences(
        SwitchPreference("morphe_hide_comments_channel_guidelines"),
        SwitchPreference("morphe_hide_comments_by_members_header"),
        switchesDialogPreference(
            key = "morphe_hide_comments_section_where",
            titleKey = "morphe_hide_comments_section_title",
            preferences = setOf(
                SwitchPreference("morphe_hide_comments_section", titleKey = "morphe_hide_comments_section_in_player_title"),
                SwitchPreference("morphe_hide_comments_section_in_home_feed")
            )
        ),
        SwitchPreference("morphe_hide_comments_community_guidelines"),
        SwitchPreference("morphe_hide_comments_contexts"),
        SwitchPreference("morphe_hide_comments_filter_bar_options", summary = true),
        SwitchPreference("morphe_hide_comments_gifs_and_images", summary = true),
        SwitchPreference("morphe_hide_comments_none_yet"),
        SwitchPreference("morphe_hide_comments_preview_comment", summary = true),
        SwitchPreference("morphe_hide_comments_preview_comment_cards", summary = true),
        SwitchPreference("morphe_hide_comments_topics", summary = true),
        SwitchPreference("morphe_hide_comments_visit_the_community_section")
    )

    PreferenceScreen.COMMENTS_BUTTONS.addPreferences(
        SwitchPreference("morphe_hide_comments_create_a_short_button"),
        SwitchPreference("morphe_hide_comments_dislike_button", titleKey = "morphe_hide_dislike_button_title"),
        SwitchPreference("morphe_hide_comments_emoji_button"),
        SwitchPreference("morphe_hide_comments_gif_button"),
        SwitchPreference("morphe_hide_comments_info_button"),
        SwitchPreference("morphe_hide_comments_menu_button", summary = true),
        SwitchPreference("morphe_hide_comments_thanks_button", titleKey = "morphe_hide_thanks_button_title"),
        SwitchPreference("morphe_hide_comments_timestamp_button"),
        SwitchPreference("morphe_hide_comments_translate_button", titleKey = "morphe_hide_translate_button_title")
    )

    PreferenceScreen.COMMENTS.addPreferences(
        noTitleUnsortedPreferenceCategory(
            SwitchPreference(
                "morphe_hide_comments_carousel",
                summary = true,
                tag = BulletPointSwitchPreference::class.java
            ),
            NonInteractivePreference(
                "morphe_hide_comments_carousel_filter_strings",
                summaryKey = null,
                tag = FilterPartialNamesPreference::class.java,
                selectable = true
            )
        ),
        SwitchPreference("morphe_disable_comment_replies_collapse", summary = true),
        SwitchPreference("morphe_sanitize_comments_highlighted_search_links", summary = true),
        SwitchPreference("morphe_show_comments_menu_reply", summary = true),
        PreferenceScreenPreference(
            "morphe_live_chat_screen",
            preferences = setOf(
                SwitchPreference("morphe_hide_live_chat_ai_chat_summary"),
                SwitchPreference("morphe_hide_live_chat_donators_bar"),
                SwitchPreference("morphe_hide_live_chat_emoji_button", titleKey = "morphe_hide_comments_emoji_button_title"),
                SwitchPreference("morphe_hide_live_chat_gift_animation_and_cards"),
                SwitchPreference("morphe_hide_live_chat_gift_button"),
                SwitchPreference("morphe_hide_live_chat_scroll_to_bottom_button"),
                SwitchPreference("morphe_hide_live_chat_shop_button", titleKey = "morphe_hide_shop_button_title"),
                SwitchPreference("morphe_hide_live_chat_thanks_button", titleKey = "morphe_hide_thanks_button_title"),
                SwitchPreference("morphe_hide_live_chat_timed_reactions", summary = true),
                SwitchPreference("morphe_hide_live_chat_tooltips", summary = true),
                SwitchPreference("morphe_hide_live_chat_top_fans_button"),
                SwitchPreference("morphe_show_live_chat_all_messages", summary = true)
            )
        )
    )

    PreferenceScreen.PLAYER_COMPONENTS.addPreferences(
        SwitchPreference("morphe_hide_ask_gemini_button", summary = true),
        SwitchPreference("morphe_hide_auto_generated_chapters"),
        SwitchPreference("morphe_hide_channel_bar"),
        SwitchPreference("morphe_hide_channel_watermark"),
        SwitchPreference("morphe_hide_chapters_button"),
        SwitchPreference("morphe_hide_in_this_video_button"),
        SwitchPreference("morphe_hide_join_membership_button", titleKey = "morphe_hide_join_button_title"),
        SwitchPreference("morphe_hide_live_chat_replay_button", summary = true),
        SwitchPreference("morphe_hide_player_gesture_hints", summary = true),
        SwitchPreference("morphe_hide_sync_button"),
        SwitchPreference("morphe_hide_tap_and_hold_gradient", summary = true),
        SwitchPreference("morphe_hide_video_title", summary = true),
        SwitchPreference("morphe_sanitize_video_subtitle", summary = true)
    )

    PreferenceScreen.PLAYER_PANELS.addPreferences(
        SwitchPreference("morphe_hide_crowdfunding_box"),
        SwitchPreference("morphe_hide_emergency_box"),
        SwitchPreference("morphe_hide_info_panels", summary = true),
        SwitchPreference("morphe_hide_medical_panels"),
        SwitchPreference("morphe_hide_subscribers_community_guidelines")
    )

    if (is_20_31_or_greater) {
        PreferenceScreen.FEED.addPreferences(
        SwitchPreference("morphe_show_full_feed_titles", summary = true),
            PreferenceScreenPreference(
                key = "morphe_explore_menu_screen",
                sorting = Sorting.UNSORTED,
                preferences = setOf(
                    SwitchPreference("morphe_hide_explore_button"),
                    SwitchPreference("morphe_hide_privacy_tos_footer"),
                    switchesDialogPreference(
                        key = "morphe_explore_menu_sections_category",
                        preferences = setOf(
                            SwitchPreference("morphe_hide_shopping_menu"),
                            SwitchPreference("morphe_hide_music_menu"),
                            SwitchPreference("morphe_hide_movies_menu"),
                            SwitchPreference("morphe_hide_hype_menu"),
                            SwitchPreference("morphe_hide_live_menu"),
                            SwitchPreference("morphe_hide_gaming_menu"),
                            SwitchPreference("morphe_hide_news_menu"),
                            SwitchPreference("morphe_hide_sports_menu"),
                            SwitchPreference("morphe_hide_courses_menu"),
                            SwitchPreference("morphe_hide_learning_menu"),
                            SwitchPreference("morphe_hide_fashion_menu"),
                            SwitchPreference("morphe_hide_podcasts_menu"),
                            SwitchPreference("morphe_hide_posts_menu"),
                            SwitchPreference("morphe_hide_playables_menu"),
                            SwitchPreference("morphe_hide_memberships_menu")
                        )
                    ),
                    switchesDialogPreference(
                        key = "morphe_explore_menu_apps_category",
                        preferences = setOf(
                            SwitchPreference("morphe_hide_youtube_premium_menu"),
                            SwitchPreference("morphe_hide_youtube_studio_menu"),
                            SwitchPreference("morphe_hide_youtube_music_menu"),
                            SwitchPreference("morphe_hide_youtube_kids_menu"),
                            SwitchPreference("morphe_hide_youtube_create_menu"),
                            SwitchPreference("morphe_hide_youtube_works_menu")
                        )
                    )
                )
            )
        )
    }

    PreferenceScreen.FEED.addPreferences(
        PreferenceScreenPreference(
            key = "morphe_unwatched_videos_screen",
            sorting = Sorting.UNSORTED,
            preferences = setOf(
                SwitchPreference("morphe_hide_watched_videos", summary = true),
                seekBarPreference("morphe_watched_video_percentage", selectable = true),
                SwitchPreference("morphe_unwatched_videos_button", summary = true),
                switchesDialogPreference(
                    key = "morphe_unwatched_videos_screens",
                    preferences = setOf(
                        SwitchPreference("morphe_unwatched_videos_home"),
                        SwitchPreference("morphe_unwatched_videos_subscriptions"),
                        SwitchPreference("morphe_unwatched_videos_search"),
                        SwitchPreference("morphe_unwatched_videos_channels"),
                        SwitchPreference("morphe_unwatched_videos_related")
                    )
                ),
                screenInfoPreferenceCategory(
                    key = "morphe_unwatched_videos_about_category",
                    preferences = setOf(
                        bulletPointPreference("morphe_unwatched_videos_about")
                    )
                )
            )
        ),
        PreferenceScreenPreference(
            key = "morphe_hide_keyword_content_screen",
            sorting = Sorting.UNSORTED,
            preferences = setOf(
                switchesDialogPreference(
                    key = "morphe_hide_keyword_content_where",
                    titleKey = "morphe_hide_where_title",
                    preferences = setOf(
                        SwitchPreference("morphe_hide_keyword_content_home"),
                        SwitchPreference("morphe_hide_keyword_content_subscriptions"),
                        SwitchPreference("morphe_hide_keyword_content_search"),
                        SwitchPreference("morphe_hide_keyword_content_comments"),
                        SwitchPreference("morphe_hide_keyword_content_posts"),
                    )
                ),
                TextPreference("morphe_hide_keyword_content_phrases", inputType = InputType.TEXT_MULTI_LINE),
                PreferenceCategory(
                    key = "morphe_hide_keyword_content_stats_category",
                    titleKey = "morphe_hide_stats_category_title",
                    sorting = Sorting.UNSORTED,
                    preferences = emptySet(),
                    tag = KeywordContentStatsPreferenceCategory::class.java
                ),
                screenInfoPreferenceCategory(
                    key = "morphe_hide_keyword_content_about_category",
                    preferences = setOf(
                        bulletPointPreference("morphe_hide_keyword_content_about"),
                        NonInteractivePreference(
                            key = "morphe_hide_keyword_content_about_whole_words",
                            tag = HTMLPreference::class.java
                        )
                    )
                )
            )
        ),
        PreferenceScreenPreference(
            key = "morphe_hide_videos_by_views_screen",
            sorting = Sorting.UNSORTED,
            preferences = setOf(
                switchesDialogPreference(
                    key = "morphe_hide_videos_by_views_where",
                    titleKey = "morphe_hide_where_title",
                    preferences = setOf(
                        SwitchPreference("morphe_hide_videos_by_views_home"),
                        SwitchPreference("morphe_hide_videos_by_views_search"),
                        SwitchPreference("morphe_hide_videos_by_views_subscriptions"),
                    )
                ),
                TextPreference("morphe_hide_videos_by_views_minimum", inputType = InputType.NUMBER),
                TextPreference("morphe_hide_videos_by_views_maximum", inputType = InputType.NUMBER),
                screenInfoPreferenceCategory(
                    key = "morphe_hide_videos_by_views_about_category",
                    preferences = setOf(
                        bulletPointPreference("morphe_hide_videos_by_views_about")
                    )
                )
            )
        ),
        PreferenceScreenPreference(
            key = "morphe_hide_videos_by_duration_screen",
            sorting = Sorting.UNSORTED,
            preferences = setOf(
                switchesDialogPreference(
                    key = "morphe_hide_videos_by_duration_where",
                    titleKey = "morphe_hide_where_title",
                    preferences = setOf(
                        SwitchPreference("morphe_hide_videos_by_duration_home"),
                        SwitchPreference("morphe_hide_videos_by_duration_search"),
                        SwitchPreference("morphe_hide_videos_by_duration_subscriptions"),
                    )
                ),
                TextPreference("morphe_hide_videos_by_duration_minimum", inputType = InputType.NUMBER),
                TextPreference("morphe_hide_videos_by_duration_maximum", inputType = InputType.NUMBER),
                screenInfoPreferenceCategory(
                    key = "morphe_hide_videos_by_duration_about_category",
                    preferences = setOf(
                        bulletPointPreference("morphe_hide_videos_by_duration_about")
                    )
                )
            )
        ),
        switchesDialogPreference(
            key = "morphe_hide_filter_bar_screen",
            preferences = setOf(
                SwitchPreference("morphe_hide_filter_bar_in_channel_page", titleKey = "morphe_hide_in_channel_page_title"),
                SwitchPreference("morphe_hide_filter_bar_in_comments"),
                SwitchPreference("morphe_hide_filter_bar_in_feed"),
                SwitchPreference("morphe_hide_filter_bar_in_related_videos"),
                SwitchPreference("morphe_hide_filter_bar_in_search", titleKey = "morphe_hide_in_search_results_title"),
                SwitchPreference("morphe_hide_filter_bar_in_history", titleKey = "morphe_hide_in_watch_history_title")
            )
        ),
        PreferenceScreenPreference(
            key = "morphe_channel_screen",
            preferences = setOf(
                // noTitleUnsortedPreferenceCategory(
                //     SwitchPreference("morphe_hide_channel_tab"),
                //     NonInteractivePreference(
                //         "morphe_hide_channel_tab_filter_strings",
                //         summaryKey = null,
                //         tag = FilterNamesPreference::class.java,
                //         selectable = true
                //     )
                // ),
                SwitchPreference("morphe_hide_community_button"),
                SwitchPreference("morphe_hide_join_button"),
                SwitchPreference("morphe_hide_links_preview", summary = true),
                SwitchPreference("morphe_hide_members_shelf", summary = true),
                SwitchPreference("morphe_hide_posts_shelf"),
                SwitchPreference("morphe_hide_store_button"),
                SwitchPreference(
                    "morphe_hide_subscribe_button_in_channel_page",
                    titleKey = "morphe_hide_subscribe_button_title"
                )
            )
        ),
        noTitleUnsortedPreferenceCategory(
            SwitchPreference("morphe_hide_account_menu"),
            NonInteractivePreference(
                "morphe_hide_account_menu_filter_strings",
                summaryKey = null,
                tag = FilterPartialNamesPreference::class.java,
                selectable = true
            ),
            switchesDialogPreference(
                key = "morphe_hide_account_menu_items",
                preferences = setOf(
                    SwitchPreference("morphe_hide_account_menu_badges"),
                    SwitchPreference("morphe_hide_account_menu_downloads"),
                    SwitchPreference("morphe_hide_account_menu_liked_videos"),
                    SwitchPreference("morphe_hide_account_menu_watch_later"),
                    SwitchPreference("morphe_hide_account_menu_your_videos"),
                    SwitchPreference("morphe_hide_account_menu_privacy_tos_footer")
                )
            )
        )
    )

    PreferenceScreen.FEED_SHELVES.addPreferences(
        SwitchPreference("morphe_hide_album_cards", summary = true),
        SwitchPreference("morphe_hide_artist_cards", summary = true),
        SwitchPreference("morphe_hide_course_cards"),
        SwitchPreference("morphe_hide_history_shelf"),
        SwitchPreference("morphe_hide_horizontal_shelves", summary = true),
        SwitchPreference("morphe_hide_image_shelf", summary = true),
        SwitchPreference("morphe_hide_live_streams", summary = true),
        SwitchPreference("morphe_hide_members_only_videos", summary = true),
        SwitchPreference("morphe_hide_mix_playlists"),
        SwitchPreference("morphe_hide_movies_section"),
        SwitchPreference("morphe_hide_playables", summary = true),
        SwitchPreference("morphe_hide_playlist_cards"),
        SwitchPreference("morphe_hide_podcast_cards"),
        // SwitchPreference("morphe_hide_search_term_thumbnails", summary = true),
        SwitchPreference("morphe_hide_ticket_shelf"),
        SwitchPreference("morphe_hide_web_search_results", summary = true),
        // SwitchPreference("morphe_hide_you_may_like_section")
    )

    PreferenceScreen.FEED_CHANNELS.addPreferences(
        SwitchPreference("morphe_hide_channel_buttons", summary = true),
        SwitchPreference("morphe_hide_compact_banner", summary = true),
        ListPreference("morphe_hide_expandable_card"),
        SwitchPreference("morphe_hide_handle", summary = true),
        SwitchPreference("morphe_hide_latest_videos_button", summary = true),
        SwitchPreference("morphe_hide_notify_me_button", summary = true),
        SwitchPreference("morphe_hide_show_more_button", summary = true),
        ListPreference("morphe_subscribed_channels_bar"),
        SwitchPreference("morphe_hide_view_channel_button"),
        SwitchPreference("morphe_hide_visit_channel_button"),
        SwitchPreference("morphe_hide_visit_community_button")
    )

    PreferenceScreen.FEED_BANNERS.addPreferences(
        // SwitchPreference("morphe_hide_floating_microphone_button", summary = true),
        SwitchPreference("morphe_hide_get_premium_button"),
        SwitchPreference(
            "morphe_hide_help_feedback_menu",
            titleKey = "morphe_hide_player_flyout_help_title",
            summary = true
        ),
        SwitchPreference("morphe_hide_invite_to_message_card", summary = true),
        SwitchPreference("morphe_hide_notifications_menu_header", summary = true),
        SwitchPreference("morphe_hide_surveys", summary = true),
        SwitchPreference("morphe_hide_unavailable_videos_hidden_banner", summary = true)
    )

    PreferenceScreen.APPEARANCE.addPreferences(
        SwitchPreference("morphe_hide_youtube_doodles", summary = true)
    )

    PreferenceScreen.FEED_THUMBNAILS.addPreferences(
        SwitchPreference(
            "morphe_hide_upload_time",
            summary = true,
            tag = BulletPointSwitchPreference::class.java
        ),
        SwitchPreference("morphe_hide_video_thumbnail"),
        SwitchPreference("morphe_hide_video_labels", summary = true),
        SwitchPreference(
            "morphe_hide_view_count",
            summary = true,
            tag = BulletPointSwitchPreference::class.java
        )
    )

    PreferenceScreen.FEED_POSTS.addPreferences(
        switchesDialogPreference(
            key = "morphe_hide_community_posts_screen",
            titleKey = "morphe_hide_community_posts_title",
            preferences = setOf(
                SwitchPreference("morphe_hide_community_posts_channel", titleKey = "morphe_hide_in_channel_page_title"),
                SwitchPreference("morphe_hide_community_posts_home", titleKey = "morphe_hide_shorts_home_title"),
                SwitchPreference("morphe_hide_community_posts_subscriptions", titleKey = "morphe_hide_shorts_subscriptions_title")
            )
        ),
        PreferenceScreenPreference(
            key = "morphe_post_buttons_screen",
            sorting = Sorting.UNSORTED,
            preferences = setOf(
                ListPreference("morphe_post_buttons_layout"),
                ListPreference("morphe_post_like_dislike_buttons", tag = ExplainedListPreference::class.java),
                SwitchPreference("morphe_hide_post_comment_button"),
                SwitchPreference("morphe_hide_post_comments_preview", summary = true),
                SwitchPreference("morphe_hide_post_share_button", titleKey = "morphe_hide_share_button_title", summary = true)
            )
        )
    )

    PreferenceScreen.FEED_VIDEO_MENU.addPreferences(
        noTitleUnsortedPreferenceCategory(
            SwitchPreference("morphe_hide_feed_flyout_menu"),
            NonInteractivePreference(
                "morphe_hide_feed_flyout_menu_filter_strings",
                summaryKey = null,
                tag = FilterNamesPreference::class.java,
                selectable = true
            )
        )
    )

    PreferenceScreen.MISC.addPreferences(
        PreferenceScreenPreference(
            key = "morphe_custom_filter_screen",
            sorting = Sorting.UNSORTED,
            preferences = setOf(
                SwitchPreference("morphe_custom_filter"),
                TextPreference(
                    "morphe_custom_filter_strings",
                    titleKey = "morphe_custom_filter_screen_title",
                    inputType = InputType.TEXT_MULTI_LINE
                )
            )
        )
    )

    addLithoFilter(LayoutComponentsFilter())
    addLithoFilter(DescriptionComponentsFilter())

    // The community posts are not hidden on the community page of a channel.
    addBrowseIdHook(LayoutComponentsFilter::setBrowseId)
    addSearchResultsHook(LayoutComponentsFilter::clearBrowseId)

    if (is_20_31_or_greater) {
        addLithoFilter(ExploreMenuFilter())
    }
    if (is_21_35_or_greater) {
        // The A/B layout with tabs at the top of Home shows some items of the explore menu as tabs.
        addBrowseResponseTabsHook(ExploreMenuFilter::filterBrowseTabs)
    }
    addLithoFilter(CommentsFilter())
    addLithoFilter(KeywordContentFilter())
    addLithoFilter(ViewCountFilter())
    addLithoFilter(VideoDurationFilter())
    hookElement(FeedTitlePatch::onElementLoaded)
    fun markFeedTitle(context: ContextInterface, text: CharSequence) =
        FeedTitlePatch.onLithoTextLoaded(context, text) ?: text
    hookSpannableStringResult(::markFeedTitle)
    hookLithoSpannableString(::markFeedTitle)
    hookRenderNextSpannableString(::markFeedTitle)
    hookCompactVideoTitle(FeedTitlePatch::onVideoTitleBound)
    hookPlaylistPanelVideoTitle(FeedTitlePatch::onVideoTitleBound)

    // Change the line limit before measurement, so the card reserves space for the extra lines.
    val params = ::lithoLayoutParams.field
    val text = ::lithoLayoutText.field
    val setMaxLines = StaticLayout.Builder::class.java.getMethod("setMaxLines", Int::class.javaPrimitiveType)
    LithoTextLayoutFingerprint.hookMethod(scopedHook(setMaxLines) {
        before {
            if (innerDepth != 0) return@before
            val layoutText = text.get(params.get(outerParam.thisObject)) as? CharSequence
            it.args[0] = FeedTitlePatch.getMaxLines(layoutText, it.args[0] as Int)
        }
    })

    // The element of a RenderNext text, and with it the title mark, is known only from 21.13.
    if (is_21_13_or_greater) {
        ::renderNextParagraphLayouts.dexMethodList.forEach { layout ->
            // Change the parameters before the method chooses a single-line BoringLayout.
            layout.hookMethod {
                before {
                    val title = it.args[0] as? CharSequence
                    it.args[7] = FeedTitlePatch.getEllipsize(title, it.args[7] as? TextUtils.TruncateAt)
                    it.args[8] = FeedTitlePatch.getMaxLines(title, it.args[8] as Int)
                }
            }
        }
    }

    addLithoFilter(WatchedVideoFilter())
    // The rows of the channel pages have no video in the buffer of their path.
    hookElement(WatchedVideoFilter::filterElement)
    hookToolBar(UnwatchedVideosButton::onToolbarIcon)
    hookElement(UnwatchedChannelButton::onElementLoaded)
    addLithoFilter(CustomFilter())
    addSpanFilter(SanitizeVideoSubtitleFilter())
    addSpanFilter(SearchLinksFilter())
    hookElement(KeywordContentFilter::onElementLoaded)
    hookElement(ViewCountFilter::onElementLoaded)
    // The labels of the elements that RenderNext draws are not parts of their own.
    hookElement(LayoutComponentsFilter::hideVideoLabels)
    hookElement(LayoutComponentsFilter::hideChannelCardButtons)
    hookTreeNodeResult(CommentsFilter::hideCommentsFilterBarOptions)

    // RenderNext can draw the videos without calling the filter. The videos are hidden before
    // the Feed card layout patch converts them.
    hookElement(LayoutComponentsFilter::hideMembersOnlyVideo, beforeOtherHooks = true)

    // region hide mix playlists

    // The mixes of the card layout have no url of the mix, and are hidden by their element,
    // like the playlists, courses and podcasts of the card layout. The cards are hidden before
    // the Feed card layout patch converts them to the classic layout, which has no content type.
    hookElement(LayoutComponentsFilter::hidePlaylistCards, beforeOtherHooks = true)
    ParseElementFromBufferFingerprint.hookMethod({
        val emptyComponent = ::emptyComponentClass.clazz.new()
        after {
            val bytes = it.args[2] as ByteArray
            if (LayoutComponentsFilter.filterMixPlaylists(bytes)) {
                LithoFilterPatch.removeFilteredElementListItem(
                    ConversionContext(it.args[1])
                )
                it.result = emptyComponent
            }
        }
    })

    // endregion

    // region hide watermark (legacy code for old versions of YouTube)

    ShowWatermarkFingerprint.hookMethod(scopedHook(::showWatermarkSubFingerprint.member) {
        before { it.args[1] = LayoutComponentsFilter.showWatermark() }
    })

    // endregion

    // region hide show more button

    val showMoreTextField = ::showMoreTextViewField.field
    val buttonContainerField = ::showMoreButtonContainerField.field
    val parentViewMethod = HideShowMoreButtonGetParentViewFingerprint.method
    HideShowMoreButtonFingerprint.hookMethod {
        // Some app targets jump directly to the return. Run the helper after every normal exit.
        after {
            if (it.hasThrowable()) return@after
            LayoutComponentsFilter.hideShowMoreButton(
                parentViewMethod.invoke(it.thisObject) as? View,
                buttonContainerField.get(it.thisObject) as? View,
                showMoreTextField.get(it.thisObject) as? TextView
            )
        }
    }

    // endregion

    // hide subscribed channels bar
    //  Tablet: id.parent_container
    //  Phone (landscape mode): dimen.parent_view_width_in_wide_mode

    // hide album cards
    // layout.album_card

    // hide page header buttons
    hookElement(LayoutComponentsFilter::hidePageHeaderButtons)

    // region hide Subscriptions section header buttons

    hookElement(LayoutComponentsFilter::hideSubscriptionsHeaderButtons)

    // endregion

    // region hide 'Members only' chip

    hookElement(LayoutComponentsFilter::hideMembersOnlyChip)

    // endregion

    // region hide expandable card of the videos

    hookElement(LayoutComponentsFilter::hideVideoExpandableCard)

    // endregion

    // region hide view count and upload time of the cards

    // The cards show the view count and the upload time in parts of their own, which are removed from the element.
    hookElement(LayoutComponentsFilter::hideCardMetadataParts)

    // The RenderNext cards show them in the text below the title.
    hookRenderNextSpannableString(LayoutComponentsFilter::onLithoTextLoaded)

    // endregion

    // region post buttons

    hookElement(LayoutComponentsFilter::setPostButtons)

    // endregion

    // region hide comments carousel and Topics, and disable collapsing of the replies

    hookElement(CommentsFilter::onCommentsLoaded)

    // The title of the carousel scrolls its pages while the preview comment is hidden.
    // Litho uses the touch listener of the view.
    hookRenderNextTouch(CommentsFilter::onRenderNextTouch)

    // endregion

    // hide comments info button
    hookCommentsInfoButton(CommentsFilter::hideCommentsInfoButton)

    // region hide guidelines sheet shown before commenting

    hookEntityPayload(CommentsFilter::hideGuidelinesSheet)

    // endregion

    // region disable opening the replies page of a comment

    hookEntityPayload(CommentsFilter::removeRepliesPageCommands)

    // endregion

    // region add Reply to the menu of the comments

    hookEntityPayload(CommentsFilter::addReplyToMenu)

    // endregion

    // hide crowdfunding box
    // layout.donation_companion

    // region hide HaTS surveys

    HatsSurveyDisplayFingerprint.hookMethod {
        before {
            if (LayoutComponentsFilter.hideHatsSurvey()) it.result = null
        }
    }

    // endregion

    // hide live chat donators bar
    // layout.live_chat_ticker_item

    // region collapse filtered boxes of the fullscreen engagement panel

    // The box keeps its rounded border and padding when the element in it is filtered.
    // NexAlloy: both measurement branches return immediately after super.onMeasure.
    // Apply the result to the column without hooking every LinearLayout.
    val setMeasuredDimension = View::class.java.getDeclaredMethod(
        "setMeasuredDimension", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType
    ).apply { isAccessible = true }
    MetadataHighlightsColumnMeasureFingerprint.hookMethod {
        after {
            if (!it.hasThrowable() && LayoutComponentsFilter.isEngagementPanelBoxEmpty(it.thisObject as ViewGroup)) {
                setMeasuredDimension.invoke(it.thisObject, 0, 0)
            }
        }
    }

    // endregion

    // TODO hide floating microphone

    // hide latest videos button
    // layout.content_pill
    // layout.bar

    // region hide YouTube Doodles

    val youtubeLogo = getIdIdentifier("youtube_logo")
    val setImageDrawable = ImageView::class.java.getDeclaredMethod("setImageDrawable", Drawable::class.java)
    YouTubeDoodlesImageViewFingerprint.hookMethod(scopedHook(setImageDrawable) {
        before {
            val imageView = it.thisObject as ImageView
            // The extension sets the replacement drawable on the same view.
            if (innerDepth == 0 && imageView.id == youtubeLogo) {
                LayoutComponentsFilter.setDoodleDrawable(imageView, it.args[0] as? Drawable)
                it.result = null
            }
        }
    })

    // endregion

    // region hide view count

    hookFeedSubtitleSpan()

    // The metadata of the videos of channel pages is created as a text of its own.
    hookSpannableStringResult(LayoutComponentsFilter::modifyVideoMetadataText)

    // 20.51 and lower show the metadata of the videos of a playlist in a text view of their own,
    // which is changed once the app sets its text. 21.23+ shows them as Litho elements.
    if (!is_21_23_or_greater) {
        val fields = ::playlistVideoViewCountFields.fieldList.associateBy { it.declaringClass }
        val setText = ::playlistVideoSetText.method
        ::playlistVideoViewCountBinders.dexMethodList.forEach { binder ->
            val view = fields.getValue(binder.toMethod().declaringClass)
            binder.hookMethod(scopedHook(setText) {
                after {
                    if (innerDepth == 0 && !it.hasThrowable() && it.args[0] === view.get(outerParam.thisObject)) {
                        LayoutComponentsFilter.modifyPlaylistVideoMetadata(it.args[0] as? TextView)
                    }
                }
            })
        }
    }

    // The videos of some lists, such as the watch history, are native views.
    hookCompactVideoViewCount()
    hookHistoryVideoViewCount()

    // The videos of the playlist panel of the player are native views.
    val videoInfo = ::playlistPanelVideoInfoField.field
    PlaylistPanelVideoInfoSetTextFingerprint.hookMethod(scopedHook(
        TextView::class.java.getMethod("setText", CharSequence::class.java)
    ) {
        before {
            if (innerDepth == 0 && it.thisObject === videoInfo.get(outerParam.thisObject)) {
                it.args[0] = LayoutComponentsFilter.modifyPlaylistVideoMetadata(it.args[0] as? CharSequence)
            }
        }
    })

    // The view count below the title of the watch page and at the top of the description.
    hookElement(LayoutComponentsFilter::hideWatchPageViewCount)

    // endregion

    // region hide filter bar
    // dimen.filter_bar_height
    // dimen.bar_container_height

    // id.related_chip_cloud

    // fix: related video overlay is broken due to patch.
    overrideRelatedVideoOverlay(LayoutComponentsFilter::hideInRelatedVideos)

    val panelSubheader = getIdIdentifier("panel_subheader")
    // NexAlloy: the binder's final action sets the subheader visibility.
    // Inspect the bound view here, outside the global View.setVisibility path.
    PanelSubheaderFingerprint.hookMethod {
        after {
            if (it.hasThrowable() || it.args[1] == null) return@after
            val panel = it.args[0] as? ViewGroup ?: return@after
            val view = panel.findViewById<View>(panelSubheader) ?: return@after
            if (view.visibility == View.VISIBLE) CommentsFilter.hideInComments(view)
        }
    }

    // endregion

    // TODO hide you may like section

    // region hide flyout menu items

    val bottomSheetMenuItemText = ::bottomSheetMenuItemTextFingerprint.method
    ::bottomSheetMenuItemBuilders.dexMethodList.forEach { builder ->
        builder.hookMethod(scopedHook(bottomSheetMenuItemText) {
            after {
                if (innerDepth == 0) {
                    it.result = LayoutComponentsFilter.hideFlyoutMenu(it.result as CharSequence?)
                }
            }
        })
    }

    ContextualMenuItemBuilderFingerprint.hookMethod(scopedHook(
        DexMethod("Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V").toMethod()
    ) {
        val textViewField = ::contextualMenuItemTextViewField.field
        after {
            val textView = it.thisObject as TextView
            if (textView === textViewField.get(outerParam.thisObject)) {
                LayoutComponentsFilter.hideFlyoutMenu(textView, it.args[0] as CharSequence?)
            }
        }
    })

    // The list popup menu ignores the zero height of a hidden item and only keeps its text hidden,
    // so the filtered items are left out of the items of the popup menus instead.
    val menuTitle = ::contextualMenuItemTextFingerprint.method
    LayoutComponentsFilter.flyoutMenuItemAdapter = Function { item ->
        if (menuTitle.parameterTypes.single().isInstance(item)) {
            LayoutComponentsFilter.FlyoutMenuItem { menuTitle.invoke(null, item) as? CharSequence }
        } else null
    }
    MenuItemListBuilderFingerprint.hookMethod(scopedHook(::menuItemsCollectorMethod.method) {
        before {
            it.args[0] = LayoutComponentsFilter.hideFlyoutMenuItems(it.args[0] as Iterable<*>)
        }
    })

    // The placeholder of a conditional item, such as the download item, is not filtered.
    // Otherwise, the menu leaves it out and never shows the items it is replaced with in the background,
    // such as the items of a downloaded video. The items it is replaced with are filtered instead.
    ConditionalMenuItemResolvedFingerprint.hookMethod(scopedHook(
        DexMethod("Lj$/util/Collection$-EL;->stream(Ljava/util/Collection;)Lj$/util/stream/Stream;").toMethod()
    ) {
        before {
            it.args[0] = LayoutComponentsFilter.hideFlyoutMenuItems(it.args[0] as Collection<*>)
        }
    })

    val showAsAction = ::toolbarShowAsActionField.field
    LayoutComponentsFilter.TOOLBAR_MENU_ITEM.register(showAsAction.declaringClass) { item ->
        LayoutComponentsFilter.ToolbarMenuItem { showAsAction.getInt(item) }
    }

    ActionBarMenuBuilderFingerprint.hookMethod {
        after {
            if (!it.hasThrowable()) LayoutComponentsFilter.hideToolbarMenuItems(it.args[0] as Menu)
        }
    }
    ::actionBarMenuAddMethods.dexMethodList.forEach { addMethod ->
        ActionBarMenuBuilderFingerprint.hookMethod(scopedHook(addMethod.toMethod()) {
            after {
                if (innerDepth == 0 && !it.hasThrowable() && it.thisObject === outerParam.args[0]) {
                    LayoutComponentsFilter.onToolbarMenuItemAdded(it.args[1] as Int)
                }
            }
        })
    }

    // endregion

    // TODO hide channel tab

    // TODO hide search term thumbnails

    // region hide live chat tooltips

    // layout.tooltip_content_view

    // endregion

    // region hide live chat emoji button

    // id.thumbnail_and_emoji_picker_container

    // endregion

    // region hide live chat thanks button

    // id.inline_extra_buttons_container

    // endregion

    // region hide live chat scroll to bottom button

    val moreCommentsIcon = getIdIdentifier("more_comments_icon")
    val findViewById = View::class.java.getDeclaredMethod("findViewById", Int::class.javaPrimitiveType)
    ::moreCommentsIconMethods.dexMethodList.forEach { method ->
        method.hookMethod(scopedHook(findViewById) {
            after {
                if (it.args[0] == moreCommentsIcon) {
                    CommentsFilter.hideLiveChatScrollToBottomButton(it.result as? View)
                }
            }
        })
    }

    // endregion

    // region hide live chat timed reactions button

    // 21.46+ shows the reactions button in the chat input bar, outside the Litho emoji panel.
    if (is_21_46_or_greater) {
        ::liveChatHeartButtonContainerMethods.dexMethodList.forEach { getter ->
            getter.hookMethod { after { CommentsFilter.hideLiveChatTimedReactionsButton(it.result as? View) } }
        }
    }

    // endregion

    // region fix live chat text field behind the navigation bar

    // https://github.com/MorpheApp/morphe-patches/issues/3453
    // The flag is read by different layouts, and each must use the same value,
    // otherwise other panels such as the comments show the bottom padding twice.
    // Flag was removed in 21.25+.
    if (is_21_11_or_greater && !is_21_25_or_greater) {
        insertLiteralOverride(45744676, false)
    }

    // endregion

    // Hide account menu entries by their localized title in the account menu binder.
    AccountListFingerprint.hookMethod(scopedHook(::accountTopSetText.method) {
        after {
            if (!it.hasThrowable()) LayoutComponentsFilter.hideAccountTopItem(it.thisObject as View, it.args[0] as CharSequence?)
        }
    })
    AccountMenuFingerprint.hookMethod(scopedHook(::accountBottomSetText.method) {
        after {
            if (!it.hasThrowable()) LayoutComponentsFilter.hideAccountBottomItemModern(it.args[0] as View, it.args[1] as CharSequence?)
        }
    })
    // For You tab bottom items and tablet menus.
    AccountMenuLegacyFingerprint.hookMethod(scopedHook(::accountBottomSetTextLegacy.method) {
        after {
            if (!it.hasThrowable()) LayoutComponentsFilter.hideAccountBottomItemLegacy(it.args[0] as View, it.args[1] as CharSequence?)
        }
    })

    // region hide sync button

    // layout.sync_button

    // endregion

    // region hide tap and hold gradient

    val tapAndHoldOwnerField = ::tapAndHoldRunnableOwnerField.field
    val alreadySpeedingUpField = ::tapAndHoldAlreadySpeedingUpField.field
    TapAndHoldSpeedFingerprint.hookMethod(scopedHook(::tapAndHoldCanStartMethod.method) {
        after {
            // R8 merges several Runnable branches into this method. Check the
            // captured owner and both guards before marking a hold as active.
            val owner = tapAndHoldOwnerField.get(outerParam.thisObject)
            if (it.result == true && alreadySpeedingUpField.declaringClass.isInstance(owner) &&
                !alreadySpeedingUpField.getBoolean(owner)
            ) {
                LayoutComponentsFilter.onTapAndHoldStart()
            }
        }
    })

    TapAndHoldEndFingerprint.hookMethod {
        before { LayoutComponentsFilter.onTapAndHoldEnd() }
    }

    ShowControlsOnRelatedPanelDragFingerprint.hookMethod {
        before {
            if (LayoutComponentsFilter.hideTapAndHoldGradient()) {
                it.result = null
            }
        }
    }

    // endregion

    // region hide live chat gift button

    // Newer app targets can also inflate the button container from a view stub, or use
    // a placeholder view, so the container returned is hidden instead of the view found by its id.
    ::jewelsButtonContainerMethods.dexMethodList.forEach { getter ->
        getter.hookMethod { after { CommentsFilter.hideLiveChatGiftButton(it.result as? View) } }
    }

    // 21.46+ can show the button as an overlay above a placeholder, and the placeholder
    // keeps its space in the chat input bar. Use the inline button container instead.
    if (is_21_46_or_greater) {
        insertLiteralOverride(45858211L, CommentsFilter::useLiveChatGiftButtonOverlay)
    }

    // endregion

    // region hide live chat shop button

    ::engagementPanelIconResources.dexMethodList.forEach { resolver ->
        EngagementPanelHeaderButtonFingerprint.hookMethod(scopedHook(resolver.toMethod()) {
            before {
                val iconType = it.args[0] as? Enum<*> ?: return@before
                CommentsFilter.hideLiveChatShopButton(outerParam.args[0] as ImageView, iconType)
            }
        })
    }

    // endregion

    // region show all live chat messages

    // The chat filter is a parameter of the continuation the live chat starts with.
    LiveChatControllerStartFingerprint.hookMethod(scopedHook(::liveChatContinuationFactory.method) {
        val continuationField = ::liveChatContinuationField.field
        before {
            val continuationData = it.args[0]
            if (innerDepth != 0 || !continuationField.declaringClass.isInstance(continuationData)) return@before
            val continuation = continuationField.get(continuationData) as? String ?: return@before
            val updated = CommentsFilter.setLiveChatInitialFilter(continuation)
            if (continuation != updated) continuationField.set(continuationData, updated)
        }
    })

    // endregion

    // region fix blank live chat

    // A paused chat drops its first response. Keep the continuation passed to the
    // actual request so a resume can retry even before any messages have arrived.
    val chat = ::chatController.field
    val waiting = ::awaitsFirstResponse.field
    val state = ::chatState.field
    val request = ::requestChat.method
    val resume = LiveChatControllerResumeFingerprint.method
    val continuationKey = "nexalloy.liveChatContinuation"
    LiveChatControllerRequestFingerprint.hookMethod(scopedHook(request) {
        before {
            if (it.thisObject === chat.get(outerParam.thisObject)) {
                XposedHelpers.setAdditionalInstanceField(outerParam.thisObject, continuationKey, it.args[0])
            }
        }
    })
    resume.hookMethod {
        before { it.setObjectExtra("paused", state.getInt(it.thisObject) == 2) }
        after {
            if (it.hasThrowable() || it.getObjectExtra("paused") != true) return@after
            val owner = it.thisObject
            synchronized(owner) {
                if (waiting.getBoolean(owner)) {
                    val continuation = XposedHelpers.getAdditionalInstanceField(owner, continuationKey)
                    if (continuation != null) request.invoke(chat.get(owner), continuation)
                }
            }
        }
    }

    // A panel hidden in landscape can miss the normal resume callback.
    LiveChatPanelStartFingerprint.hookMethod(scopedHook(::chatIsNotStopped.method) {
        before { resume.invoke(it.thisObject) }
    })
    mapOf(
        "start" to LiveChatControllerStartFingerprint,
        "request" to LiveChatControllerRequestFingerprint,
        "response" to LiveChatControllerResponseFingerprint,
        "pause" to LiveChatControllerPauseFingerprint,
        "resume" to LiveChatControllerResumeFingerprint,
        "stop" to LiveChatControllerStopFingerprint,
        "error" to LiveChatControllerErrorFingerprint
    ).forEach { (event, fingerprint) ->
        fingerprint.hookMethod {
            before {
                val owner = it.thisObject
                CommentsFilter.logLiveChat(event, state.getInt(owner), waiting.getBoolean(owner), chat.get(owner))
            }
        }
    }

    // endregion

    // region hide player chapters & timeline button

    // id.time_bar_chapter_title
    // id.time_bar_entry_point_tap_container

    if (is_21_23_or_greater) {
        val chapter = ThreadLocal<Boolean>()
        TimeBarEntryPointVisibilityFingerprint.hookMethod(scopedHook(::timeBarIsChapterMethod.method) {
            after { chapter.set(it.result as Boolean) }
        })
        TimeBarEntryPointVisibilityFingerprint.hookMethod(scopedHook(::timeBarSetVisibleMethod.method) {
            before { it.args[0] = LayoutComponentsFilter.showTimeBarEntryPoint(it.args[0] as Boolean, chapter.get() == true) }
        })
        TimeBarEntryPointVisibilityFingerprint.hookMethod { after { chapter.remove() } }
    } else {
        TimeBarChapterTitleVisibilityLegacyFingerprint.hookMethod(scopedHook(::timeBarChapterSetVisibleMethod.method) {
            before { it.args[0] = LayoutComponentsFilter.showTimeBarChapterTitle(it.args[0] as Boolean) }
        })
        ::timeBarTimelineVisibilityMethod.hookMethod(scopedHook(::timeBarTimelineSetVisibleMethod.method) {
            before { it.args[0] = LayoutComponentsFilter.showTimeBarInThisVideo(it.args[0] as Boolean) }
        })
    }

    // endregion

    // region hide auto-generated chapters

    // Hide auto-generated chapters before adding their timeline markers.
    AddTimelineMarkersFingerprint.hookMethod {
        before {
            if (LayoutComponentsFilter.hideAutoGeneratedChapters(it.args[0] as String)) {
                it.result = null
            }
        }
    }

    // endregion

    // region hide help & feedback menu

    ListMenuItemViewOnMeasureFingerprint.hookMethod {
        before {
            it.args[1] = LayoutComponentsFilter.hideHelpFeedbackMenuRow(
                it.thisObject as View, it.args[1] as Int
            )
        }
    }

    // endregion

    // id hook
    findViewById.hookMethod {
        val parent_container = getIdIdentifier("parent_container")
        val related_chip_cloud = getIdIdentifier("related_chip_cloud")
        val thumbnail_and_emoji_picker_container =
            getIdIdentifier("thumbnail_and_emoji_picker_container")
        val inline_extra_buttons_container = getIdIdentifier("inline_extra_buttons_container")
        val time_bar_chapter_title = getIdIdentifier("time_bar_chapter_title")
        val time_bar_entry_point_tap_container =
            getIdIdentifier("time_bar_entry_point_tap_container")
        after {
            val id = it.args[0] as Int
            val view = it.result as? View ?: return@after
            when (id) {
                parent_container -> LayoutComponentsFilter.hideSubscribedChannelsBar(view)
                related_chip_cloud -> LayoutComponentsFilter.hideInRelatedVideos(view)
                thumbnail_and_emoji_picker_container -> CommentsFilter.hideLiveChatEmojiButton(view)
                inline_extra_buttons_container -> CommentsFilter.hideLiveChatThanksButton(view)
                time_bar_chapter_title -> LayoutComponentsFilter.hideChapterTitle(view)
                time_bar_entry_point_tap_container -> LayoutComponentsFilter.hideChaptersTimelineButton(
                    view
                )
            }
        }
    }

    // layout hook
    DexMethod("Landroid/view/LayoutInflater;->inflate(ILandroid/view/ViewGroup;)Landroid/view/View;").hookMethod {
        val live_chat_ticker_item = getLayoutIdentifier("live_chat_ticker_item")
        // 21.49+ does not have the layout.
        val donation_companion = if (is_21_49_or_greater) null else getLayoutIdentifier("donation_companion")
        val album_card = getLayoutIdentifier("album_card")
        val content_pill = getLayoutIdentifier("content_pill")
        val bar = getLayoutIdentifier("bar")
        val sync_button = getLayoutIdentifier("sync_button")
        val tooltip_content_view = getLayoutIdentifier("tooltip_content_view")
        after {
            val view = it.result as? View ?: return@after
            when (it.args[0] as Int) {
                live_chat_ticker_item -> CommentsFilter.hideLiveChatDonatorsBar(view)
                donation_companion -> LayoutComponentsFilter.hideCrowdfundingBox(view)
                album_card -> LayoutComponentsFilter.hideAlbumCard(view)
                content_pill, bar -> LayoutComponentsFilter.hideLatestVideosButton(view)
                sync_button -> LayoutComponentsFilter.hideSyncButton(view)
                tooltip_content_view -> CommentsFilter.hideLiveChatTooltip(view)
            }
        }
    }

    // The search results can also show the filter bar as a chip cloud item of the results list.
    val addChipCloud = FrameLayout::class.java.getMethod("addView", View::class.java)
    val chipCloudContainer = ::chipCloudPresenterContainerField.field
    ChipCloudPresenterBindFingerprint.hookMethod(scopedHook(addChipCloud) {
        before {
            if (innerDepth == 0 && LayoutComponentsFilter.hideSearchChipCloud() &&
                it.thisObject === chipCloudContainer.get(outerParam.thisObject)
            ) {
                it.result = null
            }
        }
    })

    // getDimensionPixelSize hook
    DexMethod("Landroid/content/res/Resources;->getDimensionPixelSize(I)I").hookMethod {
        val filter_bar_height = getDimenIdentifier("filter_bar_height")
        val bar_container_height = getDimenIdentifier("bar_container_height")
        val parent_view_width_in_wide_mode = getDimenIdentifier("parent_view_width_in_wide_mode")
        after {
            val id = it.result as Int
            if (id == 0) return@after
            it.result = when (it.args[0]) {
                filter_bar_height -> LayoutComponentsFilter.hideInFeed(id)
                bar_container_height -> LayoutComponentsFilter.hideInSearch(id)
                parent_view_width_in_wide_mode -> LayoutComponentsFilter.hideSubscribedChannelsBar(
                    id
                )

                else -> return@after
            }
        }
    }
}

private fun PatchExecutor.hookFeedSubtitleSpan() {
    // The string passed to the span method is the returned string.
    // 21.42+ jumps to a shared return, so the register of a return instruction can't be used.
    val truncationSpan = ::feedSubtitleTruncationSpan.clazz
    val scope = ScopedHook { param ->
        if (!param.hasThrowable() && param.result === param.getObjectExtra("originalSubtitle")) {
            param.getObjectExtra("modifiedSubtitle")?.let { param.result = it }
        }
    }
    // A float value is passed which is used to determine subtitle text size.
    scope.hookInnerMethod(
        DexMethod("Landroid/util/TypedValue;->applyDimension(IFLandroid/util/DisplayMetrics;)F").toMethod(),
        before = {
            if (innerDepth == 0 && it.args[0] == TypedValue.COMPLEX_UNIT_SP) {
                outerParam.setObjectExtra("truncationDimension", it.args[1])
            }
        },
        after = {}
    )
    scope.hookInnerMethod(
        ::feedSubtitleSetSpan.method,
        before = {
            if (innerDepth != 0 || !truncationSpan.isInstance(it.args[1])) return@hookInnerMethod
            val dimension = outerParam.getObjectExtra("truncationDimension") as? Float ?: return@hookInnerMethod
            val original = it.args[0] as SpannableString
            val replacement = LayoutComponentsFilter.modifyFeedSubtitleSpan(original, dimension)
            if (replacement !== original) {
                outerParam.setObjectExtra("originalSubtitle", original)
                outerParam.setObjectExtra("modifiedSubtitle", replacement)
                it.args[0] = replacement
            }
        },
        after = {}
    )
    HideViewCountFingerprint.hookMethod(scope)
}

private fun PatchExecutor.hookCompactVideoViewCount() {
    // NexAlloy: intercept the formatted count before the empty check. The same formatter
    // also creates the title and upload time, so match the input proto by identity.
    val counts = ::compactVideoViewCountFields.fieldList
    CompactVideoViewCountFingerprint.hookMethod(scopedHook(::compactVideoText.method) {
        after {
            if (innerDepth != 0 || it.hasThrowable()) return@after
            val renderer = outerParam.args[1]
            if (counts.any { field ->
                    val count = field.get(renderer)
                    count != null && it.args.any { arg -> arg === count }
                }) {
                it.result = LayoutComponentsFilter.hideCompactVideoViewCount(it.result as? CharSequence)
            }
        }
    })
}

private fun PatchExecutor.hookHistoryVideoViewCount() {
    // NexAlloy: the app only prepares the upload time if the view count is nonempty.
    // Keep that check intact and hide the count where the two branches consume it.
    val count = ::historyVideoViewCountField.field
    HistoryVideoViewCountFingerprint.hookMethod(scopedHook(
        ::historyVideoText.method to {
            after {
                if (innerDepth != 0 || it.hasThrowable()) return@after
                val text = it.result as? CharSequence ?: return@after
                val value = count.get(outerParam.args[1]) ?: return@after
                if (it.args.any { arg -> arg === value } && LayoutComponentsFilter.hideCompactVideoViewCount(text) == null) {
                    outerParam.setObjectExtra("hiddenViewCount", text)
                }
            }
        },
        DexMethod("Landroid/text/TextUtils;->concat([Ljava/lang/CharSequence;)Ljava/lang/CharSequence;").toMethod() to {
            before {
                if (innerDepth != 0) return@before
                val hidden = outerParam.getObjectExtra("hiddenViewCount") ?: return@before
                val texts = it.args[0] as Array<*>
                if (texts.size == 3 && texts[2] === hidden && texts[1] == " \u00b7 ") {
                    it.result = LayoutComponentsFilter.concatHistoryVideoText(
                        arrayOf(texts[0] as CharSequence, texts[1] as CharSequence, null)
                    )
                }
            }
        },
        ::historyVideoSetText.method to {
            before {
                // The view count is the whole text of a video without an upload time.
                if (innerDepth != 0 || it.thisObject !== outerParam.thisObject) return@before
                val hidden = outerParam.getObjectExtra("hiddenViewCount") ?: return@before
                if (it.args[1] === hidden) it.args[1] = null
            }
        }
    ))
}
