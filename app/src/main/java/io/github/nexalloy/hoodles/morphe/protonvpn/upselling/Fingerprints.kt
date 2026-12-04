package io.github.nexalloy.hoodles.morphe.protonvpn.upselling

import io.github.nexalloy.hoodles.morphe.protonvpn.premium.vpnUserClass
import io.github.nexalloy.morphe.findClassDirect
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findFieldFromToString
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.findMethodListDirect
import java.lang.reflect.Modifier
import org.luckypray.dexkit.DexKitBridge
import org.luckypray.dexkit.query.enums.OpCodeMatchType
import org.luckypray.dexkit.query.enums.StringMatchType
import org.luckypray.dexkit.result.ClassData
import org.luckypray.dexkit.result.MethodData

private const val SETTINGS_UI = "com.protonvpn.android.redesign.settings.ui"
private const val API_NOTIFICATION = "Lcom/protonvpn/android/promooffers/data/ApiNotification;"
private const val CONSTRAINT_LAYOUT = "androidx.constraintlayout.widget.ConstraintLayout"
private const val INVOKE_VIRTUAL = 0x6e
private const val MOVE_RESULT = 0x0a
private const val IF_NEZ = 0x39
private const val DIV_INT_LIT8 = 0xdb
private const val MUL_INT_LIT8 = 0xda

// NexAlloy: 5.22+ strips Kotlin parameter-name strings ("title"), so match the static composable signature directly.
internal val settingRowWithIconFingerprint = findMethodDirect {
    findMethod {
        matcher {
            returnType = "void"
            paramCount = 12
        }
    }.filter { m ->
        Modifier.isStatic(m.modifiers) &&
            m.paramTypeNames[1] == "int" && m.paramTypeNames[2] == "java.lang.String" &&
            m.paramTypeNames[4] == "java.lang.Integer" && m.paramTypeNames.subList(5, 8).all { it == "boolean" }
    }.only("SettingRowWithIcon") { it.descriptor }
}

// NexAlloy: 5.22+ strips Kotlin parameter-name strings ("state", "onNavigateTo", "onRestricted"), so match by composable parameter types and state shape.
internal val settingsValueItemFingerprint = findMethodDirect {
    val row = settingRowWithIconFingerprint(this)
    val settingValueType = row.paramTypeNames[3]
    val function0Type = row.paramTypeNames[8]
    val composerType = row.paramTypeNames[9]
    findMethod {
        matcher {
            returnType = "void"
            paramCount = 6
        }
    }.filter { m ->
        Modifier.isStatic(m.modifiers) &&
            m.paramTypeNames[1] == function0Type &&
            m.paramTypeNames[2] == function0Type &&
            m.paramTypeNames[3] == function0Type &&
            m.paramTypeNames[4] == composerType &&
            m.paramTypeNames[5] == "int" &&
            m.paramTypes.firstOrNull()?.let { state ->
                state.fields.count { !Modifier.isStatic(it.modifiers) && it.typeName == "boolean" } == 1 &&
                    state.fields.any { it.typeName == settingValueType }
            } == true
    }.only("SettingsValueItem") { it.descriptor }
}

internal val activeNotificationsCoroutineFingerprint = findMethodDirect {
    findMethod {
        matcher {
            name = "invokeSuspend"
            addInvoke("$API_NOTIFICATION->getStartTime()J")
            addInvoke("$API_NOTIFICATION->getEndTime()J")
        }
    }.only("active notifications coroutine") { it.descriptor }
}

internal val serverGroupBannerClass = findClassDirect {
    dataClass("Banner(type=")
}

internal val vpnUserIsFreeUserFingerprint = findMethodDirect {
    val vpnUser = vpnUserClass(this)
    firstOf(
        "VpnUser.isFreeUser",
        {
            findMethod {
                matcher {
                    declaredClass(vpnUser.name)
                    returnType = "boolean"
                    paramCount = 0
                    addInvoke("Ljava/lang/Integer;->intValue()I")
                    opCodes(listOf(INVOKE_VIRTUAL, MOVE_RESULT, IF_NEZ), OpCodeMatchType.Contains)
                }
            }.only("VpnUser.isFreeUser (opcodes)") { it.descriptor }
        },
        {
            val toString = vpnUser.methods.single { it.name == "toString" && it.paramCount == 0 }
            val maxTier = toString.findFieldFromToString("maxTier=")
            vpnUser.methods.filter { m ->
                m.returnTypeName == "boolean" && m.paramCount == 0 && !Modifier.isStatic(m.modifiers) &&
                    m.usingFields.any { it.field.descriptor == maxTier.descriptor } &&
                    m.usingNumbers.all { it.longValue() in 0L..1L }
            }.only("VpnUser.isFreeUser (maxTier)") { it.descriptor }
        },
    )
}

internal val upsellCarouselStateClass = findClassDirect {
    dataClass("UpsellCarouselState(roundedServerCount=")
}

val upgradeCarouselFingerprints = findMethodListDirect {
    firstOf(
        "upgrade carousel",
        {
            val state = upsellCarouselStateClass(this)
            state.methods.filter { it.isConstructor }.flatMap { it.callers }
                .filter { it.className != state.name && !it.isConstructor }
                .distinctBy { it.descriptor }
                .ifEmpty { throw Exception("No UpsellCarouselState producer") }
        },
        {
            val isFreeUser = vpnUserIsFreeUserFingerprint(this)
            findMethod {
                matcher {
                    name = "invokeSuspend"
                    usingNumbers(100)
                    opCodes(listOf(DIV_INT_LIT8, MUL_INT_LIT8), OpCodeMatchType.Contains)
                }
            }.filter { m -> m.invokes.any { it.descriptor == isFreeUser.descriptor } }
                .ifEmpty { throw Exception("No carousel coroutine") }
        },
    )
}

internal val accountSettingsViewStateConstructor = findMethodDirect {
    dataClass("AccountSettingsViewState(userId=").primaryConstructor().also {
        if (it.paramTypeNames.getOrNull(5) != "boolean") throw Exception("Unexpected constructor ${it.descriptor}")
    }
}

private fun <T> List<T>.only(what: String, describe: (T) -> String): T =
    singleOrNull() ?: throw Exception("Expected one $what, found $size: ${joinToString { describe(it) }}")

private fun DexKitBridge.dataClass(prefix: String): ClassData =
    findMethod {
        matcher {
            name = "toString"
            returnType = "java.lang.String"
            paramCount = 0
            usingStrings(listOf(prefix), StringMatchType.Equals)
        }
    }.map { it.declaredClass!! }.distinctBy { it.name }.only("data class '$prefix'") { it.name }

private const val ACC_SYNTHETIC = 0x1000

private fun ClassData.primaryConstructor(): MethodData =
    methods.filter { it.isConstructor && it.accessFlags and ACC_SYNTHETIC == 0 }
        .maxByOrNull { it.paramCount } ?: throw Exception("No constructor in $name")

private fun <T> firstOf(what: String, vararg strategies: () -> T): T {
    val errors = mutableListOf<String>()
    for (strategy in strategies) {
        try {
            return strategy()
        } catch (e: Exception) {
            errors += e.message ?: e.toString()
        }
    }
    throw Exception("$what: all ${strategies.size} strategies failed: ${errors.joinToString(" | ")}")
}

// NexAlloy: 5.22+ strips Kotlin parameter-name strings ("upgradeSource", "upgradeTrigger"), keeping the Intent extra keys.
// Both source and trigger are enums (distinguishing from the CountryCode overload whose 3rd param is String).
internal val upgradeDialogLauncherFingerprint = findMethodDirect {
    findMethod {
        matcher {
            returnType = "void"
            paramTypes("android.content.Context", null, null)
            usingEqStrings("Upgrade Type", "Upgrade Trigger")
        }
    }.filter { m ->
        Modifier.isStatic(m.modifiers) &&
            m.paramTypes[1].superClass?.name == "java.lang.Enum" &&
            m.paramTypes[2].superClass?.name == "java.lang.Enum"
    }.only("upgrade dialog launcher") { it.descriptor }
}
