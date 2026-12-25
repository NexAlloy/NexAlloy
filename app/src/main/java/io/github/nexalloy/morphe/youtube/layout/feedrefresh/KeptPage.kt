package io.github.nexalloy.morphe.youtube.layout.feedrefresh

import android.view.View
import android.view.ViewGroup
import app.morphe.extension.youtube.patches.DisableAutoFeedRefreshPatch as Pages
import app.morphe.extension.youtube.shared.NavigationBar
import io.github.nexalloy.PatchExecutor
import io.github.nexalloy.morphe.youtube.misc.navigation.BrowseFragmentTargetFingerprint
import io.github.nexalloy.morphe.youtube.misc.navigation.SearchResultsFragmentOnCreateViewFingerprint
import io.github.nexalloy.morphe.youtube.misc.navigation.browserIdMethod
import io.github.nexalloy.morphe.youtube.misc.navigation.endpointField
import io.github.nexalloy.morphe.youtube.misc.navigation.showBrowseId
import io.github.nexalloy.morphe.youtube.misc.navigation.showSearchResults
import io.github.nexalloy.morphe.youtube.misc.playservice.is_20_51_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_44_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_49_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_50_or_greater
import io.github.nexalloy.scopedHook
import java.lang.ref.WeakReference
import java.lang.reflect.Modifier
import org.apache.commons.collections4.map.AbstractReferenceMap.ReferenceStrength.HARD
import org.apache.commons.collections4.map.AbstractReferenceMap.ReferenceStrength.WEAK
import org.apache.commons.collections4.map.ReferenceIdentityMap

// The extension compares pages by identity and keeps weak references to them.
// Keep a single adapter alive per host fragment without retaining the fragment.
internal abstract class KeptPage(page: Any) : Pages.PaneFragment {
    val host = WeakReference(page)
}

internal fun PatchExecutor.pageAdapters(): (Any) -> KeptPage {
    val adapters = ReferenceIdentityMap<Any, KeptPage>(WEAK, HARD)
    val view = ::pageView.field
    val toolbar = PaneFragmentToolbarFingerprint.method
    val tabs = ToolbarTabsBarFingerprint.method
    val container = ToolbarTabsBarContainerFingerprint.method
    val restore = restorePage()
    val browseType = BrowseFragmentTargetFingerprint.declaredClass
    val searchType = SearchResultsFragmentOnCreateViewFingerprint.declaredClass
    val shortsType = ShortsPaneFragmentOnCreateViewFingerprint.declaredClass
    val getId = ::browserIdMethod.method
    val endpoint = ::endpointField.field
    val panels = ::pagePanels.field
    val register = BrowsePageRegisterPanelsFingerprint.method
    val browseColor = if (is_21_44_or_greater) BrowsePageServerBackgroundColorFingerprint.method else null
    val searchColor = if (is_21_49_or_greater) SearchResultsServerBackgroundColorFingerprint.method else null
    val button = ::searchButton.field
    val query = ::searchQuery.field
    val setQuery = ::applyQuery.method

    open class Page(page: Any) : KeptPage(page) {
        override fun patch_onShown() { host.get()?.let(restore) }
        override fun patch_getView() = host.get()?.let { view.get(it) as View? }
        private fun toolbarView() = host.get()?.takeIf(toolbar.declaringClass::isInstance)?.let { toolbar.invoke(it) }
        override fun patch_getTabsBar() = toolbarView()?.let { tabs.invoke(it) as View? }
        override fun patch_getTabsBarContainer() = toolbarView()?.let { container.invoke(it) as View? }
    }

    class Browse(page: Any) : Page(page), NavigationBar.BrowsePage, Pages.PanelsPage, Pages.ServerBackgroundColorPage {
        override fun patch_getBrowseId(): String? {
            val target = host.get() ?: return null
            return getId.invoke(null, endpoint.get(target) ?: return null) as String?
        }

        override fun patch_showBrowseId() = showBrowseId(patch_getBrowseId())
        override fun patch_setServerBackgroundColor() { host.get()?.let { browseColor?.invoke(it) } }

        override fun patch_registerPanels() {
            val target = host.get() ?: return
            val existing = panels.get(target) as MutableList<*>
            // The host registers and appends the given panels back into the same list.
            val saved = ArrayList(existing)
            existing.clear()
            register.invoke(target, saved)
        }
    }

    class Search(page: Any) : Page(page), NavigationBar.SearchResultsPage, Pages.SearchQueryPage,
        Pages.ServerBackgroundColorPage {
        override fun patch_showSearchResults() = showSearchResults()
        override fun patch_setServerBackgroundColor() { host.get()?.let { searchColor?.invoke(it) } }
        override fun patch_setSearchQuery() {
            val target = host.get() ?: return
            button.get(target)?.let { setQuery.invoke(it, query.get(target)) }
        }
    }

    class Shorts(page: Any) : Page(page), Pages.ShortsPaneFragment

    return { page ->
        adapters.getOrPut(page) {
            when {
                browseType.isInstance(page) -> Browse(page)
                searchType.isInstance(page) -> Search(page)
                shortsType.isInstance(page) -> Shorts(page)
                else -> Page(page)
            }
        }
    }
}

// A kept page has no second onStart/onResume. Repeat only the current-page,
// style and toolbar callbacks from those methods.
private fun PatchExecutor.restorePage(): (Any) -> Unit {
    val lifecycle = if (is_20_51_or_greater) ::toolbarResume.result else ::toolbarResumeLegacy.result
    val enabled = lifecycle.enabled.toMethod()
    val toolbar = lifecycle.provider.toField()
    val getToolbar = lifecycle.getToolbar.toMethod()
    val owner = lifecycle.lifecycle.toMethod()
    val resume = lifecycle.resume.toMethod()

    val callbacks = when {
        is_21_50_or_greater -> ::pageListeners.result
        is_21_49_or_greater -> ::pageListeners2149.result
        is_20_51_or_greater -> ::pageListenersLegacy.result
        else -> ::pageListenersBefore2051.result
    }.map { it.receiver.toField() to it.notifyPage.toMethod() }
    val holder = when {
        is_21_50_or_greater -> ::pageListenerHolder.field
        !is_20_51_or_greater -> ::pageNavigator.field
        else -> null
    }
    val style = when {
        is_21_50_or_greater -> ::pageStyle.result
        is_21_49_or_greater -> ::pageStyle2149.result
        is_20_51_or_greater -> ::pageStyleLegacy.result
        else -> ::pageStyleBefore2051.result
    }
    val updatesStyle = when {
        is_21_49_or_greater -> null
        is_20_51_or_greater -> ::usesPageStyle.method
        else -> ::usesPageStyleBefore2051.method
    }
    val provider = style.provider.toField()
    val getStyle = style.getStyle.toMethod()
    val updateStyle = style.apply.toMethod()

    return { page ->
        val source = holder?.get(page) ?: page
        for ((field, notify) in callbacks) notify.invoke(field.get(source), page)
        if (updatesStyle?.invoke(page) != false) {
            provider.get(page)?.let { updateStyle.invoke(getStyle.invoke(it), page) }
        }
        if (enabled.invoke(page) == true) {
            resume.invoke(getToolbar.invoke(toolbar.get(page)), owner.invoke(page))
        }
    }
}

internal fun PatchExecutor.skipHiddenPageListeners(adapt: (Any) -> KeptPage) {
    val (lifecycle, skip) = when {
        is_21_50_or_greater -> PaneFragmentOnStartFingerprint to ::skipPageListeners.method
        is_21_49_or_greater -> PaneFragmentOnStart2149Fingerprint to ::skipPageListeners2149.method
        is_20_51_or_greater -> PaneFragmentOnStartLegacyFingerprint to ::skipPageListenersLegacy.method
        else -> PaneFragmentOnResumeBefore2051Fingerprint to ::skipPageListenersBefore2051.method
    }
    lifecycle.hookMethod(scopedHook(skip) {
        after {
            if (!it.hasThrowable()) it.result = Pages.skipCurrentPageListeners(it.result as Boolean, adapt(outerParam.thisObject))
        }
    })
}

internal fun PatchExecutor.adaptTabsBar() {
    val layout = ::tabsLayout.field
    val tabs = ::tabsList.field
    val selected = ::selectedTab.field
    val indicator = ::indicatorTab.field
    val offset = ::indicatorOffset.field
    val clear = TabsBarClearIndicatorFingerprint.method
    val select = TabsBarShowTabSelectedFingerprint.method
    val move = TabsBarMoveIndicatorFingerprint.method
    val listeners = TabsBarClearTabsFingerprint.declaredClass.declaredFields.filter {
        Modifier.isPublic(it.modifiers) && !Modifier.isStatic(it.modifiers) && !Modifier.isFinal(it.modifiers) &&
            !it.type.isPrimitive && !it.type.isArray && it != layout && it != tabs
    }
    Pages.setTabsBarAdapter { view ->
        object : Pages.TabsBar {
            override fun patch_clearTabs() { clear.invoke(view) }
            @Suppress("UNCHECKED_CAST")
            override fun patch_getTabs() = tabs.get(view) as MutableList<View>
            override fun patch_addTab(tab: View) {
                patch_getTabs().add(tab)
                (layout.get(view) as ViewGroup).addView(tab)
            }
            override fun patch_getSelectedTab() = selected.getInt(view)
            override fun patch_selectTab(index: Int) {
                if (index < 0) return
                selected.setInt(view, index)
                select.invoke(view, index, true)
            }
            override fun patch_getIndicatorTab() = indicator.getInt(view)
            override fun patch_getIndicatorOffset() = offset.getFloat(view)
            override fun patch_moveIndicator(tab: Int, position: Float) { move.invoke(view, tab, position, true) }
            override fun patch_getListeners() = Array(listeners.size) { listeners[it].get(view) }
            override fun patch_setListeners(values: Array<out Any?>) {
                listeners.forEachIndexed { i, field -> field.set(view, values[i]) }
            }
        }
    }
}
