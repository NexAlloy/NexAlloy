package io.github.nexalloy.morphe.youtube.misc.settings

import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findClassDirect
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.findMethodListDirect
import io.github.nexalloy.morphe.literal
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.resourceMappings
import io.github.nexalloy.morphe.string
import java.lang.reflect.Modifier
import org.luckypray.dexkit.query.enums.StringMatchType

val PreferenceFragmentCompatClass = findClassDirect {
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

val PreferenceFragmentCompat_addPreferencesFromResource = findMethodDirect {
    PreferenceFragmentCompatClass().let { preferenceFragmentCompat ->
        preferenceFragmentCompat.findMethod {
            matcher {
                returnType = "void"
                paramTypes("int")
            }
        }.singleOrNull() ?: preferenceFragmentCompat.findMethod {
            matcher {
                name = "addPreferencesFromResource"
            }
        }.single()
    }
}

val licenseActivityClass = findClassDirect {
    findClass {
        matcher {
            className(".LicenseActivity", StringMatchType.EndsWith)
        }
    }.single()
}

val licenseActivitySuperOnCreate = findMethodDirect {
    licenseActivityClass().superClass!!.findMethod { matcher { name = "onCreate" } }.single()
}

val licenseActivityOnCreateFingerprint = findMethodDirect {
    licenseActivityClass().findMethod { matcher { name = "onCreate" } }.single()
}

val licenseActivityNOTonCreate = findMethodListDirect {
    licenseActivityClass().methods.filter { it.name != "onCreate" && it.isMethod }
}

val appearanceStringId get() = resourceMappings["string", "app_theme_appearance_dark"]

val setThemeFingerprint = findMethodDirect {
    findMethod {
        matcher {
            modifiers = Modifier.PUBLIC or Modifier.FINAL
            paramCount = 0
            addUsingNumber(appearanceStringId)
        }
    }.single { it.returnTypeName != "void" }
}

internal object BottomUiContainerOnLayoutFingerprint : Fingerprint(
    definingClass = "Lcom/google/android/apps/youtube/app/common/ui/bottomui/BottomUiContainer;",
    name = "onLayout",
    filters = listOf(
        methodCall(smali = "Landroid/widget/FrameLayout;->onLayout(ZIIII)V")
    )
)

/**
 * Binds a section title of the settings and shows it in the font the app chooses.
 * Found in 21.45 and later.
 */
@RequireAppVersion(minVersion = "21.45.000")
internal object SettingsSectionHeaderCategoryBindFingerprint : Fingerprint(
    definingClass = "Lcom/google/android/apps/youtube/app/settings/SettingsSectionHeaderCategory;",
    returnType = "V",
    parameters = listOf("L"),
    filters = listOf(
        literal(0x1020016L), // android.R.id.title.
        // Sets the font, or is null if the app does not use its own font.
        fieldAccess(definingClass = "this", opcode = Opcode.IGET_OBJECT),
        // Style of the section titles.
        fieldAccess(definingClass = "this", opcode = Opcode.SGET_OBJECT),
        methodCall(
            returnType = "V",
            parameters = listOf(
                "L", "Landroid/content/Context;",
                "Lcom/google/android/libraries/youtube/common/ui/YouTubeTextView;"
            )
        )
    )
)

@get:RequireAppVersion(minVersion = "21.45.000")
internal val settingsSectionHeaderFontField = findFieldDirect {
    SettingsSectionHeaderCategoryBindFingerprint.instructionMatches[1].instruction.fieldRef!!
}

@get:RequireAppVersion(minVersion = "21.45.000")
internal val settingsSectionHeaderStyleField = findFieldDirect {
    SettingsSectionHeaderCategoryBindFingerprint.instructionMatches[2].instruction.fieldRef!!
}

@get:RequireAppVersion(minVersion = "21.45.000")
internal val settingsSectionHeaderSetFontMethod = findMethodDirect {
    SettingsSectionHeaderCategoryBindFingerprint.instructionMatches[3].instruction.methodRef!!
}
