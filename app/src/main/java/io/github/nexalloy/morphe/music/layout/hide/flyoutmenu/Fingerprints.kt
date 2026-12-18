/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.music.layout.hide.flyoutmenu

import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.opcode
import io.github.nexalloy.morphe.string

internal object MenuItemFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf(),
    filters = listOf(
        string("toggleMenuItemMutations"),
        // Menu item container the item view is added to.
        fieldAccess(opcode = Opcode.IGET_OBJECT, type = "Landroid/widget/FrameLayout;")
    )
)

/**
 * Sets the menu item text and icon. Before 9.44 this is the same method as [MenuItemFingerprint].
 */
internal object MenuItemIconFingerprint : Fingerprint(
    classFingerprint = MenuItemFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf(),
    filters = listOf(
        methodCall(smali = "Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V"),
        // Menu item renderer.
        fieldAccess(definingClass = "this", opcode = Opcode.IGET_OBJECT),
        // Icon of the menu item renderer.
        methodCall(opcode = Opcode.INVOKE_STATIC, location = MatchAfterImmediately()),
        opcode(Opcode.MOVE_RESULT_OBJECT, location = MatchAfterImmediately()),
        // Icon type.
        fieldAccess(type = "I", opcode = Opcode.IGET, location = MatchAfterImmediately()),
        // Icon type enum.
        methodCall(opcode = Opcode.INVOKE_STATIC, parameters = listOf("I"), location = MatchAfterImmediately()),
        methodCall(smali = "Landroid/widget/ImageView;->setImageResource(I)V")
    )
)
