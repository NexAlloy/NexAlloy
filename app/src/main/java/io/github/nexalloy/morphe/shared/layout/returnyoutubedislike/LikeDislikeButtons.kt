package io.github.nexalloy.morphe.shared.layout.returnyoutubedislike

import android.view.ViewGroup
import app.morphe.extension.shared.returnyoutubedislike.ui.ReturnYouTubeDislikeAboutPreference
import app.morphe.extension.shared.returnyoutubedislike.ui.ReturnYouTubeDislikeDebugStatsPreferenceCategory
import io.github.nexalloy.PatchExecutor
import io.github.nexalloy.morphe.shared.misc.settings.preference.BasePreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.NonInteractivePreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceCategory
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceScreenPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.screenInfoPreferenceCategory
import io.github.nexalloy.scopedHook

/**
 * Draws the like and dislike counts over the action bar buttons, which YouTube and YouTube Music
 * lay out with the same Litho components.
 */
internal fun PatchExecutor.hookLikeDislikeButtons(
    onComponentHostContentDescription: (ViewGroup, CharSequence?) -> CharSequence?,
    onYogaSetWidth: (Long, Float) -> Unit
) {
    // The compact action bar has icon only like and dislike buttons with no text to hook,
    // so the counts are drawn over the button host views, which are found by their view tag.
    ComponentHostSetContentDescriptionFingerprint.hookMethod {
        before {
            it.args[0] = onComponentHostContentDescription(it.thisObject as ViewGroup, it.args[0] as? CharSequence)
        }
    }

    // The dislike icon is given a margin so the button wrapping it grows and leaves room for
    // the count. A width is no use, since the layout stretches the icon over whatever it gets.
    //
    // The only long of the node is the pointer to its native counterpart.
    YogaSetWidthFingerprint.hookMethod {
        val pointerField = ::yogaNodePointerField.field
        before { onYogaSetWidth(pointerField.getLong(it.thisObject), it.args[0] as Float) }
    }
}

/** Hook like/dislike/remove like button clicks to send votes to the API. */
internal fun PatchExecutor.hookVoteRequests(sendVote: (String, String) -> Unit) {
    val endpointField = ::endpointServiceNameField.field
    val videoIdField = ::voteVideoIdField.field
    val targetField = ::votePayloadTargetField.field
    val presenceField = ::votePayloadPresenceField.field
    LikeEndpointParserFingerprint.hookMethod(scopedHook(::votePayloadUnpackMethod.method) {
        after {
            val payload = it.result ?: return@after
            if (targetField.declaringClass.isInstance(payload) && presenceField.getInt(payload) and 2 != 0) {
                outerParam.setObjectExtra("rydVoteTarget", targetField.get(payload))
            }
        }
    })
    LikeEndpointParserFingerprint.hookMethod {
        after {
            if (it.hasThrowable()) return@after
            val target = it.getObjectExtra("rydVoteTarget") ?: return@after
            sendVote(
                endpointField.get(it.thisObject) as String,
                videoIdField.get(target) as String
            )
        }
    }
}

/**
 * The Return YouTube Dislike settings of YouTube and YouTube Music.
 *
 * @param feedPreferences The settings of the counts on feed videos, after the dislike percentage.
 */
internal fun returnYouTubeDislikePreferences(vararg feedPreferences: BasePreference) = arrayOf<BasePreference>(
    SwitchPreference("morphe_ryd_enabled"),
    SwitchPreference("morphe_ryd_dislike_percentage", summary = true),
    *feedPreferences,
    SwitchPreference("morphe_ryd_estimated_like", summary = true),
    SwitchPreference("morphe_ryd_toast_on_connection_error", titleKey = "morphe_toast_on_connection_error_title", summary = true),
    screenInfoPreferenceCategory(
        key = "morphe_ryd_about",
        preferences = setOf(
            NonInteractivePreference(
                key = "morphe_ryd_attribution",
                titleKey = null,
                tag = ReturnYouTubeDislikeAboutPreference::class.java,
                selectable = true
            )
        )
    ),
    PreferenceCategory(
        key = "morphe_ryd_statistics_category",
        sorting = PreferenceScreenPreference.Sorting.UNSORTED,
        preferences = emptySet(), // Preferences are added by custom class at runtime.
        tag = ReturnYouTubeDislikeDebugStatsPreferenceCategory::class.java
    )
)
