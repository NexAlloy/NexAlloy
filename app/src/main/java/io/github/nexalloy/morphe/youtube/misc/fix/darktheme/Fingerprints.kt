/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.misc.fix.darktheme

import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.anyInstruction
import io.github.nexalloy.morphe.findMethodListDirect
import io.github.nexalloy.morphe.literal
import io.github.nexalloy.morphe.methodCall
import java.lang.reflect.Modifier

/**
 * Returns the app theme of the dark theme switch, used on Android 9 and lower.
 */
@RequireAppVersion(maxVersion = "21.24.000")
internal object DarkThemeSwitchThemeFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "L",
    parameters = listOf(),
    filters = listOf(
        // Feature flag: the dark theme switch value is cached and read from the cache.
        anyInstruction(
            literal(0x10011d9eL), // 20.26
            literal(0x40011d9eL)  // 21.23
        ),
        methodCall(parameters = listOf("I"), returnType = "Z"),
        // Key of the cached dark theme switch value.
        literal(0x41da7L)
    )
)

@get:RequireAppVersion(maxVersion = "21.24.000")
internal val darkThemeCacheChecks = findMethodListDirect {
    val check = DarkThemeSwitchThemeFingerprint.instructionMatches[1].instruction.methodRef!!
    if (!Modifier.isAbstract(check.modifiers)) return@findMethodListDirect listOf(check)

    Fingerprint(
        interfaces = listOf(check.declaredClass!!.descriptor),
        name = check.name,
        parameters = listOf("I"),
        returnType = "Z",
        custom = { not { accessFlags(AccessFlags.ABSTRACT.modifier) } }
    ).matchAll().map { it.method }
}
