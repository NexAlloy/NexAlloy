package io.github.nexalloy

import io.github.nexalloy.activity.buildSettingsSections
import io.github.nexalloy.activity.countActivePatches
import io.github.nexalloy.activity.defaultSettingsState
import io.github.nexalloy.activity.userPatches
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SettingsSchemaTest {
    @Test
    fun everyUserPatchInEveryAppIsCoveredBySections() {
        for (app in appPatchConfigurations) {
            val covered = buildSettingsSections(app)
                .flatMap { it.items }
                .map { it.key }
                .toSet()
            for (patch in app.userPatches()) {
                assertTrue(
                    patch.name in covered,
                    "${app.appName} patch '${patch.name}' is missing from settings schema"
                )
            }
        }
    }

    @Test
    fun activePatchCountMatchesEnabledUserPatches() {
        val reddit = appPatchConfigurations.single { it.packageName == "com.reddit.frontpage" }
        val defaults = defaultSettingsState(reddit)
        val expected = reddit.userPatches().count { it.use }
        assertEquals(expected, countActivePatches(reddit, defaults))
        val allOff = defaults.copy(booleans = defaults.booleans.mapValues { false })
        assertEquals(0, countActivePatches(reddit, allOff))
    }
}
