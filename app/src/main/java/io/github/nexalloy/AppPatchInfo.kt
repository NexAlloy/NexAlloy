package io.github.nexalloy

import io.github.nexalloy.hoodles.morphe.alltrails.AllTrailsPatches
import io.github.nexalloy.hoodles.morphe.protonvpn.ProtonVpnPatches
import io.github.nexalloy.v4n1x.morphe.soundcloud.SoundCloudPatches
import io.github.nexalloy.morphe.google.GoogleDiscoverPatches
import io.github.nexalloy.morphe.music.YTMusicPatches
import io.github.nexalloy.morphe.reddit.RedditPatches
import io.github.nexalloy.morphe.newx.NewXPatches
import io.github.nexalloy.morphe.twitter.TwitterExtraPatches
import io.github.nexalloy.morphe.youtube.YouTubePatches
import io.github.nexalloy.revanced.googlephotos.GooglePhotosPatches
import io.github.nexalloy.revanced.instagram.InstagramPatches
import io.github.nexalloy.revanced.threads.ThreadsPatches
import io.github.nexalloy.revanced.facebook.FacebookPatches
import io.github.nexalloy.revanced.messenger.MESSENGER_PACKAGE_NAME
import io.github.nexalloy.revanced.messenger.MessengerPatches
import io.github.nexalloy.revanced.photomath.PhotomathPatches
import io.github.nexalloy.revanced.strava.StravaPatches
import io.github.nexalloy.revanced.zalo.ZaloPatches 
import io.github.nexalloy.mrxsin.gmail.GMAIL_PACKAGE_NAME
import io.github.nexalloy.mrxsin.gmail.GmailPatches
import io.github.nexalloy.morphe.tiktok.TIKTOK_ASIA_PACKAGE_NAME
import io.github.nexalloy.morphe.tiktok.TIKTOK_PACKAGE_NAME
import io.github.nexalloy.morphe.tiktok.TikTokPatches
import io.github.nexalloy.v4n1x.morphe.soundcloud.shared.Constants.PACKAGE_NAME as SOUNDCLOUD_PACKAGE_NAME

internal const val YOUTUBE_PACKAGE_NAME = "com.google.android.youtube"

// Latest experimental Morphe targets and the newest X version this fork passes on.
private const val YOUTUBE_SUPPORTED_VERSION = "21.49.127-SECONDARY"
private const val YOUTUBE_MUSIC_SUPPORTED_VERSION = "9.49.53"
private const val REDDIT_SUPPORTED_VERSION = "2026.50.0"
private const val X_SUPPORTED_VERSION = "12.51.0-prod.01"

enum class DexSource { APK_PATH, APK_WITH_SPLITS, CLASS_LOADER }

class AppPatchInfo(
    val appName: String,
    val packageName: String,
    val patches: Array<Patch>,
    val dexSource: DexSource = DexSource.APK_PATH,
    val supportedVersion: String? = null,
)

// Explicit types: PatchExecutor reads dexSourceByPackage, and patch bodies (e.g. `fieldList`)
// depend on PatchExecutor, so inferring these would form a cycle.
val appPatchConfigurations: List<AppPatchInfo> = listOf(
    AppPatchInfo("Proton VPN", "ch.protonvpn.android", ProtonVpnPatches),
    AppPatchInfo("Zalo", "com.zing.zalo", ZaloPatches),
    AppPatchInfo("YouTube", YOUTUBE_PACKAGE_NAME, YouTubePatches, supportedVersion = YOUTUBE_SUPPORTED_VERSION),
    AppPatchInfo("YT Music", "com.google.android.apps.youtube.music", YTMusicPatches, supportedVersion = YOUTUBE_MUSIC_SUPPORTED_VERSION),
    AppPatchInfo("Reddit", "com.reddit.frontpage", RedditPatches, supportedVersion = REDDIT_SUPPORTED_VERSION),
    AppPatchInfo("Google Photos", "com.google.android.apps.photos", GooglePhotosPatches),
    AppPatchInfo("Photomath", "com.microblink.photomath", PhotomathPatches),
    AppPatchInfo("Instagram", "com.instagram.android", InstagramPatches),
    AppPatchInfo("Threads", "com.instagram.barcelona", ThreadsPatches),
    AppPatchInfo("Strava", "com.strava", StravaPatches),
    AppPatchInfo("AllTrails", "com.alltrails.alltrails", AllTrailsPatches),
    AppPatchInfo("SoundCloud", SOUNDCLOUD_PACKAGE_NAME, SoundCloudPatches),
    AppPatchInfo("Facebook", "com.facebook.katana", FacebookPatches, DexSource.CLASS_LOADER),
    AppPatchInfo("Messenger", MESSENGER_PACKAGE_NAME, MessengerPatches),
    AppPatchInfo("Google (Discover)", "com.google.android.googlequicksearchbox", GoogleDiscoverPatches),
    AppPatchInfo("X", "com.twitter.android", NewXPatches + TwitterExtraPatches, supportedVersion = X_SUPPORTED_VERSION),
    AppPatchInfo("Gmail", GMAIL_PACKAGE_NAME, GmailPatches),
    AppPatchInfo("TikTok", TIKTOK_PACKAGE_NAME, TikTokPatches, DexSource.APK_WITH_SPLITS),
    AppPatchInfo("TikTok (Asia)", TIKTOK_ASIA_PACKAGE_NAME, TikTokPatches, DexSource.APK_WITH_SPLITS),
)

internal val appPatchesByPackage: Map<String, AppPatchInfo> = appPatchConfigurations.associateBy { it.packageName }
val dexSourceByPackage: Map<String, DexSource> = appPatchConfigurations.associate { it.packageName to it.dexSource }
