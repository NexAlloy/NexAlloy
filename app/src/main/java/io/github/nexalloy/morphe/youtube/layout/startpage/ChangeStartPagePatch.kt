package io.github.nexalloy.morphe.youtube.layout.startpage

import android.content.Intent
import app.morphe.extension.shared.settings.preference.SortedListPreference
import app.morphe.extension.youtube.patches.ChangeStartPagePatch
import app.morphe.extension.youtube.patches.ClassicSubscriptionsLayoutPatch.HOME_BROWSE_ID
import io.github.nexalloy.invokeOriginalMethod
import io.github.nexalloy.morphe.shared.misc.settings.preference.ListPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.noTitleUnsortedPreferenceCategory
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_17_or_greater
import io.github.nexalloy.morphe.youtube.misc.settings.PreferenceScreen
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook

val changeStartPagePatch = patch(
    name = "Change start page",
    description = "Adds an option to set which page the app opens in instead of the homepage.",
) {
    dependsOn(VersionCheck)

    PreferenceScreen.NAVIGATION.addPreferences(
        noTitleUnsortedPreferenceCategory(
            ListPreference(
                key = "morphe_change_start_page",
                tag = SortedListPreference::class.java
            )
        )
    )

    // Hook browseId.
    BrowseIdFingerprint.hookMethod(scopedHook(::browserIdProtoBuilder.member) {
        before {
            it.args[0] = ChangeStartPagePatch.overrideBrowseId(it.args[0] as String)
        }
    })

    // There is no browserId assigned to Shorts and Search.
    // Just hook the Intent action.
    IntentActionFingerprint.hookMethod {
        before {
            ChangeStartPagePatch.overrideIntentAction(it.args[0] as Intent)
        }
    }

    // Without a guide in the cache, the top bar and the navigation bar wait for a milestone
    // that is reached when the homepage is shown.
    GuideRequestFingerprint.hookMethod(scopedHook(::guideMilestoneMethod.method) {
        after {
            if (it.args[0] == 1074004527 || it.args[0] == 268698159) {
                it.result = ChangeStartPagePatch.overrideGuideMilestone(it.result as Int)
            }
        }
    })

    // If the start page opens before the navigation buttons are loaded, its button gets the index of Home.
    if (is_21_17_or_greater) {
        val correlations = ::navigationTabCorrelations.field
        val browseId = ::navigationTabBrowseId.field
        val index = ::navigationTabIndex.field
        NavigationTabIndexesFingerprint.hookMethod {
            after { param ->
                if (param.hasThrowable()) return@after
                val tabs = correlations.get(param.thisObject) as List<*>
                if (tabs.count { index.getInt(it) == 0 } < 2) return@after

                // Morphe removes the reused index before Home is inserted. At method exit we
                // have the completed list, so keep Home out of the map passed to the extension.
                val reused = tabs.associateTo(mutableMapOf()) { browseId.get(it) as String to index.getInt(it) }
                if (reused.remove(HOME_BROWSE_ID) != 0) return@after
                ChangeStartPagePatch.removeHomeIndex(reused)
                reused[HOME_BROWSE_ID] = 0
                val retained = tabs.filter { browseId.get(it) in reused }
                if (retained.size == tabs.size) return@after

                // Reuse the remaining assignments and let YouTube choose a free index,
                // respecting the current tab and the version-specific reserved indexes.
                correlations.set(param.thisObject, retained)
                try {
                    param.invokeOriginalMethod()
                } catch (e: Throwable) {
                    correlations.set(param.thisObject, tabs)
                    throw e
                }
            }
        }
    }
}
