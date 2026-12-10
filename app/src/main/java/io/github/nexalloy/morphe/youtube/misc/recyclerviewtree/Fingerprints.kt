package io.github.nexalloy.morphe.youtube.misc.recyclerviewtree

import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.fieldAccess

/**
 * Constructor of the Litho section list binder, which gets the RecyclerView as the second parameter.
 * Matches at draw listener write, after the RecyclerView is set up.
 */
internal object RecyclerViewTreeObserverFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR),
    strings = listOf("LithoRVSLCBinder"),
    filters = listOf(
        fieldAccess(
            opcode = Opcode.IPUT_OBJECT,
            definingClass = "this",
            type = $$"Landroid/view/ViewTreeObserver$OnDrawListener;"
        )
    )
)
