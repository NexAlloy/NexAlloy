package io.github.nexalloy.revanced.zalo.privacy

import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.findMethodListDirect
import java.lang.reflect.Modifier

private const val SHOW_ONLINE_SETTING = "PRIVACY_SETTINGS_SHOW_ONLINE_STATUS_"
private const val ONLINE_FRIENDS_SETTING = "SETTING_SHOW_ONLINE_FRIEND_WITH_STATUS"
private const val MAIN_TAB_VIEW = "com.zing.zalo.ui.maintab.MainTabView"
private const val REQUEST_PACKET = "com.zing.zalocore.connection.socket.RequestPacket"

// 26.11 strips Kotlin null-check strings such as the "ackMsgList" parameter name.
object SeenAckSocketFingerprint : Fingerprint(
    strings = listOf("seen", "data"),
    parameters = listOf("Ljava/util/List;", "Z", "I", "I", "L"),
    returnType = "V",
)

object SeenAckRepositoryFingerprint : Fingerprint(
    strings = listOf("ACK receive msg | ", " | seen="),
    returnType = "V",
)

val typingSocketFingerprint = findMethodDirect {
    val packet = findMethod {
        matcher {
            paramTypes("java.lang.String", "int", "boolean", "boolean")
            addInvoke { declaredClass(REQUEST_PACKET); name = "<init>" }
        }
    }.single()
    if (packet.returnTypeName == "void") packet else packet.callers.single()
}

object TypingRepositoryFingerprint : Fingerprint(
    custom = { usingNumbers(10_000L, 3_000L, 3_600_001L) },
    returnType = "V",
)

val showOnlineSettingFingerprint = findMethodDirect {
    findMethod {
        matcher { usingStrings(SHOW_ONLINE_SETTING); returnType = "boolean"; paramCount = 0 }
    }.single { Modifier.isStatic(it.modifiers) }
}

val onlineStatusReadersFingerprint = findMethodListDirect {
    showOnlineSettingFingerprint().callers.filter { m ->
        (m.returnTypeName == "long" && m.paramTypeNames == listOf("java.lang.String")) ||
            ONLINE_FRIENDS_SETTING in m.usingStrings ||
            (m.paramCount == 0 && m.returnTypeName == "void" && m.invokes.any { it.declaredClassName == MAIN_TAB_VIEW })
    }.distinctBy { it.descriptor }.also { check(it.size >= 3) { "expected the online status readers, found ${it.size}" } }
}

val lastActiveRuleFingerprint = findMethodDirect {
    findMethod {
        matcher { usingStrings("ENABLE_LAST_ACTIVE_NEW_RULE"); returnType = "int"; paramCount = 0 }
    }.single { Modifier.isStatic(it.modifiers) }
}
