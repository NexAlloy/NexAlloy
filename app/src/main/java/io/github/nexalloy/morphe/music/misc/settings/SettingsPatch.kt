/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/5751
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.music.misc.settings

import android.app.Activity
import android.os.Bundle
import app.morphe.extension.music.settings.MusicActivityHook
import app.morphe.extension.music.settings.preference.AppLanguagePreference
import app.morphe.extension.shared.Logger
import app.morphe.extension.shared.ResourceUtils
import app.morphe.extension.shared.Utils
import app.morphe.extension.shared.settings.autoexport.AutoExportSettings
import app.morphe.extension.shared.settings.preference.SettingsGroupCategory
import de.robv.android.xposed.XC_MethodReplacement
import io.github.nexalloy.R
import io.github.nexalloy.atLast
import io.github.nexalloy.hookMethod
import io.github.nexalloy.morphe.music.misc.playservice.versionCheckPatch
import io.github.nexalloy.morphe.music.shared.MusicActivityOnCreateFingerprint
import io.github.nexalloy.morphe.shared.misc.initialization.initializationPatch
import io.github.nexalloy.morphe.shared.misc.settings.AddPreferencesFromResourceFingerprint
import io.github.nexalloy.morphe.shared.misc.settings.SettingsNameHook
import io.github.nexalloy.morphe.shared.misc.settings.morpheSettingsPreferences
import io.github.nexalloy.morphe.shared.misc.settings.preference.BasePreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.NonInteractivePreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceScreenPreference.Sorting
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.YouTubePreferenceScreen
import io.github.nexalloy.morphe.shared.settings.preferences
import io.github.nexalloy.patch

val SettingsHook = patch(
    description = "Adds settings for Morphe to YouTube Music.",
) {
    dependsOn(
        versionCheckPatch,
        initializationPatch()
    )

    val settingsName = SettingsNameHook(this)
    val addPreferencesFromResource = AddPreferencesFromResourceFingerprint.method

    ::PreferenceFragmentCompat_setPreferencesFromResource.hookMethod {
        before {
            val context = Utils.getContext()
            val preferencesName = context.resources.getResourceName(it.args[0] as Int)
            Logger.printDebug { "setPreferencesFromResource $preferencesName" }
            if (!preferencesName.endsWith("settings_headers")) return@before
            addPreferencesFromResource(it.thisObject, R.xml.yt_morphe_settings_music)
            addPreferencesFromResource(it.thisObject, it.args[0])
            settingsName.apply(it.thisObject)
            it.result = Unit
        }
    }

    PreferenceScreen.MORPHE_SETTINGS.addPreferences(
        SwitchPreference("morphe_settings_search_bar", summary = true),
        SwitchPreference("morphe_settings_search_history"),
        SwitchPreference("morphe_show_menu_icons"),
        *morpheSettingsPreferences()
    )

    PreferenceScreen.addAboutPreference(PreferenceScreen.MISCELLANEOUS)

    PreferenceScreen.GENERAL.addPreferences(
        NonInteractivePreference(
            key = "morphe_music_app_language",
            summaryKey = null,
            tag = AppLanguagePreference::class.java,
            selectable = true
        ),
    )

    val superOnCreateMethod =
        Activity::class.java.getDeclaredMethod("onCreate", Bundle::class.java)

    val superOnCreate = xposed.getInvoker(superOnCreateMethod)

    ::googleApiActivityFingerprint.hookMethod {
        before { param ->
            val activity = param.thisObject as Activity
            // Set the style for the Morphe settings to follow the style of the music settings,
            // namely: action bar height, menu item padding and remove horizontal dividers.
            activity.setTheme(ResourceUtils.getStyleIdentifier("@style/Theme.YouTubeMusic"))
            MusicActivityHook.initialize(activity)
            activity.theme.applyStyle(R.style.ListDividerNull, true)
            superOnCreate.invokeSpecial(param.thisObject, *param.args)
            param.result = Unit
        }
    }

    // Remove other methods as they will break as the onCreate method is modified above.
    ::googleApiActivityNOTonCreate.dexMethodList.forEach {
        if (it.returnTypeName == "void" && it.name != "finish") {
            it.hookMethod(XC_MethodReplacement.DO_NOTHING)
        }
    }

    val settingsActivityClass = ::googleApiActivityClass.clazz
    settingsActivityClass.getMethod("finish").hookMethod {
        before {
            if (settingsActivityClass.isInstance(it.thisObject) &&
                MusicActivityHook.handleFinish(it.thisObject as Activity)
            ) it.result = null
        }
    }

    MusicActivityOnCreateFingerprint.hookMethod {
        before {
            // Toolbar buttons need the activity to inflate the app's search button layout.
            Utils.setActivity(it.thisObject as Activity)
            AutoExportSettings.registerIfEnabled()
            MusicActivityHook.onMainActivityCreate()
        }
    }

    ::boldIconsFlagMethod.hookMethod {
        after {
            if (!it.hasThrowable() && it.args.atLast(2) == BOLD_ICONS_FEATURE_FLAG) {
                it.result = MusicActivityHook.useBoldIcons(it.result as Boolean)
            }
        }
    }

    // Sections without titles when the menu icons are off, like the YouTube Music settings.
    SettingsGroupCategory.setHideTitleWithoutIcons(true)

    PreferenceScreen.close()
}

object PreferenceScreen : YouTubePreferenceScreen(rootScreenLayout = "@layout/morphe_preference_with_icon") {
    // The screens of a group are shown in the order they are declared.
    // If no preferences are added to a screen, the screen will not be added to the settings.
    val ADS = adsScreen()
    val FEED = feedScreen()
    val DOWNLOADS = downloadsScreen()
    val PLAYER = rootScreen(
        key = "morphe_player_screen",
        icon = "player",
        group = PLAYBACK
    )
    val AUDIO = rootScreen(
        key = "morphe_audio_screen",
        icon = "audio",
        titleKey = "morphe_video_audio_category_title",
        group = PLAYBACK
    )
    val VIDEO = rootScreen(
        key = "morphe_video_screen",
        icon = "video",
        sorting = Sorting.UNSORTED,
        group = PLAYBACK
    )
    val LYRICS = rootScreen(
        key = "morphe_lyrics_screen",
        icon = "lyrics",
        titleKey = "morphe_settings_music_screen_04_lyrics_title",
        sorting = Sorting.UNSORTED,
        group = PLAYBACK
    )
    val SPONSORBLOCK = sponsorBlockScreen()
    val RETURN_YOUTUBE_DISLIKE = returnYouTubeDislikeScreen()
    val SCROBBLING = rootScreen(
        key = "morphe_scrobbling_screen",
        icon = "scrobbling",
        sorting = Sorting.UNSORTED,
        group = INTEGRATIONS
    )
    val DISCORD_RPC = discordRpcScreen()
    val GENERAL = rootScreen(
        key = "morphe_general_screen",
        icon = "general",
        titleKey = "morphe_general_title",
        group = APP
    )
    val APPEARANCE = appearanceScreen()
    val NAVIGATION = navigationScreen()
    val PRIVACY = privacyScreen()
    val MORPHE_SETTINGS = morpheSettingsScreen()
    val MISC = rootScreen(
        key = "morphe_advanced_screen",
        icon = "advanced",
        group = MISCELLANEOUS
    )

    val MINIPLAYER = Screen(
        key = "morphe_music_miniplayer_screen",
        titleKey = "morphe_miniplayer_screen_title",
        sorting = Sorting.UNSORTED,
        parent = PLAYER
    )
    val TRANSLATION = translationScreen(
        parent = GENERAL,
        titleKey = "morphe_music_lyrics_translation_provider_title"
    )
    val GLASS = glassScreen(parent = APPEARANCE)
    val GLASS_PLACES = glassPlacesCategory(GLASS)
    val GLASS_NAVIGATION_BAR = glassPlaceScreen(
        key = "morphe_glass_navigation_bar_screen",
        places = GLASS_PLACES,
        titleKey = "morphe_navigation_bar_screen_title"
    )
    val GLASS_MINIPLAYER = glassPlaceScreen(
        key = "morphe_glass_miniplayer_screen",
        places = GLASS_PLACES,
        titleKey = "morphe_miniplayer_screen_title"
    )
    val GLASS_MENUS = glassPlaceScreen(
        key = "morphe_glass_menus_screen",
        places = GLASS_PLACES
    )

    val PLAYER_BUTTONS = PLAYER.Category(
        key = "morphe_music_player_buttons_category",
        titleKey = "morphe_buttons_category_title"
    )
    val PLAYER_PLAYBACK = PLAYER.Category(
        key = "morphe_music_player_playback_category",
        titleKey = "morphe_settings_group_playback_title"
    )

    val VIDEO_QUALITY = videoQualityCategory(VIDEO)
    val VIDEO_PICTURE = videoPictureCategory(VIDEO)

    override fun commit(preference: BasePreference) {
        preferences += preference
    }
}
