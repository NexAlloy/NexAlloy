package io.github.nexalloy.morphe.youtube.layout.feedrefresh

import io.github.nexalloy.AllowAbstract
import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.FieldReference
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.Match
import io.github.nexalloy.morphe.MethodReference
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.findMethodListDirect
import io.github.nexalloy.morphe.opcodeEnum
import kotlinx.serialization.Serializable
import org.luckypray.dexkit.DexKitBridge
import org.luckypray.dexkit.result.ClassData
import org.luckypray.dexkit.result.MethodData

internal val pageFragmentManager = findFieldDirect {
    FragmentTransactionHideFingerprint.instructionMatches[0].instruction.fieldRef!!
}

internal val transactionManager = findFieldDirect {
    FragmentTransactionHideFingerprint.instructionMatches[2].instruction.fieldRef!!
}

internal val commitActions = findFieldDirect {
    FragmentManagerCommitRunnablesFingerprint.instructionMatches[0].instruction.fieldRef!!
}

internal val pageView = findFieldDirect {
    FragmentRequireViewFingerprint.instructionMatches[0].instruction.fieldRef!!
}

internal val tabsLayout = findFieldDirect {
    TabsBarClearTabsFingerprint.instructionMatches[0].instruction.fieldRef!!
}

internal val tabsList = findFieldDirect {
    TabsBarClearTabsFingerprint.instructionMatches[2].instruction.fieldRef!!
}

internal val selectedTab = findFieldDirect {
    TabsBarClearTabsFingerprint.instructionMatches[5].instruction.fieldRef!!
}

internal val indicatorTab = findFieldDirect {
    TabsBarClearIndicatorFingerprint.instructionMatches[1].instruction.fieldRef!!
}

internal val indicatorOffset = findFieldDirect {
    TabsBarClearIndicatorFingerprint.instructionMatches[2].instruction.fieldRef!!
}

internal val pagePanels = findFieldDirect {
    BrowsePageRegisterPanelsFingerprint.instructionMatches[1].instruction.fieldRef!!
}

internal val searchButton = findFieldDirect {
    SearchResultsOnStartFingerprint.instructionMatches[0].instruction.fieldRef!!
}

internal val searchQuery = findFieldDirect {
    SearchResultsOnStartFingerprint.instructionMatches[1].instruction.fieldRef!!
}

internal val applyQuery = findMethodDirect {
    SearchResultsOnStartFingerprint.instructionMatches[2].instruction.methodRef!!
}

@get:RequireAppVersion(minVersion = "21.30.000")
internal val navigatorBackStack = findFieldDirect {
    FragmentNavigatorBackStackFingerprint.instructionMatches[1].instruction.fieldRef!!
}

@get:RequireAppVersion(minVersion = "20.51.000", maxVersion = "21.30.000")
internal val navigatorBackStackLegacy = findFieldDirect {
    FragmentNavigatorBackStackLegacyFingerprint.instructionMatches[1].instruction.fieldRef!!
}

@get:RequireAppVersion(minVersion = "21.30.000")
internal val replacePage = findMethodDirect {
    FragmentNavigatorShowPageFingerprint.instructionMatches[0].instruction.methodRef!!
}

@get:RequireAppVersion(minVersion = "20.51.000", maxVersion = "21.30.000")
internal val replacePageLegacy = findMethodDirect {
    FragmentNavigatorShowPageLegacyFingerprint.instructionMatches[1].instruction.methodRef!!
}

@get:RequireAppVersion(maxVersion = "21.50.000")
internal val replacePane = findMethodDirect {
    PaneNavigatorShowPaneFingerprint.instructionMatches[1].instruction.methodRef!!
}

// The navigator passes the new page to a listener after the transaction commits.
// Resolve concrete implementations so the callback can receive the kept instance.
private fun pageCallbacks(show: Fingerprint) = findMethodListDirect {
    val fragment = FragmentTransactionHideFingerprint().paramTypes.first().descriptor
    val callback = show().instructions.mapNotNull { it.methodRef }.last {
        it.paramTypes.map { type -> type.descriptor } == listOf(fragment, fragment)
    }
    Fingerprint(
        interfaces = listOf(callback.declaredClass!!.descriptor),
        name = callback.name,
        parameters = listOf(fragment, fragment),
        returnType = "V"
    ).matchAll().map { it.method }.filterNot { it.modifiers and AccessFlags.ABSTRACT.modifier != 0 }
        .also { check(it.isNotEmpty()) }
}

@get:RequireAppVersion(minVersion = "21.30.000")
internal val pageChangedCallbacks = pageCallbacks(FragmentNavigatorShowPageFingerprint)

@get:RequireAppVersion(minVersion = "20.51.000", maxVersion = "21.30.000")
internal val pageChangedCallbacksLegacy = pageCallbacks(FragmentNavigatorShowPageLegacyFingerprint)

@get:RequireAppVersion(maxVersion = "21.50.000")
internal val paneAfterReplace = findMethodDirect {
    val show = PaneNavigatorShowPaneFingerprint.match()
    val pane = PaneFragmentSaveInstanceStateFingerprint().declaredClass
    show.method.instructions.drop(show.instructionMatches.last().index + 1)
        .mapNotNull { it.methodRef }
        .distinctBy { it.descriptor }
        .single { it.declaredClass == pane && it.paramTypes.map { type -> type.descriptor } == listOf("I") }
}

private fun Match.field(index: Int) = instructionMatches[index].instruction.fieldRef!!.toDexField()

// A call may name the subclass that inherits the listener or the lifecycle method.
// Cache the actual declaration, so the proxy and the test resolve the same member.
context(bridge: DexKitBridge)
private fun Match.call(index: Int): MethodReference {
    val called = instructionMatches[index].instruction.methodRef!!
    val signature = called.descriptor.substringAfter("->")
    val owner = bridge.getClassData(called.descriptor.substringBefore("->"))
    fun declaration(type: ClassData): MethodData? =
        type.methods.singleOrNull { it.descriptor.substringAfter("->") == signature }
            ?: type.superClass?.let(::declaration)
            ?: type.interfaces.firstNotNullOfOrNull(::declaration)
    return checkNotNull(owner?.let(::declaration)) { "Missing declaration of ${called.descriptor}" }.toDexMethod()
}

@Serializable
internal class ToolbarResume(
    val enabled: MethodReference,
    val provider: FieldReference,
    @get:AllowAbstract val getToolbar: MethodReference,
    val lifecycle: MethodReference,
    @get:AllowAbstract val resume: MethodReference,
)

private fun resumeCalls(fingerprint: Fingerprint): DexKitBridge.() -> ToolbarResume = {
    with(fingerprint.match()) { ToolbarResume(call(1), field(4), call(5), call(7), call(9)) }
}

@get:RequireAppVersion(minVersion = "20.51.000")
internal val toolbarResume = resumeCalls(PaneFragmentToolbarOnResumeFingerprint)

@get:RequireAppVersion(maxVersion = "20.51.000")
internal val toolbarResumeLegacy = resumeCalls(PaneFragmentToolbarOnResumeBefore2051Fingerprint)

@Serializable
internal class PageStyle(
    val provider: FieldReference,
    @get:AllowAbstract val getStyle: MethodReference,
    @get:AllowAbstract val apply: MethodReference,
)

private fun styleCalls(
    fingerprint: Fingerprint,
    provider: Int,
    getStyle: Int,
    apply: Int,
): DexKitBridge.() -> PageStyle = {
    with(fingerprint.match()) { PageStyle(field(provider), call(getStyle), call(apply)) }
}

@get:RequireAppVersion(minVersion = "21.50.000")
internal val pageStyle = styleCalls(PaneFragmentOnStartFingerprint, 0, 2, 5)

@get:RequireAppVersion(minVersion = "21.49.000", maxVersion = "21.50.000")
internal val pageStyle2149 = styleCalls(PaneFragmentOnStart2149Fingerprint, 0, 2, 5)

@get:RequireAppVersion(minVersion = "20.51.000", maxVersion = "21.49.000")
internal val pageStyleLegacy = styleCalls(PaneFragmentOnStartLegacyFingerprint, 6, 7, 10)

@get:RequireAppVersion(maxVersion = "20.51.000")
internal val pageStyleBefore2051 = styleCalls(PaneFragmentOnStartBefore2051Fingerprint, 3, 4, 7)

@get:RequireAppVersion(minVersion = "20.51.000", maxVersion = "21.49.000")
internal val usesPageStyle = findMethodDirect {
    PaneFragmentOnStartLegacyFingerprint.instructionMatches[3].instruction.methodRef!!
}

@get:RequireAppVersion(maxVersion = "20.51.000")
internal val usesPageStyleBefore2051 = findMethodDirect {
    PaneFragmentOnStartBefore2051Fingerprint.instructionMatches[0].instruction.methodRef!!
}

@Serializable
internal class PageListener(
    val receiver: FieldReference,
    @get:AllowAbstract val notifyPage: MethodReference,
)

private fun listeners(fingerprint: Fingerprint, vararg indices: Pair<Int, Int>): DexKitBridge.() -> List<PageListener> = {
    with(fingerprint.match()) { indices.map { (target, call) -> PageListener(field(target), call(call)) } }
}

@get:RequireAppVersion(minVersion = "21.50.000")
internal val pageListeners = listeners(PaneFragmentOnStartFingerprint, 8 to 10, 11 to 13)

@get:RequireAppVersion(minVersion = "21.49.000", maxVersion = "21.50.000")
internal val pageListeners2149 = listeners(PaneFragmentOnStart2149Fingerprint, 7 to 8)

@get:RequireAppVersion(minVersion = "20.51.000", maxVersion = "21.49.000")
internal val pageListenersLegacy = listeners(PaneFragmentOnStartLegacyFingerprint, 1 to 2)

@get:RequireAppVersion(maxVersion = "20.51.000")
internal val pageListenersBefore2051 = listeners(PaneFragmentOnResumeBefore2051Fingerprint, 3 to 4, 5 to 6)

@get:RequireAppVersion(minVersion = "21.50.000")
internal val pageListenerHolder = findFieldDirect {
    PaneFragmentOnStartFingerprint.instructionMatches[7].instruction.fieldRef!!
}

@get:RequireAppVersion(maxVersion = "20.51.000")
internal val pageNavigator = findFieldDirect {
    PaneFragmentOnResumeBefore2051Fingerprint.instructionMatches[2].instruction.fieldRef!!
}

// The two guards jump to the same label. The second can be Bundle.getBoolean on
// older builds. Hook the pane descriptor's own predicate at the first guard.
private fun skipListeners(fingerprint: Fingerprint, branch: Int) = findMethodDirect {
    val match = fingerprint.match()
    val code = match.method.instructions
    val end = match.instructionMatches[branch].index
    val earlier = (end - 1 downTo maxOf(2, end - 10)).first {
        code[it].opcodeEnum == Opcode.IF_NEZ && code[it - 1].opcodeEnum == Opcode.MOVE_RESULT
    }
    code[earlier - 2].methodRef!!.also { check(it.returnTypeName == "boolean") }
}

@get:RequireAppVersion(minVersion = "21.50.000")
internal val skipPageListeners = skipListeners(PaneFragmentOnStartFingerprint, 6)

@get:RequireAppVersion(minVersion = "21.49.000", maxVersion = "21.50.000")
internal val skipPageListeners2149 = skipListeners(PaneFragmentOnStart2149Fingerprint, 6)

@get:RequireAppVersion(minVersion = "20.51.000", maxVersion = "21.49.000")
internal val skipPageListenersLegacy = skipListeners(PaneFragmentOnStartLegacyFingerprint, 0)

@get:RequireAppVersion(maxVersion = "20.51.000")
internal val skipPageListenersBefore2051 = skipListeners(PaneFragmentOnResumeBefore2051Fingerprint, 1)

@get:RequireAppVersion(minVersion = "20.51.000")
internal val savedBackStacks = findFieldDirect {
    FragmentNavigatorSavedBackStacksFingerprint.instructionMatches[0].instruction.fieldRef!!
}

@get:RequireAppVersion(maxVersion = "21.50.000")
internal val paneStack = findFieldDirect {
    PaneNavigatorBackStackFingerprint.instructionMatches[0].instruction.fieldRef!!
}

@get:RequireAppVersion(maxVersion = "21.50.000")
internal val paneStackEntries = findFieldDirect {
    PaneNavigatorBackStackFingerprint.instructionMatches[1].instruction.fieldRef!!
}

@get:RequireAppVersion(maxVersion = "21.50.000")
internal val paneEntryConstructor = findMethodDirect {
    PaneNavigatorBackStackFingerprint.instructionMatches[3].instruction.methodRef!!
}
