package io.github.nexalloy.morphe.youtube.misc.navigation

import io.github.nexalloy.patch

private val browseIdHooks = mutableListOf<(String?) -> Unit>()
private val searchResultsHooks = mutableListOf<() -> Unit>()

fun addBrowseIdHook(hook: (String?) -> Unit) { browseIdHooks += hook }
fun addSearchResultsHook(hook: () -> Unit) { searchResultsHooks += hook }

internal fun showBrowseId(browseId: String?) = browseIdHooks.forEach { it(browseId) }
internal fun showSearchResults() = searchResultsHooks.forEach { it() }

internal val browseIdHookPatch = patch {
    val getBrowseId = ::browserIdMethod.method
    BrowseFragmentTargetFingerprint.hookMethod {
        after {
            val browseId = getBrowseId.invoke(null, it.args[0]) as String?
            showBrowseId(browseId)
        }
    }
    SearchResultsFragmentOnCreateViewFingerprint.hookMethod {
        before { showSearchResults() }
    }
}
