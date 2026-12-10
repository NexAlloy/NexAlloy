package io.github.nexalloy.morphe.youtube.misc.recyclerviewtree

import android.support.v7.widget.RecyclerView
import io.github.nexalloy.patch

private val recyclerViewTreeHooks = mutableListOf<(RecyclerView) -> Unit>()

fun addRecyclerViewTreeHook(hook: (recyclerView: RecyclerView) -> Unit) {
    recyclerViewTreeHooks.add(hook)
}

val recyclerViewTreeHook = patch {
    RecyclerViewTreeObserverFingerprint.hookMethod {
        after {
            if (it.hasThrowable()) return@after
            val recyclerView = it.args[1] as RecyclerView
            recyclerViewTreeHooks.forEach { hook ->
                hook(recyclerView)
            }
        }
    }
}
