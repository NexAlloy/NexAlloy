package io.github.nexalloy.revanced.instagram

import io.github.nexalloy.morphe.findClassDirect
import org.luckypray.dexkit.DexKitBridge
import org.luckypray.dexkit.result.MethodData
import java.lang.reflect.Modifier

val mediaClassFingerprint = findClassDirect {
    findClass { matcher { usingEqStrings("Media#updateFields") } }.single()
}

val userClassFingerprint = findClassDirect {
    findMethod { matcher { usingEqStrings("username_missing_during_update") } }.single().declaredClass!!
}

internal fun DexKitBridge.mediaClass(): String = mediaClassFingerprint().name

internal fun DexKitBridge.userClass(): String = userClassFingerprint().name

internal fun DexKitBridge.pandoGetter(type: String, field: String, returns: String?): MethodData {
    val hash = field.hashCode()
    val typed = findMethod {
        matcher {
            declaredClass(type)
            paramCount = 0
            if (returns != null) returnType = returns
            usingNumbers(hash)
        }
    }.singleOrNull { !Modifier.isStatic(it.modifiers) && '.' in it.returnTypeName }
    if (typed != null) return typed

    check(findMethod { matcher { declaredClass(type); usingNumbers(hash) } }.isNotEmpty()) { "$type has no field $field" }
    return findMethod {
        matcher { declaredClass(type); paramTypes("int"); returnType = "java.lang.Object" }
    }.single { !Modifier.isStatic(it.modifiers) }
}
