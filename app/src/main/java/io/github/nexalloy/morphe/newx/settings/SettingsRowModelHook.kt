/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.settings

import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.ResourceType
import io.github.nexalloy.morphe.constructorParameterIndex
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.newx.models.resolveNewXIconDescriptor
import io.github.nexalloy.morphe.parameters
import io.github.nexalloy.morphe.resourceLiteral
import io.github.nexalloy.morphe.string
import org.luckypray.dexkit.DexKitBridge
import org.luckypray.dexkit.result.MethodData

private const val LIST = "Ljava/util/List;"

private object SettingsListItem : Fingerprint(
    name = "toString",
    filters = listOf(
        string("SettingsListItem(title="),
        fieldAccess(opcode = Opcode.IGET_OBJECT, definingClass = "this"),
        string(", icon="),
        fieldAccess(opcode = Opcode.IGET_OBJECT, definingClass = "this", type = { resolveNewXIconDescriptor() }),
        string(", onClick="),
        fieldAccess(opcode = Opcode.IGET_OBJECT, definingClass = "this", type = FUNCTION),
        string(", navigationTarget="),
        fieldAccess(opcode = Opcode.IGET_OBJECT, definingClass = "this"),
    ),
)

private object SettingsListSection : Fingerprint(name = "toString", strings = listOf("SettingsListSection(title="))

internal object SettingsMenu : Fingerprint(
    returnType = LIST,
    filters = listOf(
        resourceLiteral(ResourceType.STRING, "settings_additional_resources_item_title"),
        methodCall(name = "<init>", parameters = listOf("I"), location = MatchAfterImmediately()),
        methodCall(definingClass = { SettingsListItem().declaredClass!!.descriptor }, name = "<init>"),
        methodCall(definingClass = { SettingsListSection().declaredClass!!.descriptor }, name = "<init>"),
    ),
)

internal val SettingsTitleConstructor = findMethodDirect {
    SettingsMenu.instructionMatches[1].instruction.methodRef!!
}

internal val SettingsSectionConstructor = findMethodDirect {
    val match = SettingsMenu.match()
    val section = match.instructionMatches.last().instruction.methodRef!!
    // The scoped hook must run only for the section containing Additional resources.
    check(match.method.instructions.count { it.methodRef == section } == 1)
    section
}

internal object SettingsItemConstructor : Fingerprint(classFingerprint = SettingsListItem, name = "<init>") {
    override fun matchesMethod(method: MethodData): Boolean {
        val types = method.parameters
        return types.lastOrNull() != "I" && types.none { it == "J" || it == "D" }
    }
}

// Map the labeled fields to the full constructor, independently of the mask used by the menu.
internal val SettingsRowParameters: DexKitBridge.() -> List<Int> = {
    val constructor = SettingsItemConstructor()
    val icon = resolveNewXIconDescriptor()
    check(constructor.parameters.count { it == icon } == 1 && constructor.parameters.count { it == FUNCTION } == 1)
    val fields = SettingsListItem.instructionMatches.mapNotNull { it.instruction.fieldRef }
    val indices = fields.map(constructor::constructorParameterIndex)
    check(fields.first().type == SettingsTitleConstructor().declaredClass!!.superClass)
    for (call in constructor.instructions) {
        when (call.methodRef?.descriptor) {
            "Ljava/lang/Object;->getClass()Ljava/lang/Class;",
            "Lkotlin/jvm/internal/Intrinsics;->checkNotNullParameter(Ljava/lang/Object;Ljava/lang/String;)V" -> {
                val checked = constructor.registerFlow.parameterIndexAt(call, call.register(0)) ?: continue
                check(checked in indices) { "Required settings row parameter $checked would be null" }
            }
        }
    }
    indices
}

internal object SettingsIconConstructor : Fingerprint(
    definingClass = { SettingsListItem.instructionMatches[3].instruction.fieldRef!!.typeSign },
    name = "<init>",
    parameters = listOf("I"),
)

private object NavigateToIntent : Fingerprint(name = "toString", strings = listOf("NavigateToIntent(intent="))

internal object SettingsIntentConstructor : Fingerprint(
    classFingerprint = NavigateToIntent,
    interfaces = { listOf(SettingsListItem.instructionMatches[7].instruction.fieldRef!!.typeSign) },
    name = "<init>",
    parameters = listOf("Landroid/content/Intent;"),
)
