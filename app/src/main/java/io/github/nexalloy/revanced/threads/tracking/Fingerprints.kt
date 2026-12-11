package io.github.nexalloy.revanced.threads.tracking

import io.github.nexalloy.morphe.findClassDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.findMethodListDirect
import org.luckypray.dexkit.DexKitBridge
import java.lang.reflect.Modifier

val permalinkResponseParserFingerprint = findMethodDirect {
    findMethod {
        matcher {
            name = "unsafeParseFromJson"
            returnType = "java.lang.Object"
            usingEqStrings("permalink", "XDTPermalinkResponse")
        }
    }.single()
}

private fun DexKitBridge.pandoClass(type: String) = findClass {
    matcher {
        addMethod {
            name = "<init>"
            paramTypes(
                "com.facebook.pando.NodeViewScope", "com.facebook.pando.TreeJNI", "com.instagram.common.session.UserSession",
                null, null, "boolean",
            )
            usingEqStrings(type)
        }
    }
}.single()

val mediaClassFingerprint = findClassDirect { pandoClass("XDTMediaDict") }

val permalinkFetchesFingerprint = findMethodListDirect {
    val owner = findMethod {
        matcher { returnType = "java.lang.String"; paramCount = 1; usingEqStrings("@", "https", "www.threads.com") }
    }.single().declaredClassName
    val media = mediaClassFingerprint().name
    findMethod { matcher { declaredClass = owner } }.filter { it.paramTypeNames.contains(media) }.also { check(it.isNotEmpty()) }
}

private fun DexKitBridge.fieldGetter(owner: String) =
    findMethod { matcher { declaredClass = owner; returnType = "java.lang.Object"; paramTypes("int") } }
        .single { !Modifier.isStatic(it.modifiers) }

val mediaFieldFingerprint = findMethodDirect { fieldGetter(mediaClassFingerprint().name) }
val userFieldFingerprint = findMethodDirect { fieldGetter(pandoClass("XDTUserDict").name) }
