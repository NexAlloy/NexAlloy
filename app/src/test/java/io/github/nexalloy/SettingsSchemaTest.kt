package io.github.nexalloy

import android.content.SharedPreferences
import io.github.nexalloy.activity.buildSettingsSections
import io.github.nexalloy.activity.countActivePatches
import io.github.nexalloy.activity.defaultSettingsState
import io.github.nexalloy.activity.readSettingsState
import io.github.nexalloy.activity.userPatches
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.lang.reflect.Proxy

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

    @Test
    fun legacyPatchToggleIsPreservedUntilNewKeyIsSet() {
        val xApp = appPatchConfigurations.single { it.packageName == "com.twitter.android" }
        val legacyPrefs = fakeSharedPreferences(
            mapOf(
                "Remove ads" to false,
                "No shortened URL" to false,
                "Remove premium upsell" to false,
            )
        )
        val migrated = readSettingsState(xApp, legacyPrefs)
        assertFalse(migrated.bool("NewX: Remove ads", true))
        assertFalse(migrated.bool("NewX: Open canonical URLs", true))
        assertFalse(migrated.bool("NewX: Hide premium upsell", true))

        val explicitOverridePrefs = fakeSharedPreferences(
            mapOf(
                "Remove ads" to false,
                "NewX: Remove ads" to true,
            )
        )
        val overridden = readSettingsState(xApp, explicitOverridePrefs)
        assertTrue(overridden.bool("NewX: Remove ads", false))
    }

    private fun fakeSharedPreferences(values: Map<String, Boolean>): SharedPreferences =
        Proxy.newProxyInstance(
            SharedPreferences::class.java.classLoader,
            arrayOf(SharedPreferences::class.java),
        ) { _, method, args ->
            when (method.name) {
                "contains" -> values.containsKey(args[0] as String)
                "getBoolean" -> values[args[0] as String] ?: (args[1] as Boolean)
                else -> throw UnsupportedOperationException(method.name)
            }
        } as SharedPreferences
}
