package io.github.nexalloy

import android.content.Context
import io.github.nexalloy.hoodles.morphe.alltrails.AllTrailsPatches
import io.github.nexalloy.hoodles.morphe.protonvpn.ProtonVpnPatches
import io.github.nexalloy.v4n1x.morphe.soundcloud.SoundCloudPatches
import io.github.nexalloy.morphe.google.GoogleDiscoverPatches
import io.github.nexalloy.morphe.music.YTMusicPatches
import io.github.nexalloy.morphe.newx.NewXPatches
import io.github.nexalloy.morphe.reddit.RedditPatches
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

class RecommendedVersions(val stable: String, val experimental: String? = null) {
    fun format(context: Context): String {
        if (experimental == null) return stable
        return context.getString(R.string.recommended_version_pair, stable, experimental)
    }
}

// Latest non-experimental and experimental targets from each Morphe app's shared/Constants.kt.
private val youtubeVersions = RecommendedVersions(stable = "21.35.448", experimental = "21.50.523")
private val musicVersions = RecommendedVersions(stable = "9.35.54", experimental = "9.50.51")
private val redditVersions = RecommendedVersions(stable = "2026.40.0", experimental = "2026.50.0")

// Newest X version this fork passes on.
private val xVersions = RecommendedVersions(stable = "12.51.0-prod.01")

enum class DexSource { APK_PATH, APK_WITH_SPLITS, CLASS_LOADER }

class AppPatchInfo(
    val appName: String,
    val packageName: String,
    val patches: Array<Patch>,
    val dexSource: DexSource = DexSource.APK_PATH,
    val supportedVersion: RecommendedVersions? = null,
)

// Explicit types: PatchExecutor reads dexSourceByPackage, and patch bodies (e.g. `fieldList`)
// depend on PatchExecutor, so inferring these would form a cycle.
val appPatchConfigurations: List<AppPatchInfo> = listOf(
    AppPatchInfo("Proton VPN", "ch.protonvpn.android", ProtonVpnPatches),
    AppPatchInfo("Zalo", "com.zing.zalo", ZaloPatches),
    AppPatchInfo("YouTube", YOUTUBE_PACKAGE_NAME, YouTubePatches, supportedVersion = youtubeVersions),
    AppPatchInfo("YT Music", "com.google.android.apps.youtube.music", YTMusicPatches, supportedVersion = musicVersions),
    AppPatchInfo("Reddit", "com.reddit.frontpage", RedditPatches, supportedVersion = redditVersions),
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
    AppPatchInfo("X", "com.twitter.android", NewXPatches + TwitterExtraPatches, supportedVersion = xVersions),
    AppPatchInfo("Gmail", GMAIL_PACKAGE_NAME, GmailPatches),
    AppPatchInfo("TikTok", TIKTOK_PACKAGE_NAME, TikTokPatches, DexSource.APK_WITH_SPLITS),
    AppPatchInfo("TikTok (Asia)", TIKTOK_ASIA_PACKAGE_NAME, TikTokPatches, DexSource.APK_WITH_SPLITS),
)

internal val appPatchesByPackage: Map<String, AppPatchInfo> = appPatchConfigurations.associateBy { it.packageName }
val dexSourceByPackage: Map<String, DexSource> = appPatchConfigurations.associate { it.packageName to it.dexSource }
