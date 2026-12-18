/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/5697
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.misc.sectionlist

import android.view.View
import app.morphe.extension.youtube.shared.SectionList
import io.github.nexalloy.createProxy
import io.github.nexalloy.patch

val sectionListHookPatch = patch(description = "Hooks the controllers of the section lists, to reload and refresh the lists.") {
    val refresh = SectionListRefreshFingerprint.method
    val reloadContinuation = ::reloadContinuationType.field
    val hasContinuation = ::hasContinuationMethod.method
    val reload = ::reloadMethod.method
    val listView = ::listViewField.field

    SectionListControllerConstructorFingerprint.hookMethod {
        after {
            if (it.hasThrowable()) return@after
            SectionList.onCreated(it.thisObject.createProxy { controller ->
                object : SectionList.Access {
                    override fun patch_getListView(): View? = controller.get()?.let { listView.get(it) as View? }

                    override fun patch_reload(): Boolean {
                        val instance = controller.get() ?: return false
                        if (hasContinuation(instance, reloadContinuation.get(null)) != true) return false
                        reload(instance)
                        return true
                    }

                    override fun patch_refresh() {
                        controller.get()?.let { refresh(it) }
                    }
                }
            })
        }
    }
}
