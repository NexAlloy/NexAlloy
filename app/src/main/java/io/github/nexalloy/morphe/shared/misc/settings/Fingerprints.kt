package io.github.nexalloy.morphe.shared.misc.settings

import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.findClassDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.methodCall

private const val PREFERENCE_CLASS = "Landroidx/preference/Preference;"
private const val PREFERENCE_GROUP_CLASS = "Landroidx/preference/PreferenceGroup;"
private const val PREFERENCE_SCREEN = "Landroidx/preference/PreferenceScreen;"

internal val PreferenceFragmentCompatClass = findClassDirect {
    findClass {
        matcher {
            usingStrings(
                "Could not create RecyclerView",
                "Content has view with id attribute 'android.R.id.list_container' that is not a ViewGroup class",
                "androidx.preference.PreferenceFragmentCompat.PREFERENCE_ROOT"
            )
        }
    }.single()
}

// NexAlloy: YouTube inlines XML inflation, but both apps read and replace the preference screen.
internal object AddPreferencesFromResourceFingerprint : Fingerprint(
    definingClass = { PreferenceFragmentCompatClass().descriptor },
    returnType = "V",
    parameters = listOf("I"),
    filters = listOf(
        methodCall(definingClass = "this", parameters = emptyList(), returnType = PREFERENCE_SCREEN),
        methodCall(definingClass = "this", parameters = listOf(PREFERENCE_SCREEN), returnType = "V")
    )
)

internal val getPreferenceScreenMethod = findMethodDirect {
    AddPreferencesFromResourceFingerprint.instructionMatches.first().instruction.methodRef!!
}

/**
 * Preference.setTitle(CharSequence). setSummary shares the parameter type but is not final.
 */
internal object PreferenceSetTitleFingerprint : Fingerprint(
    definingClass = PREFERENCE_CLASS,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    parameters = listOf("Ljava/lang/CharSequence;"),
    returnType = "V",
)

/**
 * PreferenceGroup.findPreference(CharSequence). The only method with this signature.
 */
internal object PreferenceGroupFindPreferenceFingerprint : Fingerprint(
    definingClass = PREFERENCE_GROUP_CLASS,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    parameters = listOf("Ljava/lang/CharSequence;"),
    returnType = PREFERENCE_CLASS
)
