package io.github.nexalloy.morphe.youtube.layout.feedrefresh

import android.util.SparseArray
import android.view.ViewGroup
import app.morphe.extension.youtube.patches.DisableAutoFeedRefreshPatch as Pages
import io.github.nexalloy.PatchExecutor
import io.github.nexalloy.ScopedHook
import io.github.nexalloy.createProxy
import io.github.nexalloy.hookMethod
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.shared.misc.request.buildRequestPatch
import io.github.nexalloy.morphe.shared.misc.request.hookBuildRequest
import io.github.nexalloy.morphe.youtube.misc.navigation.browseIdHookPatch
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_20_51_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_30_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_50_or_greater
import io.github.nexalloy.patch
import java.lang.ref.WeakReference
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.util.WeakHashMap

internal val keepPagesPatch = patch(
    description = "Keeps the pages and the search results under the page opened from them."
) {
    dependsOn(VersionCheck, browseIdHookPatch, buildRequestPatch)
    // The pages with the content of the user are built again if it was edited.
    hookBuildRequest { url, headers ->
        Pages.onRequest(url, headers)
        headers
    }
    val adapt = pageAdapters()
    adaptTabsBar()
    hookToolbarRows(adapt)
    skipHiddenPageListeners(adapt)
    hookInlinePlayback()

    val transaction = Transactions(this)
    if (is_20_51_or_greater) {
        val modern = is_21_30_or_greater
        val navigation = if (modern) FragmentNavigatorShowPageFingerprint else FragmentNavigatorShowPageLegacyFingerprint
        val replace = if (modern) ::replacePage.method else ::replacePageLegacy.method
        val stack = if (modern) ::navigatorBackStack.field else ::navigatorBackStackLegacy.field
        val callbacks = if (modern) ::pageChangedCallbacks.dexMethodList else ::pageChangedCallbacksLegacy.dexMethodList
        transaction.intercept(navigation, replace, adapt, stack, callbacks.map { it.toMethod() })
    }
    // Some app versions use both navigators. The pane navigator was removed in 21.50.
    if (!is_21_50_or_greater) {
        val replace = ::replacePane.method
        transaction.intercept(PaneNavigatorShowPaneFingerprint, replace, adapt, paneUpdate = ::paneAfterReplace.method)
        transaction.intercept(PaneNavigatorShowPaneWithEndpointFingerprint, replace, adapt)
    }
}

private class Transactions(executor: PatchExecutor) {
    private val add = with(executor) { FragmentTransactionDoAddOpFingerprint.method }
    private val hide = with(executor) { FragmentTransactionHideFingerprint.method }
    private val remove = with(executor) { FragmentTransactionRemoveFingerprint.method }
    private val show = with(executor) { FragmentTransactionShowFingerprint.method }
    private val fragmentManager = with(executor) { ::pageFragmentManager.field }
    private val manager = with(executor) { ::transactionManager.field }
    private val actions = with(executor) { ::commitActions.field }

    private val savedStacks = with(executor) {
        if (is_20_51_or_greater) ::savedBackStacks.field else null
    }
    private val paneTabs = if (!is_21_50_or_greater) PaneTabs(executor) else null

    private fun host(page: Any) = checkNotNull((page as KeptPage).host.get())

    private inner class Transaction(val target: Any) : Pages.FragmentTransaction {
        var replace = false

        override fun patch_add(containerId: Int, fragment: Any, tag: String?) {
            add.invoke(target, containerId, host(fragment), tag, 1) // FragmentTransaction.OP_ADD
        }

        override fun patch_replace(containerId: Int, fragment: Any, tag: String?) {
            // Leave the original replace call untouched, including its legacy two-argument form.
            replace = true
        }

        override fun patch_hide(fragment: Any) { hide.invoke(target, host(fragment)) }
        override fun patch_remove(fragment: Any) { remove.invoke(target, host(fragment)) }
        override fun patch_show(fragment: Any) { show.invoke(target, host(fragment)) }
        override fun patch_isAddedToManager(fragment: Any): Boolean {
            val page = (fragment as KeptPage).host.get() ?: return false
            return fragmentManager.get(page) === manager.get(target)
        }

        @Suppress("UNCHECKED_CAST")
        override fun patch_runOnCommit(runnable: Runnable) {
            val pending = actions.get(target) as MutableList<Runnable>?
                ?: ArrayList<Runnable>().also { actions.set(target, it) }
            pending.add(runnable)
        }
    }

    context(executor: PatchExecutor)
    fun intercept(
        navigation: Fingerprint,
        replace: Method,
        adapt: (Any) -> KeptPage,
        stack: Field? = null,
        callbacks: List<Method> = emptyList(),
        paneUpdate: Method? = null,
    ) = with(executor) {
        // Morphe replaces the local fragment register too. Redirect the subsequent
        // page-change callback or pane update only for that particular fragment.
        val restored = ThreadLocal<Pair<Any, Any>>()
        val scope = ScopedHook { restored.remove() }
        scope.hookInnerMethod(replace, before = {
            val transaction = Transaction(it.thisObject)
            val id = it.args[0] as Int
            val original = it.args[1]
            val page = adapt(original)
            val tag = it.args.getOrNull(2) as String?
            val shown = if (stack != null) {
                val navigator = outerParam.thisObject
                Pages.showPage(transaction, id, page, tag, object : Pages.FragmentNavigator {
                    override fun patch_getBackStack() = stack.get(navigator) as List<*>

                    @Suppress("UNCHECKED_CAST")
                    override fun patch_getSavedBackStacks() =
                        savedStacks!!.get(navigator) as Map<String, List<*>>
                })
            } else {
                Pages.setPaneEntry(paneTabs!!.adapt(outerParam.thisObject), outerParam.args[0])
                Pages.showPane(transaction, id, page, tag)
            }
            if (shown !== page) restored.set(original to host(shown))
            if (!transaction.replace) it.result = null
        }, after = {})
        for (callback in callbacks) {
            scope.hookInnerMethod(callback, before = {
                val pair = restored.get()
                if (pair != null && it.args[1] === pair.first) it.args[1] = pair.second
            }, after = {})
        }
        if (paneUpdate != null) {
            scope.hookInnerMethod(paneUpdate, before = {
                val pair = restored.get()
                if (pair != null && it.thisObject === pair.first) {
                    paneUpdate.invoke(pair.second, *it.args)
                    it.result = null
                }
            }, after = {})
        }
        navigation.hookMethod(scope)
    }
}

private fun PatchExecutor.hookToolbarRows(adapt: (Any) -> KeptPage) {
    val add = ToolbarAddRowFingerprint.method
    val remove = ToolbarRemoveRowFingerprint.method
    val toolbars = WeakHashMap<Any, Pages.ToolbarRows>()
    BrowsePageCreateRowFingerprint.hookMethod {
        before { Pages.setRowPage(adapt(it.thisObject)) }
    }
    add.hookMethod {
        before {
            val toolbar = toolbars.getOrPut(it.thisObject) {
                val ref = WeakReference(it.thisObject)
                object : Pages.ToolbarRows {
                    override fun patch_addRow(row: ViewGroup) { ref.get()?.let { add.invoke(it, row) } }
                    override fun patch_removeRow(row: ViewGroup) { ref.get()?.let { remove.invoke(it, row) } }
                }
            }
            if (!Pages.addToolbarRow(toolbar, it.args[0] as ViewGroup)) it.result = null
        }
    }
    remove.hookMethod {
        before { Pages.removeToolbarRow(it.args[0] as ViewGroup) }
    }
}

private fun PatchExecutor.hookInlinePlayback() {
    val stops = ::inlineStops.dexMethodList.map { it.toMethod() }
    for (constructor in ::inlineConstructors.dexMethodList) {
        val stop = stops.single { it.declaringClass.name == constructor.declaredClassName }
        constructor.hookMethod {
            after {
                if (it.hasThrowable()) return@after
                Pages.setInlinePlaybackController(it.thisObject.createProxy { host ->
                    Pages.InlinePlaybackController { host.get()?.let { stop.invoke(it) } }
                })
            }
        }
    }
    val failure = ::inlineFailure.method
    for (request in ::inlineRequests.dexMethodList) {
        request.hookMethod {
            before {
                if (!Pages.allowInlinePlayback()) it.result = failure.invoke(null, IllegalStateException())
            }
        }
    }
}

// The pane navigator keeps the first and current pages outside each tab's back stack.
// Wrap the host objects without changing the identity of their page entries.
private class PaneTabs(executor: PatchExecutor) {
    private val show = with(executor) { PaneNavigatorShowPaneFingerprint.method }
    private val tabs = show.declaringClass.declaredFields.single { it.type == SparseArray::class.java }
        .apply { isAccessible = true }
    private val stack = with(executor) { ::paneStack.field }
    private val entries = with(executor) { ::paneStackEntries.field }
    private val pages = stack.declaringClass.declaredFields.filter { it.type == show.parameterTypes[0] }
        .onEach { it.isAccessible = true }
    private val entry = with(executor) {
        ::paneEntryConstructor.constructor.declaringClass
            .declaredFields.single { it.type == show.parameterTypes[0] }.apply { isAccessible = true }
    }

    fun adapt(navigator: Any) = Pages.PaneNavigator {
        val source = tabs.get(navigator) as SparseArray<*>
        SparseArray<Pages.PaneNavigatorTab>(source.size()).apply {
            for (i in 0 until source.size()) {
                val tab = source.valueAt(i)
                append(source.keyAt(i), object : Pages.PaneNavigatorTab {
                    override fun patch_getPageEntry() = pages[0].get(tab)
                    override fun patch_getOtherPageEntry() = pages[1].get(tab)
                    override fun patch_getBackStack() = (entries.get(stack.get(tab)) as List<*>).map {
                        Pages.PaneBackStackEntry { entry.get(it) }
                    }
                })
            }
        }
    }
}
