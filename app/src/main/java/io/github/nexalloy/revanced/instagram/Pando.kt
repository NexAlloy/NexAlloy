package io.github.nexalloy.revanced.instagram

import java.lang.reflect.Method

internal val Method.isPandoRead: Boolean
    get() = parameterCount == 1 && parameterTypes[0] == Int::class.javaPrimitiveType

internal fun Method.pando(model: Any, field: String): Any? =
    if (parameterCount == 0) invoke(model) else invoke(model, field.hashCode())
