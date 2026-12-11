package io.github.nexalloy.revanced.instagram.story

import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.findMethodListDirect
import io.github.nexalloy.revanced.instagram.mediaClass
import io.github.nexalloy.revanced.instagram.pandoGetter
import io.github.nexalloy.revanced.instagram.userClass
import io.github.nexalloy.revanced.shared.findMethodUsingString
import org.luckypray.dexkit.DexKitBridge
import org.luckypray.dexkit.result.FieldUsingType
import org.luckypray.dexkit.result.MethodData
import java.lang.reflect.Modifier

private const val REEL_ITEM = "com.instagram.model.reels.ReelItem"
private const val SHARE_TYPE = "com.instagram.pendingmedia.model.constants.ShareType"
private const val BIND_MEDIA = "ReelViewerItemBinder.bindMedia"

val storyBindMethodsFingerprint = findMethodListDirect {
    findMethod { matcher { usingEqStrings(BIND_MEDIA) } }
}

val storyPageItemFieldFingerprint = findFieldDirect {
    storyBindMethodsFingerprint().flatMap { m ->
        m.usingFields.filter { it.usingType == FieldUsingType.Write && it.field.typeName == REEL_ITEM }.map { it.field }
    }.distinctBy { it.descriptor }.single()
}

val mediaReelMentionsGetterFingerprint = findMethodDirect { pandoGetter(mediaClass(), "reel_mentions", "java.util.List") }

val userFullNameGetterFingerprint = findMethodDirect { pandoGetter(userClass(), "full_name", "java.lang.String") }

val userProfilePicGetterFingerprint = findMethodDirect { pandoGetter(userClass(), "profile_pic_url", null) }

private fun DexKitBridge.highQualityPref(): MethodData = findMethodUsingString("high_quality_media_upload") {
    returnType = "boolean"
    paramCount = 1
    addInvoke { name = "getInt"; paramTypes("java.lang.String", "int") }
}.single { Modifier.isStatic(it.modifiers) }

val uploadHighQualityCheckFingerprint = findMethodDirect {
    val pref = highQualityPref()
    findMethod {
        matcher {
            returnType = "boolean"
            paramCount = 0
            addInvoke(pref.descriptor)
        }
    }.single { m ->
        val owner = m.declaredClass ?: return@single false
        !Modifier.isStatic(m.modifiers) &&
            owner.fields.count { !Modifier.isStatic(it.modifiers) && it.typeName == SHARE_TYPE } == 1 &&
            findMethod { matcher { declaredClass(owner.name); usingNumbers(9_000_000); addInvoke(m.descriptor) } }.isNotEmpty()
    }
}
