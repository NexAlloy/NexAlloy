package io.github.nexalloy.morphe.youtube.layout.hide.shorts

import android.content.res.Resources
import android.view.MotionEvent
import android.view.View
import app.morphe.extension.shared.ResourceUtils.getIdIdentifier
import app.morphe.extension.youtube.patches.ShortsActionButtonsPatch
import app.morphe.extension.youtube.patches.components.ShortsFilter
import io.github.nexalloy.callMethod
import io.github.nexalloy.hookMethod
import io.github.nexalloy.morphe.resourceMappings
import io.github.nexalloy.morphe.setExtensionIsPatchIncluded
import io.github.nexalloy.morphe.shared.misc.litho.filter.addLithoFilter
import io.github.nexalloy.morphe.shared.misc.proto.hookElement
import io.github.nexalloy.morphe.shared.misc.proto.parseWithRegistry
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceCategory
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.switchesDialogPreference
import io.github.nexalloy.morphe.shared.misc.textcomponent.hookLithoSpannableString
import io.github.nexalloy.morphe.shared.misc.textcomponent.lithoSpannableStringPatch
import io.github.nexalloy.morphe.youtube.layout.buttons.navigation.NavigationBar
import io.github.nexalloy.morphe.youtube.misc.commandrouter.CommandRouterExecuteCommandFingerprint
import io.github.nexalloy.morphe.youtube.misc.commandrouter.commandRouterHookPatch
import io.github.nexalloy.morphe.youtube.misc.engagement.EngagementPanelHook
import io.github.nexalloy.morphe.youtube.misc.litho.filter.LithoFilter
import io.github.nexalloy.morphe.youtube.misc.litho.observer.LayoutReloadObserver
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_20_51_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_05_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_19_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_23_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_51_or_greater
import io.github.nexalloy.morphe.youtube.misc.proto.elementProtoParserHookPatch
import io.github.nexalloy.morphe.youtube.misc.settings.PreferenceScreen
import io.github.nexalloy.morphe.youtube.shared.filterPushNotification
import io.github.nexalloy.morphe.youtube.shared.pushNotificationHookPatch
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook
import org.luckypray.dexkit.wrap.DexMethod

val HideShortsComponents = patch(
    name = "Hide Shorts components",
    description = "Adds options to hide components related to Shorts.",
) {
    dependsOn(
        VersionCheck,
        commandRouterHookPatch,
        elementProtoParserHookPatch,
        EngagementPanelHook,
        LayoutReloadObserver,
        LithoFilter,
        lithoSpannableStringPatch,
        NavigationBar,
        pushNotificationHookPatch
    )

    PreferenceScreen.SHORTS.addPreferences(
        PreferenceCategory(
            titleKey = "morphe_shorts_feed_category_title",
            preferences = buildSet {
                // 20.26 has no horizontal carousels of Shorts.
                if (is_20_51_or_greater) {
                    add(
                        switchesDialogPreference(
                            key = "morphe_disable_shorts_swiping",
                            preferences = setOf(
                                SwitchPreference("morphe_disable_shorts_horizontal_swiping"),
                                SwitchPreference("morphe_disable_shorts_vertical_swiping")
                            )
                        )
                    )
                } else {
                    add(SwitchPreference("morphe_disable_shorts_vertical_swiping"))
                }
                add(SwitchPreference("morphe_hide_shorts_live_streams", titleKey = "morphe_hide_live_streams_title"))
                // 20.26 receives no content type, so posts cannot be found.
                if (is_20_51_or_greater) {
                    add(SwitchPreference("morphe_hide_shorts_posts"))
                }
            }
        )
    )

    // Each category is ordered like the player shows its components.
    PreferenceScreen.SHORTS_PLAYER_BUTTONS.addPreferences(
        // Like fountain may no longer be used by YT anymore.
        //SwitchPreference("morphe_hide_shorts_like_fountain"),
        SwitchPreference("morphe_disable_shorts_double_tap_to_like"),
        SwitchPreference("morphe_hide_shorts_action_button_labels"),
        SwitchPreference("morphe_hide_shorts_like_button", titleKey = "morphe_hide_like_button_title"),
        SwitchPreference("morphe_hide_shorts_comments_button", titleKey = "morphe_hide_comments_button_title"),
        SwitchPreference("morphe_hide_shorts_save_button", titleKey = "morphe_hide_save_button_title"),
        SwitchPreference("morphe_hide_shorts_share_button", titleKey = "morphe_hide_share_button_title"),
        SwitchPreference("morphe_hide_shorts_remix_button", titleKey = "morphe_hide_remix_button_title"),
        SwitchPreference("morphe_hide_shorts_sound_button")
    )

    PreferenceScreen.SHORTS_PLAYER_OVERLAY.addPreferences(
        SwitchPreference("morphe_hide_shorts_gesture_hints"),
        SwitchPreference("morphe_hide_shorts_paused_overlay_buttons"),
        // SwitchPreference("morphe_hide_shorts_navigation_bar", titleKey = "morphe_hide_navigation_bar_title")
    )

    PreferenceScreen.SHORTS_PLAYER_SUGGESTED_ACTIONS.addPreferences(
        SwitchPreference("morphe_hide_shorts_preview_comment", titleKey = "morphe_hide_comments_preview_comment_title"),
        SwitchPreference("morphe_hide_shorts_save_sound_button"),
        SwitchPreference("morphe_hide_shorts_use_sound_button"),
        SwitchPreference("morphe_hide_shorts_use_template_button"),
        SwitchPreference("morphe_hide_shorts_upcoming_button"),
        SwitchPreference("morphe_hide_shorts_effect_button"),
        SwitchPreference("morphe_hide_shorts_green_screen_button"),
        SwitchPreference("morphe_hide_shorts_hashtag_button"),
        SwitchPreference("morphe_hide_shorts_new_posts_button"),
        SwitchPreference("morphe_hide_shorts_shop_button", titleKey = "morphe_hide_shop_button_title"),
        SwitchPreference("morphe_hide_shorts_tagged_products"),
        SwitchPreference("morphe_hide_shorts_search_suggestions"),
        SwitchPreference("morphe_hide_shorts_super_thanks_button")
    )

    PreferenceScreen.SHORTS_PLAYER_VIDEO_DETAILS.addPreferences(
        SwitchPreference("morphe_hide_shorts_header", summary = true)
    )
    // Older versions receive the top bar as toolbar buttons, which are only Search and More.
    if (is_21_19_or_greater) {
        PreferenceScreen.SHORTS_PLAYER_VIDEO_DETAILS.addPreferences(
            SwitchPreference("morphe_hide_shorts_gemini_button"),
            SwitchPreference("morphe_hide_shorts_chat_button", titleKey = "morphe_hide_toolbar_chat_button_title")
        )
    }
    PreferenceScreen.SHORTS_PLAYER_VIDEO_DETAILS.addPreferences(
        SwitchPreference("morphe_hide_shorts_join_button", titleKey = "morphe_hide_join_button_title"),
        SwitchPreference("morphe_hide_shorts_subscribe_button", titleKey = "morphe_hide_subscribe_button_title"),
        SwitchPreference("morphe_hide_shorts_ai_button"),
        SwitchPreference("morphe_hide_shorts_auto_dubbed_label"),
        SwitchPreference("morphe_hide_shorts_location_label"),
        SwitchPreference("morphe_hide_shorts_channel_bar", titleKey = "morphe_hide_channel_bar_title"),
        SwitchPreference("morphe_hide_shorts_info_panel"),
        SwitchPreference("morphe_hide_shorts_full_video_link_label"),
        SwitchPreference("morphe_hide_shorts_video_title", titleKey = "morphe_hide_video_title_title"),
        SwitchPreference("morphe_hide_shorts_sound_metadata_label")
    )

    PreferenceScreen.SHORTS.addPreferences(
        switchesDialogPreference(
            key = "morphe_hide_shorts_where",
            titleKey = "morphe_hide_shorts_category_title",
            preferences = setOf(
                SwitchPreference("morphe_hide_shorts_channel", titleKey = "morphe_hide_in_channel_page_title"),
                SwitchPreference("morphe_hide_shorts_home"),
                SwitchPreference("morphe_hide_shorts_notifications"),
                SwitchPreference("morphe_hide_shorts_search", titleKey = "morphe_hide_in_search_results_title"),
                SwitchPreference("morphe_hide_shorts_subscriptions"),
                SwitchPreference("morphe_hide_shorts_video_description"),
                SwitchPreference("morphe_hide_shorts_history", titleKey = "morphe_hide_in_watch_history_title")
            )
        ),

    )

    addLithoFilter(ShortsFilter())
    setExtensionIsPatchIncluded(ShortsFilter::class.java)

    // region Hide the Shorts header.

    // The header is hidden in the layout, and the app shows it after looking it up.
    val headerId = resourceMappings["id", "reel_static_header_group"]
    val findById = View::class.java.getDeclaredMethod("findViewById", Int::class.javaPrimitiveType)
    ShortsStaticHeaderFingerprint.hookMethod(scopedHook(findById) {
        after {
            if (!it.hasThrowable() && it.args[0] == headerId) {
                it.result = ShortsFilter.hideShortsHeader(it.result as View?)
            }
        }
    })

    val elementHeaderId = resourceMappings["id", "elements_top_bar_container"]
    ShortsHeaderElementContainerFingerprint.hookMethod(scopedHook(findById) {
        after {
            if (!it.hasThrowable() && it.args[0] == elementHeaderId) {
                ShortsFilter.hideShortsHeaderElement(it.result as? View ?: return@after)
            }
        }
    })

    // endregion

    // region Hide the empty bar below a Short.

    // The container of the bar below a Short keeps its height when the filter hides the bar,
    // such as the comment bar, so the Short is shown above an empty black bar.
    if (is_20_51_or_greater) {
        val actionBar = resourceMappings["id", "reel_bottom_action_bar_container"]
        View::class.java.getDeclaredMethod("findViewById", Int::class.javaPrimitiveType).hookMethod {
            after {
                if (it.args[0] == actionBar) ShortsFilter.hideEmptyBottomActionBar(it.result as? View)
            }
        }
    }

    // endregion

    // region Show the navigation bar below the Shorts that show the comment bar instead of it.

    // TODO: Restore navigation mode at each ReelWatchConfig field read when a channel Short's comment bar is hidden.

    // endregion

    // region Hide sound button.

    if (!is_21_05_or_greater) {
        val pivotSize = resourceMappings["dimen", "reel_player_right_pivot_v2_size"]
        Resources::class.java.getDeclaredMethod("getDimensionPixelSize", Int::class.javaPrimitiveType).hookMethod {
            after {
                if (it.args[0] == pivotSize && !it.hasThrowable()) {
                    it.result = ShortsFilter.getSoundButtonSize(it.result as Int)
                }
            }
        }
    }

    // endregion

    // region Hide the navigation bar.

    // TODO: Set the bottom container and pivot views, then hide the pivot and override the container height.

    // endregion

    filterPushNotification(ShortsFilter::hideShortsNotificationBytes)

    // region Hide the components of the player overlay drawn with RenderNext.

    if (is_21_19_or_greater) hookElement(ShortsFilter::hideTopBarButtons)
    hookElement(ShortsFilter::hidePlayerOverlayComponents)

    // endregion

    hookLithoSpannableString(ShortsFilter::onLithoTextLoaded)
    ShortsPlayerViewCreatedFingerprint.hookMethod {
        before { ShortsActionButtonsPatch.onShortsViewCreated(it.args[0] as View) }
    }

    // region Disable double-tap to like.

    if (is_21_51_or_greater) {
        // Forget the first tap, so the second tap is the first tap of another double tap.
        val traced = ::tracedFirstTapField.field
        val untraced = ::untracedFirstTapField.field
        DoubleTapToLikeLogicFingerprint.hookMethod {
            before {
                if (!ShortsFilter.allowDoubleTapToLike(true)) {
                    traced.set(it.thisObject, null)
                    untraced.setBoolean(it.thisObject, false)
                }
            }
        }
    } else {
        val doubleTapField = ::isDoubleTapField.field
        DoubleTapToLikeLogicLegacyFingerprint.hookMethod {
            before {
                val original = doubleTapField.getBoolean(it.thisObject)
                doubleTapField.setBoolean(it.thisObject, ShortsFilter.allowDoubleTapToLike(original))
            }
        }
    }

    // endregion

    // region Double tap on the sound of a Short likes it instead of opening the page of the sound.

    // NexAlloy: defer hooking the inherited ViewGroup.dispatchTouchEvent until the first
    // Shorts player is constructed. The hook stays installed on return to the feed,
    // so it must still check the receiver before forwarding touches to ShortsFilter.
    val touches = if (is_21_51_or_greater) ::shortsPlayerTouchEvents else ::shortsPlayerTouchEventsLegacy
    val players = touches.dexMethodList.map { it.toMethod().declaringClass }
    val api = xposed
    players.groupBy { it.getMethod("dispatchTouchEvent", MotionEvent::class.java) }.forEach { (dispatch, types) ->
        val playerTypes = types.toTypedArray()
        val install = lazy {
            api.hook(dispatch).intercept { chain ->
                val view = chain.thisObject
                if (playerTypes.any { it.isInstance(view) } &&
                    ShortsFilter.onPlayerTouch(view as View, chain.getArg(0) as MotionEvent)
                ) true else chain.proceed()
            }
        }
        types.forEach { type ->
            type.declaredConstructors.forEach { constructor ->
                constructor.hookMethod { after { if (!it.hasThrowable()) install.value } }
            }
        }
    }

    // Commands of Elements components, such as of the sound label, are run by the command router.
    CommandRouterExecuteCommandFingerprint.hookMethod {
        before {
            val command = it.args[0] ?: return@before
            @Suppress("UNCHECKED_CAST")
            val context = it.args[1] as Map<String, Any>?
            if (ShortsFilter.delaySoundPageBytes({ command.callMethod("toByteArray") as ByteArray }, context)) {
                it.result = null
            }
        }
    }

    // endregion

    // region Disable vertical swiping.

    // Only touches and mouse wheels see a pager that cannot scroll vertically. Scrolls that the app starts,
    // such as autoplay going to the next Short, check the layout manager as well and still work.
    val reelRecyclerView = RecyclerViewOnTouchEventFingerprint.method.declaringClass.classLoader!!
        .loadClass(REEL_RECYCLER_VIEW_CLASS)
    val layoutManager = ::shortsTouchLayoutManagerField.field
    val canScrollVertically = ::shortsCanScrollVerticallyMethod.method
    listOf(
        RecyclerViewOnInterceptTouchEventFingerprint,
        RecyclerViewOnTouchEventFingerprint,
        RecyclerViewOnGenericMotionEventFingerprint
    ).forEach { event ->
        event.hookMethod(scopedHook(canScrollVertically) {
            after {
                val pager = outerParam.thisObject
                if (innerDepth == 0 && !it.hasThrowable() && reelRecyclerView.isInstance(pager) &&
                    layoutManager.get(pager) === it.thisObject
                ) {
                    it.result = ShortsFilter.allowVerticalSwiping(it.result as Boolean)
                }
            }
        })
    }

    val refreshChild = ::swipeRefreshLayoutChildField.field
    SwipeRefreshLayoutCanChildScrollUpFingerprint.hookMethod {
        before {
            if (ShortsFilter.disablePullToRefresh() && reelRecyclerView.isInstance(refreshChild.get(it.thisObject))) {
                it.result = true
            }
        }
    }

    // endregion

    // region Filter the Shorts sequence.

    // Removing live streams, posts, promotions and surveys before the player queues them avoids empty pages.
    val sequenceResponse = if (is_21_23_or_greater) ReelSequenceResponseFingerprint
        else ReelSequenceResponseLegacyFingerprint
    val responseType = sequenceResponse.method.parameterTypes.first()
    val defaultInstance = responseType.declaredFields.single {
        java.lang.reflect.Modifier.isStatic(it.modifiers) && it.type == responseType
    }.apply { isAccessible = true }.get(null)!!
    val parse = parseWithRegistry()
    sequenceResponse.hookMethod {
        before {
            val original = it.args[0] ?: return@before
            val updated = ShortsFilter.filterSequenceResponseBytes {
                original.callMethod("toByteArray") as ByteArray
            } ?: return@before
            it.args[0] = parse(defaultInstance, updated)
        }
    }

    // endregion

    // region Hide Shorts gesture hints.

    DexMethod("Landroid/view/ViewStub;->setInflatedId(I)V").hookMethod {
        val speedmaster_indicator_chip = getIdIdentifier("speedmaster_indicator_chip")
        val reel_speedmaster_edu_container = getIdIdentifier("reel_speedmaster_edu_container")
        after {
            val id = it.args[0]
            if (id == speedmaster_indicator_chip || id == reel_speedmaster_edu_container) {
                ShortsFilter.hideGestureHints(it.thisObject as View?)
            }
        }
    }

    // endregion
}
