package io.github.nexalloy.morphe.newx.settings

import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.ResourceType
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.resourceLiteral

private const val HOST = "Lcom/x/perfdiagnostics/ui/PerfDiagnosticsActivity;"
private const val BUNDLE = "Landroid/os/Bundle;"
private const val TEXT = "Lcom/x/models/"
private const val FUNCTION = "Lkotlin/jvm/functions/Function0;"
private const val LIST = "Ljava/util/List;"
private const val OBJECT = "Ljava/lang/Object;"
private const val ICON = "Lcom/x/icons/"
private const val STRING = "Ljava/lang/String;"
private const val COMPOSER = "Landroidx/compose/runtime/Composer;"
private const val MODIFIER = "Landroidx/compose/ui/Modifier;"
private const val DRAWER = "Lcom/x/main/drawer/"

private object PikoHostOnCreateFingerprint : Fingerprint(
    definingClass = HOST,
    name = "onCreate",
    parameters = listOf(BUNDLE),
    returnType = "V",
    filters = listOf(methodCall(opcode = Opcode.INVOKE_SUPER, name = "onCreate", parameters = listOf(BUNDLE))),
)

internal val PikoHostOnCreate = findMethodDirect { PikoHostOnCreateFingerprint.match().method }

// The root settings list contains the stock Additional resources row alongside the new Piko row.
internal object SettingsMenu : Fingerprint(
    definingClass = "Lcom/x/settings/",
    parameters = emptyList(),
    returnType = LIST,
    filters = listOf(
        resourceLiteral(ResourceType.STRING, "settings_root_account_title"),
        methodCall(definingClass = TEXT, name = "<init>", parameters = listOf("I")),
        resourceLiteral(ResourceType.STRING, "settings_root_security_title"),
        resourceLiteral(ResourceType.STRING, "settings_additional_resources_item_title"),
    ),
)

private val SETTINGS_ITEM_PARAMETERS =
    listOf(TEXT, TEXT, ICON, TEXT, "Z", FUNCTION, "Lcom/x/settings/common/", "Lcom/x/settings/common/")

private object SettingsItemFingerprint : Fingerprint(
    definingClass = "Lcom/x/settings/common/",
    name = "<init>",
    parameters = SETTINGS_ITEM_PARAMETERS,
)

private object LoadingSettingsItemFingerprint : Fingerprint(
    definingClass = "Lcom/x/settings/common/",
    name = "<init>",
    parameters = SETTINGS_ITEM_PARAMETERS + "Z",
)

internal val SettingsItemConstructor = findMethodDirect {
    (LoadingSettingsItemFingerprint.matchOrNull() ?: SettingsItemFingerprint.match()).method
}

internal object SettingsSectionConstructor : Fingerprint(
    definingClass = "Lcom/x/settings/common/",
    name = "<init>",
    parameters = listOf(TEXT, TEXT, LIST),
)

internal val SettingsSectionRows = findFieldDirect {
    SettingsSectionConstructor().declaredClass!!.fields.single { it.type?.descriptor == LIST }
}

internal val SettingsTitleConstructor = findMethodDirect {
    SettingsMenu.instructionMatches[1].instruction.methodRef!!
}

internal val SettingsIconConstructor = findMethodDirect {
    SettingsItemConstructor().paramTypes[2].methods.single {
        it.name == "<init>" && it.paramTypeNames == listOf("int")
    }
}

internal object SettingsIntentConstructor : Fingerprint(
    definingClass = "Lcom/x/settings/common/",
    name = "<init>",
    parameters = listOf("Landroid/content/Intent;"),
)

internal object DrawerMenuRow : Fingerprint(
    definingClass = DRAWER,
    returnType = "V",
    parameters = listOf(STRING, ICON, FUNCTION, DRAWER, MODIFIER, "Z", "Landroidx/compose/runtime/internal/", "Landroidx/compose/runtime/internal/", COMPOSER, "I", "I"),
)

internal object DrawerFooterRow : Fingerprint(
    definingClass = DRAWER,
    returnType = "V",
    parameters = listOf(ICON, DRAWER, FUNCTION, STRING, MODIFIER, COMPOSER, "I"),
)

internal object DrawerMenu : Fingerprint(
    classFingerprint = DrawerMenuRow,
    isStatic = true,
    returnType = "V",
    // NexAlloy: X 12.50 adds a boolean before the callbacks in the drawer menu.
    custom = { paramCount(min = 13) },
    filters = listOf(methodCall(reference = { DrawerMenuRow() })),
)

internal object DrawerFooter : Fingerprint(
    definingClass = DRAWER,
    name = "invoke",
    parameters = listOf(OBJECT, OBJECT),
    returnType = OBJECT,
    filters = listOf(methodCall(reference = { DrawerFooterRow() })),
)

private val SettingsIconInitializer = Fingerprint(
    definingClass = ICON,
    name = "<clinit>",
    filters = listOf(
        resourceLiteral(ResourceType.DRAWABLE, "ic_vector_settings_stroke"),
        fieldAccess(opcode = Opcode.SPUT_OBJECT, type = ICON, location = MatchAfterWithin(4)),
    ),
)

internal val NativeSettingsIcon = findFieldDirect {
    SettingsIconInitializer.instructionMatches[1].instruction.fieldRef!!
}

private val ProfileIconInitializer = Fingerprint(
    definingClass = ICON,
    name = "<clinit>",
    filters = listOf(
        resourceLiteral(ResourceType.DRAWABLE, "ic_vector_person_stroke"),
        fieldAccess(opcode = Opcode.SPUT_OBJECT, type = ICON, location = MatchAfterWithin(4)),
    ),
)

internal val NativeProfileIcon = findFieldDirect {
    ProfileIconInitializer.instructionMatches[1].instruction.fieldRef!!
}
