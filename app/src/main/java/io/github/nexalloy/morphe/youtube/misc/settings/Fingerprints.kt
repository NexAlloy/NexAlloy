package io.github.nexalloy.morphe.youtube.misc.settings

import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.ResourceType
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findClassDirect
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.findMethodListDirect
import io.github.nexalloy.morphe.literal
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.resourceLiteral
import org.luckypray.dexkit.query.enums.StringMatchType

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

/** Value of 'android.R.id.title'. A public id of the framework never changes. */
private const val ANDROID_TITLE_ID = 0x1020016L

internal const val SETTINGS_SECTION_HEADER_CATEGORY_CLASS =
    "com.google.android.apps.youtube.app.settings.SettingsSectionHeaderCategory"

internal const val YOUTUBE_TEXT_VIEW_CLASS = "Lcom/google/android/libraries/youtube/common/ui/YouTubeTextView;"

internal object SetThemeFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "L",
    parameters = listOf(),
    filters = listOf(
        resourceLiteral(ResourceType.STRING, "app_theme_appearance_dark"),
    )
)

/**
 * Lays out the snackbars and the other bottom messages, then keeps the top of the shown one.
 */
internal object BottomUiContainerOnLayoutFingerprint : Fingerprint(
    definingClass = "Lcom/google/android/apps/youtube/app/common/ui/bottomui/BottomUiContainer;",
    name = "onLayout",
    filters = listOf(
        methodCall(smali = "Landroid/widget/FrameLayout;->onLayout(ZIIII)V"),
        fieldAccess(definingClass = "this", opcode = Opcode.IGET_OBJECT, type = "Landroid/view/View;"),
        methodCall(smali = "Landroid/view/View;->getTop()I"),
        fieldAccess(definingClass = "this", opcode = Opcode.IPUT, type = "I")
    )
)

internal val bottomMessageView = findFieldDirect {
    BottomUiContainerOnLayoutFingerprint.instructionMatches[1].instruction.fieldRef!!
}

internal val bottomMessageTop = findFieldDirect {
    BottomUiContainerOnLayoutFingerprint.instructionMatches[3].instruction.fieldRef!!
}

/**
 * Sets the bottom margin of the container of the snackbars and the other bottom messages.
 */
internal object BottomUiContainerMarginFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("I"),
    filters = listOf(
        fieldAccess(
            definingClass = "this",
            opcode = Opcode.IGET_OBJECT,
            type = "Lcom/google/android/apps/youtube/app/common/ui/bottomui/BottomUiContainer;"
        ),
        methodCall(
            definingClass = "Lcom/google/android/apps/youtube/app/common/ui/bottomui/BottomUiContainer;",
            name = "getLayoutParams"
        ),
        fieldAccess(smali = "Landroid/view/ViewGroup\$MarginLayoutParams;->bottomMargin:I")
    )
)

internal val bottomUiContainerField = findFieldDirect {
    BottomUiContainerMarginFingerprint.instructionMatches.first().instruction.fieldRef!!
}

/**
 * Binds a section title of the settings and shows it in the font the app chooses.
 * Found in 21.45 and later.
 */
@RequireAppVersion(minVersion = "21.45.000")
internal object SettingsSectionHeaderCategoryBindFingerprint : Fingerprint(
    definingClass = "L${SETTINGS_SECTION_HEADER_CATEGORY_CLASS.replace('.', '/')};",
    returnType = "V",
    parameters = listOf("L"),
    filters = listOf(
        literal(ANDROID_TITLE_ID),
        // Sets the font, or is null if the app does not use its own font.
        fieldAccess(definingClass = "this", opcode = Opcode.IGET_OBJECT),
        // Style of the section titles.
        fieldAccess(definingClass = "this", opcode = Opcode.SGET_OBJECT),
        methodCall(
            returnType = "V",
            parameters = listOf(
                "L", "Landroid/content/Context;",
                YOUTUBE_TEXT_VIEW_CLASS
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
