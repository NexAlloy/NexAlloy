/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 */

package io.github.nexalloy.morphe.youtube.misc.fix.preference

import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.opcode
import io.github.nexalloy.morphe.string

@RequireAppVersion(minVersion = "21.14.000")
internal object FindPreferenceByIndexFingerprint : Fingerprint(
    definingClass = "Landroidx/preference/PreferenceGroup;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    parameters = listOf("I"),
    returnType = "Landroidx/preference/Preference;",
    filters = listOf(
        fieldAccess(
            opcode = Opcode.IGET_OBJECT,
            definingClass = "this",
            type = "Ljava/util/List;"
        )
    )
)

@RequireAppVersion(minVersion = "21.14.000")
internal object PreferenceScreenSyntheticFingerprint : Fingerprint(
    name = "run",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    parameters = listOf(),
    returnType = "V",
    filters = listOf(
        // The settings fragment field of this synthetic class.
        fieldAccess(
            opcode = Opcode.IGET_OBJECT,
            definingClass = "this"
        ),
        string(":android:show_fragment_args"),
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            parameters = listOf(),
            returnType = "Landroidx/preference/PreferenceScreen;"
        ),
        opcode(Opcode.RETURN_VOID),
    )
)

@RequireAppVersion(minVersion = "21.14.000")
internal object SetPreferenceIconFingerprint : Fingerprint(
    definingClass = "Landroidx/preference/Preference;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    parameters = listOf("Landroid/graphics/drawable/Drawable;"),
    returnType = "V"
)

@RequireAppVersion(minVersion = "21.14.000")
internal object SetPreferenceIconSpaceReservedFingerprint : Fingerprint(
    definingClass = "Landroidx/preference/Preference;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    parameters = listOf("Z"),
    returnType = "V",
    filters = listOf(
        fieldAccess(
            opcode = Opcode.IGET_BOOLEAN,
            definingClass = "this"
        ),
        opcode(
            opcode = Opcode.IF_EQ,
            location = MatchAfterImmediately()
        ),
        fieldAccess(
            opcode = Opcode.IPUT_BOOLEAN,
            definingClass = "this",
            location = MatchAfterImmediately()
        ),
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            definingClass = "this",
            parameters = listOf(),
            returnType = "V",
            location = MatchAfterImmediately()
        ),
        opcode(
            opcode = Opcode.RETURN_VOID,
            location = MatchAfterImmediately()
        )
    )
)

@get:RequireAppVersion(minVersion = "21.14.000")
internal val preferences = findFieldDirect {
    FindPreferenceByIndexFingerprint.instructionMatches[0].instruction.fieldRef!!
}

@get:RequireAppVersion(minVersion = "21.14.000")
internal val settingsFragment = findFieldDirect {
    PreferenceScreenSyntheticFingerprint.instructionMatches[0].instruction.fieldRef!!
}

@get:RequireAppVersion(minVersion = "21.14.000")
internal val getPreferenceScreen = findMethodDirect {
    PreferenceScreenSyntheticFingerprint.instructionMatches[2].instruction.methodRef!!
}
