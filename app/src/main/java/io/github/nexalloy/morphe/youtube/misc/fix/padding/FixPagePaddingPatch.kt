package io.github.nexalloy.morphe.youtube.misc.fix.padding

import android.view.View
import app.morphe.extension.shared.ResourceUtils.getIdIdentifier
import app.morphe.extension.youtube.patches.FixPagePaddingPatch
import io.github.nexalloy.morphe.youtube.insertLiteralOverride
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_07_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_30_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_46_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_51_or_greater
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook

internal val fixPagePaddingPatch = patch(
    description = "Fixes layout padding glitches in incognito search, watch history and the subscriptions feed."
) {
    dependsOn(VersionCheck)
    // A flag gives the pages the height of the navigation bar and the miniplayer in another way,
    // which leaves wrong padding in some pages, such as the incognito search. It is turned off.
    if (is_21_07_or_greater) {
        // The incognito search flag is gone in 21.46.
        if (!is_21_46_or_greater) insertLiteralOverride(45724388L, false)
        insertLiteralOverride(45794752L, false)
    }

    // With the edge-to-edge/translucent navigation bar, the keyboard shrinks the layout that holds
    // the page and the navigation bar to the top of the keyboard, so the navigation bar is moved above
    // the keyboard. The keyboard height is replaced with no margin (0), so the navigation bar stays
    // at the bottom behind the keyboard, except while the legacy miniplayer is shown.
    if (is_21_46_or_greater) {
        PageBottomMarginFingerprint.hookMethod(scopedHook(::pageKeyboardHeightMethod.method) {
            after { if (!it.hasThrowable()) it.result = FixPagePaddingPatch.getKeyboardMargin(it.result as Int) }
        })
    } else {
        // NexAlloy: the keyboard branch reads its insets before constructing the bottom-margin update.
        // Replace that margin where it is consumed, while leaving the other margins unchanged.
        PageBottomMarginLegacyFingerprint.hookMethod(scopedHook(::pageKeyboardInsetsMethod.method) {
            before { outerParam.setObjectExtra("navigationKeyboardMargin", true) }
        })
        PageBottomMarginLegacyFingerprint.hookMethod(scopedHook(::pageBottomMarginConstructor.constructor) {
            before {
                if (it.args[1] == 1 && outerParam.getObjectExtra("navigationKeyboardMargin") == true) {
                    it.args[0] = FixPagePaddingPatch.getKeyboardMargin(it.args[0] as Int)
                }
            }
        })
    }

    // Remember which page lists make room for the navigation bar before their padding is set.
    if (is_21_30_or_greater) {
        val withoutRoom = ::pageListWithoutRoomField.field
        val resultsId = getIdIdentifier("results")
        val findView = View::class.java.getMethod("findViewById", Int::class.javaPrimitiveType)
        PageListCreationFingerprint.hookMethod(scopedHook(findView) {
            after {
                if (innerDepth != 0 || it.args[0] != resultsId) return@after
                val list = it.result as? View ?: return@after
                val args = outerParam.args
                // Before the page options were extracted into a separate parameter, the flag was passed directly.
                val noRoom = if (withoutRoom.declaringClass.isInstance(args[0])) {
                    withoutRoom.getBoolean(args[0])
                } else {
                    args.getOrNull(2) as? Boolean ?: return@after
                }
                FixPagePaddingPatch.onPageListCreated(list, noRoom)
            }
        })
    }

    val setPadding = searchResultsSetPadding().method
    // The top padding of a feed list can be set after the list was laid out, such as the height
    // of the filter bar of the subscriptions feed, and then the first row stays under the padding.
    FeedListPaddingFingerprint.hookMethod(scopedHook(setPadding) {
        before {
            // The extension calls setPadding itself before scrolling the list.
            if (innerDepth != 0) return@before
            val view = it.thisObject as View
            val bottom = FixPagePaddingPatch.getAdjustedFeedListBottomPadding(view, it.args[3] as Int)
            FixPagePaddingPatch.setFeedListPadding(
                view, it.args[0] as Int, it.args[1] as Int, it.args[2] as Int, bottom
            )
            it.result = null
        }
    })

    searchResultsListBottomPaddingFingerprint().hookMethod(scopedHook(setPadding) {
        before {
            if (innerDepth == 0) {
                it.args[3] = FixPagePaddingPatch.getAdjustedFeedListBottomPadding(it.thisObject as View, it.args[3] as Int)
            }
        }
    })
}

internal fun searchResultsListBottomPaddingFingerprint() =
    if (is_21_51_or_greater) SearchResultsListBottomPaddingFingerprint else SearchResultsListBottomPaddingLegacyFingerprint

internal fun searchResultsSetPadding() =
    if (is_21_51_or_greater) ::searchResultsListSetPaddingMethod else ::searchResultsListSetPaddingLegacyMethod
