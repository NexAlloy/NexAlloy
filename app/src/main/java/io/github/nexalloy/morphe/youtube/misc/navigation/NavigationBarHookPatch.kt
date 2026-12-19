package io.github.nexalloy.morphe.youtube.misc.navigation

import android.graphics.drawable.Drawable
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import app.morphe.extension.shared.ResourceType
import app.morphe.extension.shared.ResourceUtils
import app.morphe.extension.shared.Utils
import app.morphe.extension.youtube.patches.VersionCheckPatch
import app.morphe.extension.youtube.shared.NavigationBar
import io.github.nexalloy.ScopedHook
import io.github.nexalloy.createProxy
import io.github.nexalloy.enumValueOf
import io.github.nexalloy.morphe.youtube.misc.backgesture.addBackPressedHook
import io.github.nexalloy.morphe.youtube.misc.backgesture.addPredictiveBackGestureHook
import io.github.nexalloy.morphe.youtube.misc.backgesture.backGesturePatch
import io.github.nexalloy.morphe.youtube.misc.playertype.PlayerTypeHook
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_20_28_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_35_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_43_or_greater
import io.github.nexalloy.morphe.youtube.shared.ActionBarSearchResultsFingerprint
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook
import org.luckypray.dexkit.wrap.DexMethod

private val navigationButtonCreatedHooks = mutableListOf<(NavigationBar.NavigationButton, View) -> Unit>()
private val searchViewHooks = mutableListOf<(Any, View?) -> Unit>()
private val bottomBarContainerHooks = mutableListOf<(View) -> Unit>()
private val browseResponseTabsHooks = mutableListOf<(List<Any>) -> List<Any>>()

/**
 * Calls the extension method with the tab protos of every browse response, before the tabs are
 * converted to the tabs that are shown. The tabs that are removed from the list are not shown.
 * Only for YouTube 21.35 and newer.
 *
 * @param hook Extension method with a List parameter, that returns the List of tabs to show.
 */
fun addBrowseResponseTabsHook(hook: (List<Any>) -> List<Any>) {
    browseResponseTabsHooks.add(hook)
}

/**
 * Calls the extension method with the page and the view it returns when the search page,
 * where the query is typed, creates its view. The search page is made again every time it is opened.
 *
 * @param hook Receives the page and its view. The view can be null.
 */
fun addSearchViewHook(hook: (Any, View?) -> Unit) {
    searchViewHooks.add(hook)
}

fun addBottomBarContainerHook(hook: (View) -> Unit) {
    bottomBarContainerHooks.add(hook)
}

fun hookNavigationButtonCreated(hook: (button: NavigationBar.NavigationButton, view: View) -> Unit) {
    navigationButtonCreatedHooks.add(hook)
}

fun onNavigationTabCreated(button: NavigationBar.NavigationButton, tabView: View) {
    navigationButtonCreatedHooks.forEach { it(button, tabView) }
}

val NavigationBarHook = patch(
    description = "Hooks the active navigation or search bar.",
) {
    dependsOn(
        backGesturePatch,
        PlayerTypeHook, // Required to detect the search bar in all situations.
        VersionCheck
    )

    // Hook the current navigation bar enum value. Note, the 'You' tab does not have an enum value.
    InitializeButtonsFingerprint.hookMethod(scopedHook(::getNavigationEnumMethod.member) {
        after { if (!it.hasThrowable()) NavigationBar.setLastAppNavigationEnum(it.result as Enum<*>?) }
    })

    if (is_21_35_or_greater) {
        BrowseResponseTabsFingerprint.hookMethod(scopedHook(::browseResponseTabsStreamMethod.method) {
            before {
                if (innerDepth != 0 || browseResponseTabsHooks.isEmpty()) return@before
                @Suppress("UNCHECKED_CAST")
                val tabs = it.args[0] as? List<Any> ?: return@before
                it.args[0] = browseResponseTabsHooks.fold(tabs) { currentTabs, hook -> hook(currentTabs) }
            }
        })
    }

    // Hook the creation of navigation tab views.
    // NexAlloy: the drawable and integer factories delegate to the styled factory. Report only
    // the outer call from InitializeButtons, which owns the pending navigation enum.
    val tabCreation = ScopedHook()
    fun hookTabFactory(factory: java.lang.reflect.Member, loaded: (View) -> Unit) {
        tabCreation.hookInnerMethod(factory, {}, {
            if (innerDepth == 0 && !it.hasThrowable()) loaded(it.result as View)
        })
    }
    if (!is_21_43_or_greater) {
        hookTabFactory(PivotBarButtonsCreateDrawableViewFingerprint.member, NavigationBar::navigationTabLoaded)
    }
    if (!is_20_28_or_greater) {
        hookTabFactory(PivotBarButtonsCreateResourceIntViewFingerprint.member, NavigationBar::navigationTabLoaded)
    }
    hookTabFactory(PivotBarButtonsCreateResourceStyledViewFingerprint.member, NavigationBar::navigationImageResourceTabLoaded)
    InitializeButtonsFingerprint.hookMethod(tabCreation)

    InitializeBottomBarContainerFingerprint.hookMethod(scopedHook(
        ::bottomBarContainerListenerMethod.method
    ) {
        val bottomBarContainerId = ResourceUtils.getIdIdentifier("bottom_bar_container")
        before {
            val container = it.thisObject as View
            if (innerDepth == 0 && container.id == bottomBarContainerId) {
                bottomBarContainerHooks.forEach { hook -> hook(container) }
            }
        }
    })

    // Hook the selected navigation tab.
    PivotBarButtonsViewSetSelectedFingerprint.hookMethod(scopedHook(::pivotBarButtonsViewSetSelectedSubFingerprint.member) {
        after {
            // setSelected dispatches to child views. Only the outer call belongs to the tab.
            if (innerDepth == 0 && !it.hasThrowable()) {
                NavigationBar.navigationTabSelected(it.thisObject as View, it.args[0] as Boolean)
            }
        }
    })

    // Hook the selected tab of pages with tabs. Needed to detect the Subscriptions tab
    // at the top of Home, with the A/B layout that moves Subscriptions from the navigation bar.
    if (is_21_35_or_greater) {
        // NexAlloy: read the identifier at the call immediately after the field read.
        TabListControllerTabSelectedFingerprint.hookMethod(scopedHook(::selectedBrowseTabIdentifierMethod.method) {
            before {
                if (innerDepth == 0) NavigationBar.browseTabSelected(outerParam.thisObject, it.args[0] as String?)
            }
        })
    }

    // Hook onto navigation bar touches. Needed to detect a tap on the selected
    // navigation button closes the search, as the button is not selected again,
    // and to keep the navigation bar the replaced raw coordinates below are relative to.
    PivotBarDispatchTouchEventFingerprint.hookMethod {
        before {
            NavigationBar.navigationBarTouched(it.thisObject as View, it.args[0] as MotionEvent)
        }
    }

    // The navigation bar finds the button under a touch from the raw coordinates of the touch,
    // which are wrong in a scaled window, such as the floating window of some devices.
    // Replace them with coordinates found from the touch relative to the navigation bar.
    // NexAlloy: only intercept reads of the gesture's own event.
    val gestures = listOf(
        PivotBarGestureSingleTapUpFingerprint, PivotBarGestureShowPressFingerprint,
        PivotBarLongPressButtonFingerprint, PivotBarDispatchScrollFingerprint
    )
    for ((axis, coordinate) in listOf("getRawX" to NavigationBar::getTouchRawX, "getRawY" to NavigationBar::getTouchRawY)) {
        val raw = MotionEvent::class.java.getMethod(axis)
        val hook = scopedHook(raw) {
            before {
                if (innerDepth == 0 && it.thisObject === outerParam.args[0]) {
                    it.result = coordinate(it.thisObject as MotionEvent)
                }
            }
        }
        gestures.forEach { it.hookMethod(hook) }
    }

    SearchFragmentOnCreateViewFingerprint.hookMethod {
        after {
            if (!it.hasThrowable()) searchViewHooks.forEach { hook -> hook(it.thisObject, it.result as View?) }
        }
    }

    // Hook onto back button pressed.  Needed to fix race problem with
    // Litho filtering based on navigation tab before the tab is updated.
    addBackPressedHook(NavigationBar::onBackPressed)
    addPredictiveBackGestureHook(NavigationBar::onBackInvoked)

    // Hook the search bar.
    // Two different layouts are used at the hooked code.
    // Insert before the first ViewGroup method call after inflating,
    // so this works regardless which layout is used.
    ActionBarSearchResultsFingerprint.hookMethod(scopedHook(
        View::class.java.getMethod("setLayoutDirection", Int::class.javaPrimitiveType)
    ) {
        before { if (innerDepth == 0) NavigationBar.searchBarResultsViewLoaded(it.thisObject as View) }
    })

    // Hook the back button visibility.
    ToolbarLayoutFingerprint.hookMethod(scopedHook(DexMethod("Landroid/view/ViewGroup;->findViewById(I)Landroid/view/View;").toMember()) {
        val appCompatToolbarClass =
            classLoader.loadClass(AppCompatToolbarBackButtonFingerprint.dexMethod.className)
        val getNavigationIcon = AppCompatToolbarBackButtonFingerprint.method
        val toolbarContainerId = toolbarContainerId
        after {
            if (it.args[0] != toolbarContainerId) return@after
            val layout = it.result as FrameLayout
            val toolbar = Utils.getChildView<View>(
                layout, false
            ) { it: View -> appCompatToolbarClass.isAssignableFrom(it.javaClass) }
            NavigationBar.setToolbar(toolbar.createProxy { impl ->
                NavigationBar.AppCompatToolbarPatchInterface {
                    getNavigationIcon(impl.get()) as Drawable?
                }
            })
        }
    })

    // Fix YT bug of notification tab missing the filled icon.
    val tabActivityCairo = ::navigationEnumClass.clazz.enumValueOf("TAB_ACTIVITY_CAIRO")
    if (tabActivityCairo != null) {
        ::getNavIconResIdFingerprint.dexMethodList.forEach {
            it.hookMethod {
                val fillBellCairoBlack = ResourceUtils.getIdentifier(
                    ResourceType.DRAWABLE,
                    if (VersionCheckPatch.IS_20_31_OR_GREATER)
                        "yt_fill_experimental_bell_vd_theme_24"
                    else
                        "morphe_fill_bell_cairo_black_24"
                )
                after {
                    val navEnum = it.args[0] as Enum<*>
                    val selected = it.args[1] as Boolean
                    if (navEnum == tabActivityCairo && selected)
                        it.result = fillBellCairoBlack
                }
            }
        }
    }
}
