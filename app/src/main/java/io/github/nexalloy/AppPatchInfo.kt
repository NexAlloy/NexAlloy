package io.github.nexalloy

import io.github.nexalloy.hoodles.morphe.alltrails.AllTrailsPatches
import io.github.nexalloy.morphe.music.YTMusicPatches
import io.github.nexalloy.morphe.reddit.RedditPatches
import io.github.nexalloy.morphe.newx.NewXPatches
import io.github.nexalloy.morphe.youtube.YouTubePatches
import io.github.nexalloy.revanced.googlephotos.GooglePhotosPatches
import io.github.nexalloy.revanced.meta.MetaPatches
import io.github.nexalloy.revanced.photomath.PhotomathPatches
import io.github.nexalloy.revanced.strava.StravaPatches

internal const val YOUTUBE_PACKAGE_NAME = "com.google.android.youtube"

// Latest experimental Morphe targets and the latest supported Piko NewX target.
private const val YOUTUBE_SUPPORTED_VERSION = "21.49.127-SECONDARY"
private const val YOUTUBE_MUSIC_SUPPORTED_VERSION = "9.49.53"
private const val REDDIT_SUPPORTED_VERSION = "2026.50.0"
private const val X_SUPPORTED_VERSION = "12.48.1-prod.01"

class AppPatchInfo(
    val appName: String,
    val packageName: String,
    val patches: Array<Patch>,
    val supportedVersion: String? = null,
)

val appPatchConfigurations = listOf(
    AppPatchInfo("YouTube", YOUTUBE_PACKAGE_NAME, YouTubePatches, YOUTUBE_SUPPORTED_VERSION),
    AppPatchInfo("YT Music", "com.google.android.apps.youtube.music", YTMusicPatches, YOUTUBE_MUSIC_SUPPORTED_VERSION),
    AppPatchInfo("Reddit", "com.reddit.frontpage", RedditPatches, REDDIT_SUPPORTED_VERSION),
    AppPatchInfo("Google Photos", "com.google.android.apps.photos", GooglePhotosPatches),
    AppPatchInfo("Photomath", "com.microblink.photomath", PhotomathPatches),
    AppPatchInfo("Instagram", "com.instagram.android", MetaPatches),
    AppPatchInfo("Threads", "com.instagram.barcelona", MetaPatches),
    AppPatchInfo("Strava", "com.strava", StravaPatches),
    AppPatchInfo("AllTrails", "com.alltrails.alltrails", AllTrailsPatches),
    AppPatchInfo("X", "com.twitter.android", NewXPatches, X_SUPPORTED_VERSION),
)

internal val appPatchesByPackage = appPatchConfigurations.associateBy { it.packageName }
