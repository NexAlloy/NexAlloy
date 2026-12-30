package io.github.nexalloy.morphe.newx.settings

import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.ResourceType
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.newx.models.resolveNewXIconDescriptor
import io.github.nexalloy.morphe.resourceLiteral

private const val HOST = "Lcom/x/perfdiagnostics/ui/PerfDiagnosticsActivity;"
private const val BUNDLE = "Landroid/os/Bundle;"
internal const val FUNCTION = "Lkotlin/jvm/functions/Function0;"
private const val OBJECT = "Ljava/lang/Object;"
private const val STRING = "Ljava/lang/String;"
private const val COMPOSER = "Landroidx/compose/runtime/Composer;"
private const val MODIFIER = "Landroidx/compose/ui/Modifier;"
private const val DRAWER = "Lcom/x/main/drawer/"

internal object PikoHostOnCreate : Fingerprint(
    definingClass = HOST,
    name = "onCreate",
    parameters = listOf(BUNDLE),
    returnType = "V",
    filters = listOf(methodCall(opcode = Opcode.INVOKE_SUPER, name = "onCreate", parameters = listOf(BUNDLE))),
)

internal object DrawerFooterRow : Fingerprint(
    definingClass = DRAWER,
    returnType = "V",
    parameters = { listOf(resolveNewXIconDescriptor(), DRAWER, FUNCTION, STRING, MODIFIER, COMPOSER, "I") },
)

internal object DrawerFooter : Fingerprint(
    definingClass = DRAWER,
    name = "invoke",
    parameters = listOf(OBJECT, OBJECT),
    returnType = OBJECT,
    filters = listOf(methodCall(reference = { DrawerFooterRow() })),
)

private fun iconInitializer(drawable: String) = Fingerprint(
    name = "<clinit>",
    filters = listOf(
        resourceLiteral(ResourceType.DRAWABLE, drawable),
        fieldAccess(opcode = Opcode.SPUT_OBJECT, type = { resolveNewXIconDescriptor() }, location = MatchAfterWithin(4)),
    ),
)

private val SettingsIconInitializer = iconInitializer("ic_vector_settings_stroke")
private val ProfileIconInitializer = iconInitializer("ic_vector_person_stroke")

internal val NativeSettingsIcon = findFieldDirect {
    SettingsIconInitializer.instructionMatches[1].instruction.fieldRef!!
}

internal val NativeProfileIcon = findFieldDirect {
    ProfileIconInitializer.instructionMatches[1].instruction.fieldRef!!
}
