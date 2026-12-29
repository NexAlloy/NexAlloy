package io.github.nexalloy.morphe.youtube.misc.settings

import android.app.Activity
import android.content.Context
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import app.morphe.extension.shared.ResourceUtils
import app.morphe.extension.shared.settings.autoexport.AutoExportSettings
import app.morphe.extension.shared.settings.preference.TitledPreferenceCategory
import app.morphe.extension.youtube.patches.NativeSnackbarPatch
import app.morphe.extension.youtube.settings.YouTubeActivityHook
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XC_MethodReplacement
import io.github.nexalloy.R
import io.github.nexalloy.hookMethod
import io.github.nexalloy.invokeOriginalMethod
import io.github.nexalloy.morphe.shared.misc.initialization.initializationPatch
import io.github.nexalloy.morphe.shared.misc.settings.AddPreferencesFromResourceFingerprint
import io.github.nexalloy.morphe.shared.misc.settings.SettingsNameHook
import io.github.nexalloy.morphe.shared.misc.settings.morpheSettingsPreferences
import io.github.nexalloy.morphe.shared.misc.settings.preference.BasePreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.BasePreferenceScreen
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceScreenPreference.Sorting
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.shared.settings.preferences
import io.github.nexalloy.morphe.youtube.insertLiteralOverride
import io.github.nexalloy.morphe.youtube.layout.buttons.overlay.PlayerOverlayButtonsSettings
import io.github.nexalloy.morphe.youtube.misc.commandrouter.commandRouterHookPatch
import io.github.nexalloy.morphe.youtube.misc.fix.accessibility.fixAccessibilityPatch
import io.github.nexalloy.morphe.youtube.misc.fix.contentprovider.fixContentProviderPatch
import io.github.nexalloy.morphe.youtube.misc.fix.darktheme.fixDarkThemeSwitchPatch
import io.github.nexalloy.morphe.youtube.misc.fix.delayedping.fixDelayedPingCrashPatch
import io.github.nexalloy.morphe.youtube.misc.fix.guidecache.fixGuideCachePatch
import io.github.nexalloy.morphe.youtube.misc.fix.likebutton.fixLikeButtonPatch
import io.github.nexalloy.morphe.youtube.misc.fix.location.fixLocationSettingPatch
import io.github.nexalloy.morphe.youtube.misc.fix.mediasession.fixMediaSessionStopPatch
import io.github.nexalloy.morphe.youtube.misc.fix.offlinestartup.fixOfflineStartupPatch
import io.github.nexalloy.morphe.youtube.misc.fix.padding.fixPagePaddingPatch
import io.github.nexalloy.morphe.youtube.misc.fix.pipchatbar.fixPipChatBarPatch
import io.github.nexalloy.morphe.youtube.misc.fix.playbackspeed.fixPlaybackSpeedWhilePlayingPatch
import io.github.nexalloy.morphe.youtube.misc.fix.preference.fixPreferenceIconPatch
import io.github.nexalloy.morphe.youtube.misc.fix.searchfocus.fixSearchFocusPatch
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_20_31_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_30_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_45_or_greater
import io.github.nexalloy.morphe.youtube.shared.YOUTUBE_MAIN_ACTIVITY_CLASS_TYPE
import io.github.nexalloy.patch
import org.luckypray.dexkit.wrap.DexMethod

val SettingsHook = patch(
    name = "<SettingsHook>"
) {
    dependsOn(
        PlayerOverlayButtonsSettings,
        commandRouterHookPatch,
        VersionCheck,
        fixAccessibilityPatch,
        fixPlaybackSpeedWhilePlayingPatch,
        fixPreferenceIconPatch,
        fixLikeButtonPatch,
        fixContentProviderPatch,
        fixDelayedPingCrashPatch,
        fixLocationSettingPatch,
        fixSearchFocusPatch,
        fixGuideCachePatch,
        fixPipChatBarPatch,
        fixPagePaddingPatch,
        fixMediaSessionStopPatch,
        fixOfflineStartupPatch,
        fixDarkThemeSwitchPatch,
        initializationPatch()
    )

    val settingsName = SettingsNameHook(this)
    AddPreferencesFromResourceFingerprint.hookMethod {
        val settings_fragment = ResourceUtils.getXmlIdentifier("settings_fragment")
        val settings_fragment_cairo = ResourceUtils.getXmlIdentifier("settings_fragment_cairo")
        before { param ->
            val xml = when (param.args[0] as Int) {
                0 -> return@before
                settings_fragment -> R.xml.yt_morphe_settings
                settings_fragment_cairo -> R.xml.yt_morphe_settings_cairo
                else -> return@before
            }

            param.invokeOriginalMethod(arrayOf(xml))
            settingsName.apply(param.thisObject, cairo = xml == R.xml.yt_morphe_settings_cairo)
        }
    }

    val superOnCreateMethod = ::licenseActivitySuperOnCreate.method
    val superOnCreate = xposed.getInvoker(superOnCreateMethod)

    ::licenseActivityOnCreateFingerprint.hookMethod(object : XC_MethodReplacement() {
        override fun replaceHookedMethod(param: XC_MethodHook.MethodHookParam) {
            val activity = param.thisObject as Activity
            YouTubeActivityHook.initialize(activity)
            activity.theme.applyStyle(R.style.ListDividerNull, true)
            superOnCreate.invokeSpecial(param.thisObject, *param.args)
        }
    })

    // Remove other methods as they will break as the onCreate method is modified above.
    ::licenseActivityNOTonCreate.dexMethodList.forEach {
        if (it.returnTypeName == "void" && it.name != "onBackPressed") {
            it.hookMethod(XC_MethodReplacement.DO_NOTHING)
        }
    }

    val settingsActivityClass = ::licenseActivityClass.clazz
    settingsActivityClass.getMethod("onBackPressed").hookMethod {
        before {
            if (!settingsActivityClass.isInstance(it.thisObject)) return@before
            val activity = it.thisObject as Activity
            if (!YouTubeActivityHook.handleBackPress(activity)) activity.finish()
            it.result = null
        }
    }

    if (!is_21_30_or_greater) {
        PreferenceScreen.NAVIGATION.addPreferences(
            SwitchPreference("morphe_restore_old_settings_menus")
        )
    }

    PreferenceScreen.MORPHE_SETTINGS.addPreferences(
        SwitchPreference("morphe_settings_search_bar", summary = true),
        SwitchPreference("morphe_settings_search_history"),
        SwitchPreference("morphe_show_menu_icons"),
        SwitchPreference("morphe_native_snackbar", summary = true),
        *morpheSettingsPreferences()
    )

    PreferenceScreen.addAboutPreference(PreferenceScreen.MISCELLANEOUS)

    // Update shared dark mode status based on YT theme.
    // This is needed because YT allows forcing light/dark mode
    // which then differs from the system dark mode status.
    SetThemeFingerprint.hookMethod {
        after { param ->
            if (!param.hasThrowable()) YouTubeActivityHook.updateLightDarkModeStatus(param.result as Enum<*>)
        }
    }

    // Add setting to force Cairo settings fragment on/off.
    if (!is_21_30_or_greater) {
        insertLiteralOverride(45532100L, YouTubeActivityHook::useCairoSettingsFragment)
    }

    // Bold icon resources are found starting in 20.23, but many YT icons are not bold.
    // 20.31 is the first version that seems to have all the bold icons.
    if (is_20_31_or_greater) {
        insertLiteralOverride(45685201L, YouTubeActivityHook::useBoldIcons)
    }

    // Show a line above the titled categories of the Morphe settings, like the YouTube settings.
    TitledPreferenceCategory.setShowDividers(true)

    // Show the section and toolbar titles of the Morphe settings in the style of the app section titles.
    if (is_21_45_or_greater) {
        val fontField = ::settingsSectionHeaderFontField.field
        val styleField = ::settingsSectionHeaderStyleField.field
        val setFont = ::settingsSectionHeaderSetFontMethod.method
        val headerConstructor = fontField.declaringClass.getDeclaredConstructor(Context::class.java)
            .apply { isAccessible = true }
        val textViewConstructor = setFont.parameterTypes[2].getConstructor(Context::class.java)
        TitledPreferenceCategory.setAppTitleStyleProvider { context ->
            // A new section of the app chooses the style as for the sections of the app settings.
            val header = headerConstructor.newInstance(context)
            val font = fontField.get(header) ?: return@setAppTitleStyleProvider null
            val textView = textViewConstructor.newInstance(context) as TextView
            setFont.invoke(font, styleField.get(null), context, textView)
            textView
        }
    }

    // Show the extension messages in the YouTube snackbar instead of a toast,
    // by running the command a server response shows a snackbar with.
    DexMethod("$YOUTUBE_MAIN_ACTIVITY_CLASS_TYPE->onCreate(Landroid/os/Bundle;)V").hookMethod {
        before {
            AutoExportSettings.registerIfEnabled()
            NativeSnackbarPatch.initialize()
        }
    }

    // Show the snackbars right above the navigation bar and the miniplayer.
    // NexAlloy: the container caches the message top immediately after super.onLayout.
    // Keep that cache in sync without intercepting FrameLayout.onLayout app-wide.
    val messageView = ::bottomMessageView.field
    val messageTop = ::bottomMessageTop.field
    BottomUiContainerOnLayoutFingerprint.hookMethod {
        after {
            if (it.hasThrowable()) return@after
            val container = it.thisObject as FrameLayout
            NativeSnackbarPatch.removeExtraBottomRoom(container)
            val message = messageView.get(container) as? View ?: return@after
            messageTop.setInt(container, message.top)
        }
    }

    // Do not leave the snackbars at the height of the closed keyboard.
    val bottomUiContainer = ::bottomUiContainerField.field
    BottomUiContainerMarginFingerprint.hookMethod {
        before {
            val container = bottomUiContainer.get(it.thisObject) as FrameLayout? ?: return@before
            it.args[0] = NativeSnackbarPatch.getBottomMargin(container, it.args[0] as Int)
        }
    }

    PreferenceScreen.close()
}

object PreferenceScreen : BasePreferenceScreen(
    rootScreenLayout = "@layout/preference_with_icon",
    groupLayout = "@layout/preference_group_title",
    // The bold app icons are found starting in 20.31, the first version that shows bold icons.
    hasAppBoldIcons = { is_20_31_or_greater }
) {
    // Groups and the screens of a group are shown in the order they are declared.
    // If no preferences are added to a screen, the screen will not be added to the settings.
    private val CONTENT = Group("morphe_settings_group_content")
    private val PLAYBACK = Group("morphe_settings_group_playback")
    private val INTEGRATIONS = Group("morphe_settings_group_integrations")
    private val APP = Group("morphe_settings_group_app")
    val MISCELLANEOUS = Group("morphe_settings_group_miscellaneous", titleKey = "morphe_misc_screen_title")

    val ADS = rootScreen(
        key = "morphe_ads_screen",
        icon = "ads",
        group = CONTENT
    )
    val FEED = rootScreen(
        key = "morphe_feed_screen",
        icon = "feed",
        appIconBold = "@drawable/yt_outline_experimental_play_square_stack_vd_theme_24",
        group = CONTENT
    )
    val SHORTS = rootScreen(
        key = "morphe_shorts_screen",
        icon = "shorts",
        appIconBold = "@drawable/yt_outline_experimental_shorts_vd_theme_24",
        titleKey = "morphe_shorts_title",
        group = CONTENT
    )
    val COMMENTS = rootScreen(
        key = "morphe_comments_screen",
        icon = "comments",
        appIcon = "@drawable/yt_outline_message_bubble_left_vd_theme_24",
        appIconBold = "@drawable/yt_outline_experimental_text_bubble_vd_theme_24",
        group = CONTENT
    )
    val DOWNLOADS = rootScreen(
        key = "morphe_external_downloader_screen",
        icon = "general",
        appIcon = "@drawable/yt_outline_download_vd_theme_24",
        appIconBold = "@drawable/yt_outline_experimental_download_vd_theme_24",
        sorting = Sorting.UNSORTED,
        group = CONTENT
    )
    val PLAYER = rootScreen(
        key = "morphe_player_screen",
        icon = "player",
        appIcon = "@drawable/yt_outline_play_arrow_vd_theme_24",
        appIconBold = "@drawable/yt_outline_experimental_play_vd_theme_24",
        group = PLAYBACK
    )
    val VIDEO = rootScreen(
        key = "morphe_video_screen",
        icon = "video",
        appIcon = "@drawable/yt_outline_hd_vd_theme_24",
        appIconBold = "@drawable/yt_outline_experimental_hd_vd_theme_24",
        sorting = Sorting.UNSORTED,
        group = PLAYBACK
    )
    val GESTURES = rootScreen(
        key = "morphe_gestures_screen",
        icon = "gestures",
        group = PLAYBACK
    )
    val CAPTIONS = rootScreen(
        key = "morphe_captions_screen",
        icon = "captions",
        appIcon = "@drawable/yt_outline_closed_caption_vd_theme_24",
        appIconBold = "@drawable/yt_outline_experimental_closed_captions_vd_theme_24",
        sorting = Sorting.UNSORTED,
        group = PLAYBACK
    )
    val SPONSORBLOCK = rootScreen(
        key = "morphe_sponsorblock_screen",
        icon = "sponsorblock",
        sorting = Sorting.UNSORTED,
        group = INTEGRATIONS
    )
    val DEARROW = rootScreen(
        key = "morphe_dearrow_screen",
        icon = "dearrow",
        titleKey = "morphe_dearrow_vote_title",
        sorting = Sorting.UNSORTED,
        group = INTEGRATIONS
    )
    val RETURN_YOUTUBE_DISLIKE = rootScreen(
        key = "morphe_return_youtube_dislike_screen",
        icon = "return_youtube_dislike",
        appIconBold = "@drawable/yt_outline_experimental_thumb_down_vd_theme_24",
        titleKey = "morphe_ryd_screen_title",
        sorting = Sorting.UNSORTED,
        group = INTEGRATIONS
    )
    val DISCORD_RPC = rootScreen(
        key = "morphe_discord_rpc_screen",
        icon = "discord_rpc",
        sorting = Sorting.UNSORTED,
        group = INTEGRATIONS
    )
    val GENERAL = rootScreen(
        key = "morphe_general_screen",
        icon = "general",
        appIcon = "@drawable/yt_outline_gear_vd_theme_24",
        appIconBold = "@drawable/yt_outline_experimental_gear_vd_theme_24",
        titleKey = "morphe_general_title",
        group = APP
    )
    val APPEARANCE = rootScreen(
        key = "morphe_appearance_screen",
        icon = "appearance",
        titleKey = "morphe_appearance_title",
        group = APP
    )
    val NAVIGATION = rootScreen(
        key = "morphe_navigation_screen",
        icon = "navigation",
        group = APP
    )
    val PRIVACY = rootScreen(
        key = "morphe_privacy_screen",
        icon = "privacy",
        group = APP
    )
    val MORPHE_SETTINGS = rootScreen(
        key = "morphe_morphe_settings_screen",
        icon = "morphe",
        group = MISCELLANEOUS
    )
    val MISC = rootScreen(
        key = "morphe_advanced_screen",
        icon = "advanced",
        titleKey = "morphe_captions_advanced_title",
        group = MISCELLANEOUS
    )

    val SEEKBAR = Screen(
        key = "morphe_seekbar_screen",
        titleKey = "morphe_settings_screen_07_seekbar_title",
        parent = PLAYER
    )
    val SHORTS_PLAYER = Screen(
        key = "morphe_shorts_player_screen",
        sorting = Sorting.UNSORTED,
        parent = SHORTS
    )
    val SWIPE_CONTROLS = Screen(
        key = "morphe_swipe_controls_screen",
        titleKey = "morphe_settings_screen_08_swipe_controls_title",
        sorting = Sorting.UNSORTED,
        parent = GESTURES
    )
    val TRANSLATION = Screen(
        key = "morphe_translation_screen",
        titleKey = "morphe_niconico_comments_translation_title",
        sorting = Sorting.UNSORTED,
        parent = GENERAL
    )

    val VIDEO_QUALITY = VIDEO.Category(
        key = "morphe_video_quality_category",
        categorySorting = Sorting.UNSORTED
    )
    val VIDEO_SPEED = VIDEO.Category(
        key = "morphe_video_speed_category",
        categorySorting = Sorting.UNSORTED
    )
    val VIDEO_AUDIO = VIDEO.Category(
        key = "morphe_video_audio_category",
        categorySorting = Sorting.BY_TITLE
    )
    val VIDEO_PICTURE = VIDEO.Category(
        key = "morphe_video_picture_category",
        categorySorting = Sorting.BY_TITLE
    )
    val VIDEO_PLAYBACK = VIDEO.Category(
        key = "morphe_video_playback_category",
        titleKey = "morphe_settings_group_playback_title",
        categorySorting = Sorting.BY_TITLE
    )

    val PLAYER_FULLSCREEN = PLAYER.Category(key = "morphe_player_fullscreen_category")
    val PLAYER_AUTOPLAY = PLAYER.Category(key = "morphe_player_autoplay_category")
    val PLAYER_BACKGROUND = PLAYER.Category(key = "morphe_player_background_category")
    val PLAYER_END_SCREEN = PLAYER.Category(key = "morphe_player_end_screen_category")
    val PLAYER_COMPONENTS = PLAYER.Category(key = "morphe_player_components_category")

    val PLAYER_PANELS = PLAYER.Category(key = "morphe_player_panels_category")

    val GENERAL_PLAYLISTS = GENERAL.Category(
        key = "morphe_general_playlists_category",
        titleKey = "morphe_feed_playlists_category_title"
    )
    val GENERAL_POPUPS = GENERAL.Category(key = "morphe_general_popups_category")

    val COMMENTS_SECTION = COMMENTS.Category(key = "morphe_comments_section_category")
    val COMMENTS_BUTTONS = COMMENTS.Category(
        key = "morphe_comments_buttons_category",
        titleKey = "morphe_buttons_category_title"
    )

    val SHORTS_AUTOPLAY = SHORTS.Category(key = "morphe_shorts_autoplay_category")
    val SHORTS_MENU = SHORTS.Category(key = "morphe_shorts_menu_category")

    val SHORTS_PLAYER_BUTTONS = SHORTS_PLAYER.Category(
        key = "morphe_shorts_player_buttons_category",
        titleKey = "morphe_buttons_category_title"
    )
    val SHORTS_PLAYER_SUGGESTED_ACTIONS = SHORTS_PLAYER.Category(key = "morphe_shorts_player_suggested_actions_category")
    val SHORTS_PLAYER_VIDEO_DETAILS = SHORTS_PLAYER.Category(key = "morphe_shorts_player_video_details_category")
    val SHORTS_PLAYER_OVERLAY = SHORTS_PLAYER.Category(
        key = "morphe_shorts_player_overlay_category",
        titleKey = "morphe_swipe_overlay_category_title"
    )

    val FEED_SHELVES = FEED.Category(key = "morphe_feed_shelves_category")
    val FEED_CHANNELS = FEED.Category(key = "morphe_feed_channels_category")
    val FEED_BANNERS = FEED.Category(key = "morphe_feed_banners_category")
    val FEED_THUMBNAILS = FEED.Category(key = "morphe_feed_thumbnails_category")
    val FEED_VIDEO_MENU = FEED.Category(key = "morphe_feed_video_menu_category")
    val FEED_POSTS = FEED.Category(key = "morphe_feed_posts_category")
    val FEED_PLAYLISTS = FEED.Category(key = "morphe_feed_playlists_category")

    override fun commit(preference: BasePreference) {
        preferences += preference
    }
}
