package io.github.nexalloy.morphe.youtube.layout.buttons.navigation

import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import android.util.Pair as AndroidPair
import android.view.MenuItem
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import app.morphe.extension.shared.innertube.BrowseResponseOuterClass.BrowseTab
import app.morphe.extension.shared.innertube.BrowseResponseOuterClass.TabRenderer
import app.morphe.extension.shared.innertube.GuideResponseOuterClass.ButtonRenderer
import app.morphe.extension.shared.innertube.GuideResponseOuterClass.Buttons
import app.morphe.extension.shared.innertube.GuideResponseOuterClass.PivotBarIconOnlyItemRendererBytes
import app.morphe.extension.shared.innertube.GuideResponseOuterClass.PivotBarItemBytes
import app.morphe.extension.shared.innertube.GuideResponseOuterClass.PivotBarItemRenderer
import app.morphe.extension.youtube.patches.ClassicSubscriptionsLayoutPatch
import app.morphe.extension.youtube.patches.CommandRouterPatch
import app.morphe.extension.youtube.patches.NavigationBarPatch
import app.morphe.extension.youtube.patches.NavigationBarPatch.NavigationBarStyle
import app.morphe.extension.youtube.settings.Settings
import app.morphe.extension.youtube.settings.preference.NavigationButtonsOrderPreference
import app.morphe.extension.youtube.settings.preference.YouTubeGlassNavigationBarPreference
import com.google.protobuf.MessageLite
import de.robv.android.xposed.XposedBridge
import io.github.libxposed.api.XposedInterface
import io.github.nexalloy.HookDsl
import io.github.nexalloy.IScopedHookCallback
import io.github.nexalloy.boundProxy
import io.github.nexalloy.callMethod
import io.github.nexalloy.callStaticMethod
import io.github.nexalloy.createProxy
import io.github.nexalloy.hookMethod
import io.github.nexalloy.morphe.setExtensionIsPatchIncluded
import io.github.nexalloy.morphe.shared.misc.proto.hookElement
import io.github.nexalloy.morphe.shared.misc.proto.parseWithRegistry
import io.github.nexalloy.morphe.shared.misc.settings.preference.BasePreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.ListPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.NonInteractivePreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceCategory
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceScreenPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceScreenPreference.Sorting
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.youtube.insertLiteralOverride
import io.github.nexalloy.morphe.youtube.layout.hide.general.ToolbarMenuItemSetShowAsActionFingerprint
import io.github.nexalloy.morphe.youtube.layout.hide.shorts.ShortsPlayerViewCreatedFingerprint
import io.github.nexalloy.morphe.youtube.misc.auth.authHookPatch
import io.github.nexalloy.morphe.youtube.misc.commandrouter.CommandRouterExecuteCommandFingerprint
import io.github.nexalloy.morphe.youtube.misc.commandrouter.commandRouterHookPatch
import io.github.nexalloy.morphe.youtube.misc.contexthook.Endpoint
import io.github.nexalloy.morphe.youtube.misc.contexthook.addOSNameHook
import io.github.nexalloy.morphe.youtube.misc.contexthook.clientContextHookPatch
import io.github.nexalloy.morphe.youtube.misc.fix.padding.fixPagePaddingPatch
import io.github.nexalloy.morphe.youtube.misc.fix.padding.searchResultsListBottomPaddingFingerprint
import io.github.nexalloy.morphe.youtube.misc.fix.padding.searchResultsSetPadding
import io.github.nexalloy.morphe.youtube.misc.fix.videoactionbar.ProtobufListMakeImmutableFingerprint
import io.github.nexalloy.morphe.youtube.misc.fix.videoactionbar.protobufListMutableCopyMethod
import io.github.nexalloy.morphe.youtube.misc.navigation.NavigationBarHook
import io.github.nexalloy.morphe.youtube.misc.navigation.PivotBarDispatchTouchEventFingerprint
import io.github.nexalloy.morphe.youtube.misc.navigation.addBottomBarContainerHook
import io.github.nexalloy.morphe.youtube.misc.navigation.addBrowseResponseTabsHook
import io.github.nexalloy.morphe.youtube.misc.navigation.hookNavigationButtonCreated
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_20_31_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_07_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_20_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_23_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_33_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_35_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_45_or_greater
import io.github.nexalloy.morphe.youtube.misc.proto.elementProtoParserHookPatch
import io.github.nexalloy.morphe.youtube.misc.settings.PreferenceScreen
import io.github.nexalloy.morphe.youtube.misc.toolbar.ToolBarButtonFingerprint
import io.github.nexalloy.morphe.youtube.misc.toolbar.hookToolBar
import io.github.nexalloy.morphe.youtube.misc.toolbar.toolBarHookPatch
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.util.WeakHashMap
import org.luckypray.dexkit.wrap.DexMethod

private lateinit var navigationBarPaddingField: Field
private lateinit var navigationBarUpdateHeightMethod: Method
private lateinit var pivotBarRendererClass: Class<*>
private lateinit var pivotBarIconOnlyRendererClass: Class<*>
private lateinit var pivotBarMessageField: Field
private lateinit var pivotBarItemBuilder: (ByteArray) -> Any?

fun buildPivotBarItem(bytes: ByteArray): Any? = pivotBarItemBuilder(bytes)

fun isPivotBar(view: View?): Boolean = navigationBarPaddingField.declaringClass.isInstance(view)

fun getNavigationBarSystemButtonsRoom(view: View): Int = navigationBarPaddingField.getInt(view)

fun setNavigationBarSystemButtonsRoom(view: View, room: Int) {
    navigationBarPaddingField.setInt(view, room)
    navigationBarUpdateHeightMethod.invoke(view)
}

fun getBrowseTabRenderer(tab: Any): TabRenderer =
    BrowseTab.parseFrom(tab.callMethod("toByteArray") as ByteArray).tabRenderer

fun getPivotBarItemProto(item: Any): PivotBarItemBytes =
    PivotBarItemBytes.parseFrom(item.callMethod("toByteArray") as ByteArray)

fun getPivotBarItemRenderer(item: Any): PivotBarItemRenderer? {
    val message = pivotBarMessageField.get(item)
    if (pivotBarRendererClass.isInstance(message)) {
        return PivotBarItemRenderer.parseFrom(message!!.callMethod("toByteArray") as ByteArray)
    }
    return null
}

fun getPivotBarIconOnlyItemRenderer(item: Any): PivotBarIconOnlyItemRendererBytes? {
    val message = pivotBarMessageField.get(item)
    if (pivotBarIconOnlyRendererClass.isInstance(message)) {
        return PivotBarIconOnlyItemRendererBytes.parseFrom(message!!.callMethod("toByteArray") as ByteArray)
    }
    return null
}

val NavigationBar = patch(
    name = "Navigation bar",
    description = "Adds options to hide and change the bottom navigation bar (such as the Shorts button) "
            + "and the upper navigation toolbar.",
) {
    dependsOn(
        fixPagePaddingPatch,
        NavigationBarHook,
        VersionCheck,
        clientContextHookPatch,
        toolBarHookPatch,
        elementProtoParserHookPatch,
        authHookPatch,
        commandRouterHookPatch,
    )

    val buttonPreferences = setOf(
        SwitchPreference("morphe_hide_home_button"),
        SwitchPreference("morphe_hide_shorts_button"),
        SwitchPreference("morphe_hide_create_button"),
        SwitchPreference("morphe_hide_subscriptions_button"),
        SwitchPreference("morphe_hide_notifications_button"),
        // TODO: Provide another settings entry before allowing users to hide the You tab.
        // SwitchPreference("morphe_hide_you_button"),
        SwitchPreference("morphe_move_you_button_to_toolbar", summary = true),
        ListPreference("morphe_you_tab_icon"),
        // TODO: Hook the search query view before exposing the search button.
        // SwitchPreference("morphe_show_search_button"),
        SwitchPreference("morphe_show_watch_later_button"),
        SwitchPreference("morphe_show_downloads_button"),
        SwitchPreference("morphe_show_history_button"),
        // TODO: Hook Settings and You button touches for the account switcher.
        // settingsButtonPreference("morphe_settings_button"),
        // SwitchPreference("morphe_you_button_account_switcher", summary = true),
        NonInteractivePreference(
            "morphe_navigation_buttons_order",
            tag = NavigationButtonsOrderPreference::class.java,
            selectable = true
        ),
        SwitchPreference("morphe_swap_create_with_notifications_button", summary = true)
    )

    val appearancePreferences = mutableSetOf<BasePreference>(
        // SwitchPreference("morphe_hide_navigation_bar"),
        SwitchPreference("morphe_narrow_navigation_buttons", summary = true),
        SwitchPreference("morphe_hide_navigation_button_labels")
    )
    if (is_21_35_or_greater) {
        appearancePreferences += SwitchPreference("morphe_disable_toolbar_navigation_tabs", summary = true)
    }
    appearancePreferences += listOf(
        SwitchPreference("morphe_hide_navigation_new_content_dot"),
        SwitchPreference("morphe_navigation_bar_animations", summary = true),
        // ListPreference("morphe_navigation_bar_style")
    )
    if (is_20_31_or_greater) {
        appearancePreferences += SwitchPreference("morphe_disable_auto_hide_navigation_bar", summary = true)
    }

    // TODO: Port the glass style measurement, translation, padding and tint bridges.
    // val glassPreferences = setOf(
    //     SwitchPreference("morphe_navigation_bar_glass", summary = true),
    //     seekBarPreference("morphe_navigation_bar_glass_opacity", titleKey = "morphe_glass_opacity_title"),
    //     SwitchPreference("morphe_navigation_bar_glass_round", summary = true),
    //     SwitchPreference("morphe_navigation_bar_glass_edge", summary = true),
    //     SwitchPreference("morphe_navigation_bar_glass_edge_match_player", summary = true),
    //     seekBarPreference("morphe_navigation_bar_glass_bottom_margin"),
    //     // Height, width and button spacing, with a preview.
    //     NonInteractivePreference(
    //         key = "morphe_navigation_bar_glass_height",
    //         titleKey = "morphe_navigation_bar_glass_size_title",
    //         summaryKey = "morphe_navigation_bar_glass_size_summary",
    //         tag = YouTubeGlassNavigationBarPreference::class.java,
    //         selectable = true
    //     )
    // )

    PreferenceScreen.NAVIGATION.addPreferences(
        PreferenceScreenPreference(
            key = "morphe_navigation_bar_screen",
            sorting = Sorting.UNSORTED,
            preferences = setOf(
                PreferenceCategory(
                    key = "morphe_navigation_bar_buttons_category",
                    titleKey = "morphe_buttons_category_title",
                    sorting = Sorting.UNSORTED,
                    preferences = buttonPreferences
                ),
                PreferenceCategory(
                    key = "morphe_navigation_bar_appearance_category",
                    titleKey = "morphe_appearance_title",
                    sorting = Sorting.UNSORTED,
                    preferences = appearancePreferences
                ),
                // PreferenceCategory(
                //     key = "morphe_navigation_bar_glass_category",
                //     titleKey = "morphe_glass_category_title",
                //     sorting = Sorting.UNSORTED,
                //     preferences = glassPreferences
                // )
            )
        )
    )

    // Swap create with notifications button.
    addOSNameHook(
        Endpoint.GUIDE,
        NavigationBarPatch::swapCreateWithNotificationButton
    )
    setExtensionIsPatchIncluded(NavigationBarPatch::class.java)

    // Hide navigation button labels.
    CreatePivotBarFingerprint.hookMethod(scopedHook(DexMethod("Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V").toMethod()) {
        before { param ->
            NavigationBarPatch.hideNavigationButtonLabels(param.thisObject as TextView)
        }
    })

    // Hook navigation button created, in order to hide them.
    hookNavigationButtonCreated(NavigationBarPatch::navigationTabCreated)

    // Select the added Downloads button instead of 'You' for the page it opens.
    val getEndpoint = ::pageNavigationEndpoint.method
    PagePivotIdentifierFingerprint.hookMethod {
        after {
            if (it.hasThrowable()) return@after
            val selected = it.result ?: return@after
            val pivot = selected.callMethod("orElse", null) as? String ?: return@after
            if (pivot != "FElibrary") return@after
            val endpoint = getEndpoint.invoke(it.args[0]) ?: return@after
            val replacement = NavigationBarPatch.getDownloadsPivotIdentifier(
                pivot, endpoint.callMethod("toByteArray") as ByteArray
            )
            if (replacement != pivot) it.result = selected.javaClass.callStaticMethod("of", replacement)
        }
    }

    // The app has no selected icon for some icons that the added buttons use.
    @Suppress("UNCHECKED_CAST")
    val icons = ::selectedNavigationIcons.field.get(null) as MutableMap<Enum<*>, Int>
    NavigationBarPatch.setSelectedNavigationIcons(
        icons,
        ::watchLaterIcon.field.get(null) as Enum<*>,
        ::downloadsIcon.field.get(null) as Enum<*>,
        ::historyIcon.field.get(null) as Enum<*>
    )

    // TODO Hide navigation bar

    // region Translucent navigation bar

    // Turning on the feature flags of the translucent navigation bar, and the fixes for what
    // they break. Every fix checks that the flags are turned on by this patch, so the fixes do
    // nothing if the flags are left to the account, as with the default navigation bar style.
    insertLiteralOverride(45630927L, NavigationBarPatch::useTranslucentNavigationBarBackground)
    insertLiteralOverride(45632194L, NavigationBarPatch::useTranslucentNavigationBar)
    insertLiteralOverride(45631257L, NavigationBarPatch::useFeedBehindNavigationBar)
    insertLiteralOverride(45633329L, NavigationBarPatch::useTranslucentNavigationBarStyle)

    // Transparent and opaque styles omit the blur, which can crash Android 12 and 13.
    if (Build.VERSION.SDK_INT >= 29) {
        // 21.45+ can reuse a recording until the layout changes. Refresh it when the bar slides
        // or, on Android 12 and 13, when the views under the bar change.
        if (is_21_45_or_greater) {
            val recorded = ::navigationBarBlurRecordedField.field
            NavigationBarBlurDrawFingerprint.hookMethod {
                before {
                    val blur = it.thisObject as Drawable
                    if (!NavigationBarPatch.useRecordedNavigationBarBlur(blur, recorded.getBoolean(blur))) {
                        recorded.setBoolean(blur, false)
                    }
                }
            }
        }
        // NexAlloy: on Android 14+ the default and translucent styles always
        // pass the hardware acceleration check through. Style changes restart the app.
        val style = Settings.NAVIGATION_BAR_STYLE.get()
        if (Build.VERSION.SDK_INT < 34 || style == NavigationBarStyle.TRANSPARENT || style == NavigationBarStyle.OPAQUE) {
            val canvases = listOf(
                Canvas::class.java,
                Class.forName("android.graphics.RecordingCanvas")
            )
            canvases.map { it.getMethod("isHardwareAccelerated") }.distinct().forEach { hardwareAccelerated ->
                NavigationBarBlurDrawFingerprint.hookMethod(scopedHook(hardwareAccelerated) {
                    after {
                        it.result = NavigationBarPatch.useNavigationBarBlur(it.result as Boolean)
                    }
                })
            }
        }
    }

    // With the keyboard open, the bottom inset also holds the keyboard, so the bar covering
    // the system navigation buttons grows as tall as the keyboard and covers the page.
    // The padding is first stored in a field of the bar, and the same register is then passed
    // to setPadding. Some targets set it in two places.
    val paddingField = ::navigationBarBottomPaddingField.field.also { navigationBarPaddingField = it }
    navigationBarUpdateHeightMethod = ::navigationBarRelayoutMethods.dexMethodList.single().toMethod()
    val updateHeight: HookDsl<IScopedHookCallback>.() -> Unit = {
        before {
            if (innerDepth == 0 && paddingField.declaringClass.isInstance(it.thisObject)) {
                val view = it.thisObject as View
                paddingField.setInt(view, NavigationBarPatch.getNavigationBarBottomPadding(view, paddingField.getInt(view)))
            }
        }
    }
    val updatePadding: HookDsl<IScopedHookCallback>.() -> Unit = {
        before {
            if (innerDepth == 0 && paddingField.declaringClass.isInstance(it.thisObject)) {
                it.args[3] = NavigationBarPatch.getNavigationBarBottomPadding(it.thisObject as View, it.args[3] as Int)
            }
        }
    }
    val setPadding = paddingField.declaringClass.getMethod(
        "setPadding", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType,
        Int::class.javaPrimitiveType, Int::class.javaPrimitiveType
    )
    val paddingHooks = (::navigationBarRelayoutMethods.dexMethodList.map {
        it.toMethod() to updateHeight
    } + (setPadding to updatePadding)).toTypedArray()
    ::navigationBarBottomPaddingMethods.dexMethodList.forEach {
        it.toMethod().hookMethod(scopedHook(*paddingHooks))
    }

    // With the bar covering the system navigation buttons, a flag adds the navigation bar height
    // below the bar fixed at the bottom of some pages, such as the reply bar of the comment
    // replies, so an empty band is left between them.
    if (is_21_07_or_greater) {
        insertLiteralOverride(45752241L, NavigationBarPatch::useFixedBottomBarRoom)
    }

    // The slim status bar ("No connection", "Back online") is laid out below the bar covering
    // the system navigation buttons, so the buttons cover it. The room for the buttons is moved
    // below it while it is shown.
    addBottomBarContainerHook(NavigationBarPatch::watchSlimStatusBar)

    // When the search results page is laid out behind the navigation bar, its list is set to draw into
    // its padding, and the padding is set later, once the window insets are known. If the list
    // is refreshed in between, as when coming back from the Shorts player, it's set to clip to
    // its padding again, so the bottom padding is left as an empty band between the feed and
    // the navigation bar. The list is set to draw into its padding again with the padding.
    searchResultsListBottomPaddingFingerprint().hookMethod(scopedHook(searchResultsSetPadding().method) {
        after {
            if (innerDepth == 0 && NavigationBarPatch.isTranslucentNavigationBarBackgroundForced()) {
                (it.thisObject as ViewGroup).clipToPadding = false
            }
        }
    })

    // https://github.com/MorpheApp/morphe-patches/issues/5911
    // On a page with two panes, such as the subscriptions on a tablet, the pane on the side is given
    // the room for the navigation bar as bottom padding, so its list ends above the bar, and the room
    // beside the bar is left empty. The room is given to the list instead, which draws into its padding,
    // as the feed beside it. The pane is given no bottom padding when it is moved above the feed,
    // so every padding of the pane set here is handed to the extension.
    // TODO Hook the side pane's bottom padding.

    // endregion

    // With the translucent navigation bar, the navigation bar makes room for the system
    // navigation buttons. If the navigation bar is hidden in the Shorts player, nothing makes
    // that room, so the Shorts player makes it itself. The first parameter is the layout
    // of the Shorts player fragment.
    ShortsPlayerViewCreatedFingerprint.hookMethod {
        before { NavigationBarPatch.setShortsPlayerBottomInset(it.args[0] as View) }
    }
    // The height of the navigation bar is passed to the object that reserves that room below
    // the Shorts player, right after the view. Other patches can change the height after
    // it's read, so the room is replaced where it's passed.
    val reserveRoom = ::shortsBottomRoomConstructor.constructor
    val heightParameter = reserveRoom.parameterTypes.toList().zipWithNext().indexOfFirst { (view, height) ->
        view == View::class.java && height == Int::class.javaPrimitiveType
    } + 1
    ShortsPlayerViewCreatedFingerprint.hookMethod(scopedHook(reserveRoom) {
        before {
            it.args[heightParameter] = NavigationBarPatch.getShortsPlayerBottomRoom(it.args[heightParameter] as Int)
        }
    })

    // TODO Paint over the translucent status bar and navigation bar

    // Animated navigation tabs.
    insertLiteralOverride(45680008L, NavigationBarPatch::useAnimatedNavigationButtons)

    // Narrow navigation buttons.
    listOf(
        PivotBarChangedFingerprint to ::pivotBarChangedNarrowButtonMethod.method,
        PivotBarStyleFingerprint to ::pivotBarStyleNarrowButtonMethod.method
    ).forEach { (fingerprint, target) ->
        fingerprint.hookMethod(scopedHook(target) {
            after {
                if (innerDepth == 0 && !it.hasThrowable()) {
                    it.result = NavigationBarPatch.enableNarrowNavigationButton(it.result as Boolean)
                }
            }
        })
    }

    if (is_20_31_or_greater) {
        AutoHideNavigationBarOnFeedScrollingFingerprint.hookMethod(scopedHook(::feedScrollBehaviorMethod.method) {
            after { it.result = NavigationBarPatch.getFeedScrollNavigationBarBehavior() }
        })
        if (!is_21_20_or_greater) {
            insertLiteralOverride(45677535L, NavigationBarPatch::useAutoHideNavigationBarFlag)
        }
        addBottomBarContainerHook(NavigationBarPatch::hideNavigationBar)
        ListScrolledFingerprint.hookMethod {
            before { NavigationBarPatch.onListScrolled(it.thisObject as View, it.args[1] as Int) }
        }
        val setHeight = SetBottomUiHeightFingerprint.method
        val adapters = WeakHashMap<Any, NavigationBarPatch.BottomUiHeightsAccess>()
        setHeight.hookMethod {
            before {
                val adapter = adapters.getOrPut(it.thisObject) {
                    it.thisObject.createProxy { reference ->
                        NavigationBarPatch.BottomUiHeightsAccess { view, height ->
                            reference.get()?.let { host ->
                                XposedBridge.invokeOriginalMethod(setHeight, host, arrayOf<Any>(view, height))
                            }
                        }
                    }
                }
                it.args[1] = NavigationBarPatch.getBottomUiHeight(adapter, it.args[0] as Enum<*>, it.args[1] as Int)
            }
        }

        // The AI search results hide the navigation bar through the controllers whatever the page sets.
        // If the page is closed while they hide the bar, they also ignore the call to show it again,
        // and the bar stays hidden in all pages, whatever is scrolled.
        // The controllers are not called, and the header of the page still follows the scroll.
        if (is_21_33_or_greater) {
            val skipHide: HookDsl<IScopedHookCallback>.() -> Unit = { before { it.result = null } }
            val controllers = ::searchScrollHideControllerMethods.dexMethodList.map { it.toMethod() } +
                    ::searchScrollNewControllerMethod.method
            SearchResultsAutoHideNavigationBarFingerprint.hookMethod(scopedHook(
                *controllers.map { it to skipHide }.toTypedArray()
            ))
        }

        // Dismissing the miniplayer moves the navigation bar out of the screen, and the app does not always
        // move it back, as it believes the bar did not move. Then the bar stays out of the screen in all pages.
        if (is_21_23_or_greater) {
            ::autoHideNavigationBarOnDismissMiniplayerMethods.dexMethodList.forEach { method ->
                method.hookMethod { before { it.result = null } }
            }
        }
    }

    //
    // Clear search when opened
    //

    // Applies to the search page opened from any button, not only the navigation bar,
    // so it is not in the navigation bar screen.
    PreferenceScreen.NAVIGATION.addPreferences(
        SwitchPreference("morphe_clear_search_on_open", summary = true)
    )
    SearchFragmentOnCreateFingerprint.hookMethod(scopedHook(
        Bundle::class.java.getMethod("getString", String::class.java, String::class.java)
    ) {
        after {
            if (!it.hasThrowable() && it.args[0] == "query") {
                it.result = NavigationBarPatch.getOpenedSearchQuery(it.result as String?)
            }
        }
    })

    //
    // Navigation search and settings button
    //
    // TODO: Hook the search query view.
    pivotBarRendererClass = ::pivotBarItemRendererClass.clazz
    pivotBarIconOnlyRendererClass = ::pivotBarIconOnlyItemRendererClass.clazz
    pivotBarMessageField = ::pivotBarItemMessageField.field
    val parse = parseWithRegistry()
    val itemDefault = checkNotNull(::pivotBarItemDefaultInstance.field.get(null))
    val renderItem = PivotBarRendererFingerprint.method
    pivotBarItemBuilder = { bytes ->
        // The endpoints are extensions, which are lost if parsed without the registry.
        val proto = parse(itemDefault, bytes)
        // Use the host factory without re-entering the Home button hook.
        XposedBridge.invokeOriginalMethod(renderItem, null, arrayOf(proto))!!.callMethod("orElse", null)
    }

    renderItem.hookMethod {
        // Disable the A/B layout with navigation buttons without labels.
        before {
            ClassicSubscriptionsLayoutPatch.convertIconOnlyPivotBarItem(it.args[0])?.let { bytes ->
                it.args[0] = parse(itemDefault, bytes)
            }
        }
        after {
            if (it.hasThrowable() || !NavigationBarPatch.hasAdditionalNavigationButtons()) return@after
            val item = it.result?.callMethod("orElse", null) ?: return@after
            getPivotBarItemRenderer(item)?.let(NavigationBarPatch::createPivotBarItems)
                ?: getPivotBarIconOnlyItemRenderer(item)?.let(NavigationBarPatch::createIconOnlyPivotBarItems)
        }
    }

    // The navigation bar handles the touches of its buttons itself, so the long press
    // of the Settings and 'You' buttons is found from the touches of the navigation bar.
    // The touch that ends a long press is replaced, so the button is not tapped.
    // The shared touch hook must see the replacement event, unless the extension consumes the touch.
    PivotBarDispatchTouchEventFingerprint.hookMethod {
        priority = XposedInterface.PRIORITY_DEFAULT + 1
        before {
            val event = NavigationBarPatch.navigationBarTouched(it.thisObject as View, it.args[0] as MotionEvent)
            if (event == null) it.result = true else it.args[0] = event
        }
    }

    // TODO The translucent theme hands the window a transparent color for the system navigation
    // buttons, so an opaque one is swapped in there instead of turning off the feature flag.
    // Disable the A/B layout with Subscriptions as a tab of Home.
    if (is_21_35_or_greater) {
        // Show only the selected tab of the Home and Subscriptions feeds.
        // The tab protos are filtered instead of the browse response,
        // because the response would lose the proto extensions if it's parsed again.
        addBrowseResponseTabsHook(ClassicSubscriptionsLayoutPatch::filterBrowseTabs)

        // Navigation bar used before the guide response is loaded.
        insertLiteralOverride(45780222L, ClassicSubscriptionsLayoutPatch::hideOfflineSubscriptionsButton)
    }

    //
    // Toolbar
    //

    val toolbarPreferences = mutableSetOf(
//        SwitchPreference("morphe_hide_toolbar_cast_button", titleKey = "morphe_hide_cast_button_title"),
        SwitchPreference("morphe_hide_toolbar_chat_button"),
//        SwitchPreference("morphe_hide_toolbar_companion_button"),
        SwitchPreference("morphe_hide_toolbar_create_button", titleKey = "morphe_hide_create_button_title"),
//        SwitchPreference("morphe_hide_toolbar_microphone_button"),
        SwitchPreference("morphe_hide_toolbar_notification_button", titleKey = "morphe_hide_notifications_button_title"),
//        SwitchPreference("morphe_hide_toolbar_search_button", titleKey = "morphe_hide_search_button_title"),
        // TODO: Hiding the account Settings button requires a working replacement button.
//        SwitchPreference("morphe_hide_toolbar_settings_button", summary = true),
        // settingsButtonPreference("morphe_toolbar_settings_button"),
//        NonInteractivePreference(
//            "morphe_toolbar_buttons_order",
//            tag = NavigationButtonsOrderPreference::class.java,
//            selectable = true
//        )
    )

    PreferenceScreen.NAVIGATION.addPreferences(
        PreferenceScreenPreference(
            key = "morphe_toolbar_screen",
            sorting = Sorting.UNSORTED,
            preferences = toolbarPreferences
        )
    )

    // Work on a private copy of the top bar so the cached guide keeps its original buttons.
    // Earlier versions pass the renderer and its context as a Pair.
    val buttonsField = ::toolbarButtonsField.field
    val mutableCopy = ::protobufListMutableCopyMethod.method
    val makeImmutable = ProtobufListMakeImmutableFingerprint.method
    TopBarRendererSecondaryFilterFingerprint.hookMethod {
        before { param ->
            val argument = param.args[0]
            val renderer = if (argument is AndroidPair<*, *>) argument.first else argument
            if (!buttonsField.declaringClass.isInstance(renderer)) return@before
            val buttons = buttonsField.get(renderer) as List<*>
            if (buttons.isEmpty()) return@before
            val original = buttons.map { Buttons.parseFrom(it!!.callMethod("toByteArray") as ByteArray) }
            val updated = original.toMutableList<MessageLite>()
            NavigationBarPatch.modifyToolbarButtons(updated)
            if (updated == original) return@before

            val copy = parse(renderer!!, renderer.callMethod("toByteArray") as ByteArray)
            @Suppress("UNCHECKED_CAST")
            val list = mutableCopy.invoke(null, buttons) as MutableList<Any>
            list.clear()
            for (button in updated) {
                // Keep the native messages for unmodified buttons, including unknown extensions.
                val index = original.indexOfFirst { it === button }
                list.add(if (index >= 0) buttons[index]!! else parse(buttons.first()!!, button.toByteArray()))
            }
            makeImmutable.invoke(list)
            buttonsField.set(copy, list)
            param.args[0] = if (argument is AndroidPair<*, *>) AndroidPair(copy, argument.second) else copy
        }
    }
    hookToolBar(NavigationBarPatch::setToolbarSettingsOnClickListener)

    // Some pages have their own toolbar, whose buttons are created with their renderer.
    val rendererField = ::toolbarButtonRendererField.field
    ToolBarButtonFingerprint.hookMethod(scopedHook(ToolbarMenuItemSetShowAsActionFingerprint.method) {
        after {
            if (it.hasThrowable() || it.thisObject !== outerParam.args[0]) return@after
            // Skip the host-to-module protobuf conversion when the Settings button stays visible.
            if (!NavigationBarPatch.HIDE_TOOLBAR_SETTINGS_BUTTON) return@after
            val renderer = rendererField.get(outerParam.thisObject) ?: return@after
            NavigationBarPatch.hideToolbarSettingsButton(
                it.thisObject as MenuItem, ButtonRenderer.parseFrom(renderer.callMethod("toByteArray") as ByteArray)
            )
        }
    })

    val toolbarConstructor = ::toolbarButtonConstructor.constructor
    val countIdsIndex = toolbarConstructor.parameterTypes.indexOfFirst { it == List::class.java }
    check(countIdsIndex > 0)
    val rendererIndex = countIdsIndex - 1
    toolbarConstructor.hookMethod {
        before {
            val renderer = it.args[rendererIndex] ?: return@before
            val moduleRenderer = ButtonRenderer.parseFrom(renderer.callMethod("toByteArray") as ByteArray)
            val updated = NavigationBarPatch.getToolbarButtonRenderer(moduleRenderer)
            if (updated !== moduleRenderer) {
                it.args[rendererIndex] = parse(renderer, updated.toByteArray())
            }
            @Suppress("UNCHECKED_CAST")
            val countIds = it.args[countIdsIndex] as List<String>
            it.args[countIdsIndex] = NavigationBarPatch.getToolbarButtonCountIds(updated, countIds)
        }
    }

    // The create buttons of the Android Automotive layout, which is used to swap the buttons.
    if (Settings.SWAP_CREATE_WITH_NOTIFICATIONS_BUTTON.get()) {
        CommandRouterExecuteCommandFingerprint.hookMethod {
            before {
                val router = it.thisObject.boundProxy() as? CommandRouterPatch.CommandRouter ?: return@before
                val command = it.args[0] ?: return@before
                @Suppress("UNCHECKED_CAST")
                val context = it.args[1] as Map<String, Any>?
                if (NavigationBarPatch.onCommand(router, command.callMethod("toByteArray") as ByteArray, context)) {
                    it.result = null
                }
            }
        }
    }

    // TODO: Apply custom toolbar button ordering to the guide and per-page toolbar renderers.

    hookToolBar(NavigationBarPatch::hideChatButton)
    hookElement(NavigationBarPatch::hideShortsChatButton)
    hookToolBar(NavigationBarPatch::hideCreateButton)
    hookToolBar(NavigationBarPatch::hideNotificationButton)
    hookToolBar(NavigationBarPatch::hideSearchButton)

    // Toolbar Cast button
    // TODO: Track the cast menu item, companion button and media route button visibility.

    // Hide old search button
    // TODO: Intercept the legacy MenuItem.setShowAsAction call before exposing the search setting.

    // Hide microphone button in the search bar while typing and in search results.
    // TODO: Identify the microphone separately from the clear and lens buttons.

    // Show settings button
    // TODO: Adapt the settings controller and toolbar item factory for the host protobuf types.

    // Add the Subscriptions button before the extra buttons so the order sees every button.
    val itemFactory = if (is_21_35_or_greater) PivotBarItemProtoFactoryFingerprint.method else null
    val iconLookup = if (is_21_35_or_greater) PivotBarIconTypeLookupFingerprint.method else null
    val listBuilder = PivotBarRendererListBuilderFingerprint.method
    PivotBarRendererListFingerprint.hookMethod(scopedHook(::pivotBarRendererListMethod.method) {
        after {
            if (it.hasThrowable() || innerDepth != 0 || it.args[0] !== outerParam.args[0]) return@after
            @Suppress("UNCHECKED_CAST")
            var items = it.result as? List<Any> ?: return@after
            if (itemFactory != null && iconLookup != null &&
                ClassicSubscriptionsLayoutPatch.needsSubscriptionsPivotBarItem(items)
            ) {
                // Use the host's offline navigation factory so the browse endpoint extension is set.
                val icon = iconLookup.invoke(null, ClassicSubscriptionsLayoutPatch.getSubscriptionsIconType())
                val proto = itemFactory.invoke(
                    null,
                    "FEsubscriptions",
                    ClassicSubscriptionsLayoutPatch.getSubscriptionsLabel(),
                    icon,
                    ClassicSubscriptionsLayoutPatch.isSubscriptionsIconOnly(),
                )
                val item = renderItem.invoke(null, proto)!!.callMethod("orElse", null)
                items = ClassicSubscriptionsLayoutPatch.addSubscriptionsPivotBarItem(items, item)
            }
            val updated = NavigationBarPatch.getPivotBarRendererList(items)
            // NexAlloy: the field requires the host's immutable list, not an ArrayList.
            if (updated !== it.result) it.result = listBuilder.invoke(null, updated)
        }
    })
}
