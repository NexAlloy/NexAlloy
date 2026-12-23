package io.github.nexalloy.morphe.youtube.layout.startpage

import android.content.Intent
import app.morphe.extension.shared.settings.preference.SortedListPreference
import app.morphe.extension.youtube.patches.ChangeStartPagePatch
import io.github.nexalloy.hookMethod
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

    // If the start page opens before the navigation buttons are loaded, its button gets the index of Home.
    // Only install the collection hook when a browse ID actually changes.
    val fixIndexes = if (is_21_17_or_greater) {
        val indexes = NavigationTabIndexesFingerprint.method
        val count = ::navigationTabCountMethod.method
        lazy {
            indexes.hookMethod(scopedHook(
                LinkedHashMap::class.java.getConstructor() to {
                    after { outerParam.setObjectExtra("tabIndexes", it.thisObject) }
                },
                count to {
                    before {
                        @Suppress("UNCHECKED_CAST")
                        val tabs = outerParam.getObjectExtra("tabIndexes") as? Map<String, Int> ?: return@before
                        outerParam.setObjectExtra("tabIndexes", null)
                        // Home was inserted last. Drop the earlier zero before the first index lookup.
                        if (tabs.values.count { it == 0 } > 1) ChangeStartPagePatch.removeHomeIndex(tabs)
                    }
                }
            ))
        }
    } else null

    // Hook browseId.
    BrowseIdFingerprint.hookMethod(scopedHook(::browserIdProtoBuilder.member) {
        before {
            val original = it.args[0] as String
            val updated = ChangeStartPagePatch.overrideBrowseId(original)
            if (updated != original) fixIndexes?.value
            it.args[0] = updated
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
}
