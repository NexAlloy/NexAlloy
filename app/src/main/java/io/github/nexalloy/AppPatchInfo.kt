package io.github.nexalloy

import android.content.Context
import io.github.nexalloy.hoodles.morphe.alltrails.AllTrailsPatches
import io.github.nexalloy.morphe.music.YTMusicPatches
import io.github.nexalloy.morphe.newx.NewXPatches
import io.github.nexalloy.morphe.reddit.RedditPatches
import io.github.nexalloy.morphe.youtube.YouTubePatches
import io.github.nexalloy.revanced.googlephotos.GooglePhotosPatches
import io.github.nexalloy.revanced.meta.MetaPatches
import io.github.nexalloy.revanced.photomath.PhotomathPatches
import io.github.nexalloy.revanced.strava.StravaPatches

internal const val YOUTUBE_PACKAGE_NAME = "com.google.android.youtube"

class RecommendedVersions(val stable: String, val experimental: String? = null) {
    fun format(context: Context): String {
        if (experimental == null) return stable
        return context.getString(R.string.recommended_version_pair, stable, experimental)
    }
}

// Latest non-experimental and experimental targets from each Morphe app's shared/Constants.kt.
private val youtubeVersions = RecommendedVersions(stable = "21.40.166", experimental = "21.51.370")
private val musicVersions = RecommendedVersions(stable = "9.40.51", experimental = "9.51.51")
private val redditVersions = RecommendedVersions(stable = "2026.40.0", experimental = "2026.52.0")

// Latest stable and experimental targets from Piko NewX.
private val xVersions = RecommendedVersions(stable = "12.54.3-prod.01", experimental = "12.57.0-alpha.02")

class AppPatchInfo(
    val appName: String,
    val packageName: String,
    val patches: Array<Patch>,
    val supportedVersion: RecommendedVersions? = null,
)

val appPatchConfigurations = listOf(
    AppPatchInfo("YouTube", YOUTUBE_PACKAGE_NAME, YouTubePatches, youtubeVersions),
    AppPatchInfo("YT Music", "com.google.android.apps.youtube.music", YTMusicPatches, musicVersions),
    AppPatchInfo("Reddit", "com.reddit.frontpage", RedditPatches, redditVersions),
    AppPatchInfo("Google Photos", "com.google.android.apps.photos", GooglePhotosPatches),
    AppPatchInfo("Photomath", "com.microblink.photomath", PhotomathPatches),
    AppPatchInfo("Instagram", "com.instagram.android", MetaPatches),
    AppPatchInfo("Threads", "com.instagram.barcelona", MetaPatches),
    AppPatchInfo("Strava", "com.strava", StravaPatches),
    AppPatchInfo("AllTrails", "com.alltrails.alltrails", AllTrailsPatches),
    AppPatchInfo("X", "com.twitter.android", NewXPatches, xVersions),
)

internal val appPatchesByPackage = appPatchConfigurations.associateBy { it.packageName }
