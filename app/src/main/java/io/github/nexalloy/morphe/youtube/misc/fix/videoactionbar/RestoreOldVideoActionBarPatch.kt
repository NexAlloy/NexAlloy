package io.github.nexalloy.morphe.youtube.misc.fix.videoactionbar

import android.text.Layout
import android.text.StaticLayout
import app.morphe.extension.shared.Utils
import app.morphe.extension.youtube.innertube.NextResponseOuterClass.SecondaryContents
import app.morphe.extension.youtube.patches.RestoreOldVideoActionBarPatch
import app.morphe.extension.youtube.patches.RestoreOldVideoActionBarPatch.ConfigInfoInterface
import app.morphe.extension.youtube.patches.RestoreOldVideoActionBarPatch.RequestInterface
import app.morphe.extension.youtube.patches.RestoreOldVideoActionBarPatch.VideoActionBarLayout
import app.morphe.extension.youtube.settings.Settings
import io.github.nexalloy.PatchExecutor
import io.github.nexalloy.callMethod
import io.github.nexalloy.morphe.shared.misc.proto.GeneratedRegistryFingerprint
import io.github.nexalloy.morphe.shared.misc.proto.ProtobufClassParseByteArrayWithRegistryFingerprint
import io.github.nexalloy.morphe.shared.misc.proto.hookElement
import io.github.nexalloy.morphe.shared.misc.request.buildRequestPatch
import io.github.nexalloy.morphe.shared.misc.request.hookBuildRequest
import io.github.nexalloy.morphe.shared.misc.settings.preference.ListPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.noTitleUnsortedPreferenceCategory
import io.github.nexalloy.morphe.shared.misc.textcomponent.hookLithoSpannableString
import io.github.nexalloy.morphe.shared.misc.textcomponent.lithoSpannableStringPatch
import io.github.nexalloy.morphe.youtube.insertLiteralOverride
import io.github.nexalloy.morphe.youtube.misc.litho.rendernext.hookRenderNextSpannableString
import io.github.nexalloy.morphe.youtube.misc.litho.rendernext.renderNextHookPatch
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_20_39_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_25_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_49_or_greater
import io.github.nexalloy.morphe.youtube.misc.proto.elementProtoParserHookPatch
import io.github.nexalloy.morphe.youtube.misc.settings.PreferenceScreen
import io.github.nexalloy.morphe.youtube.shared.overrideRelatedVideoOverlay
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook
import java.util.function.Supplier

internal val restoreOldVideoActionBarPatch = patch(
    description = "Overrides 'X-Youtube-Cold-Config-Data', fixes 'Hide video action buttons' and 'Return YouTube Dislike', "
) {
    dependsOn(VersionCheck, buildRequestPatch, elementProtoParserHookPatch, lithoSpannableStringPatch, renderNextHookPatch)

    PreferenceScreen.PLAYER.addPreferences(
        noTitleUnsortedPreferenceCategory(
            ListPreference("morphe_video_action_bar_layout"),
            SwitchPreference("morphe_show_full_video_title", summary = true),
        )
    )

    // The layout of the action bar is a field of its element, so the Classic and Minimal layouts
    // do not depend on the layout that the server sends.
    hookElement(RestoreOldVideoActionBarPatch::setVideoActionBarLayout)

    // The channel name below the title of the watch page opens the channel instead of the
    // description, as the rest of the text below the title does. Also shows the full title.
    hookElement(RestoreOldVideoActionBarPatch::setVideoMetadata)

    // The template of the title limits it to two lines. The limit is removed where the title is laid out.
    hookLithoSpannableString(RestoreOldVideoActionBarPatch::onLithoTextLoaded)
    hookRenderNextSpannableString(RestoreOldVideoActionBarPatch::onLithoTextLoaded)

    // NexAlloy: change the argument to the layout builder without mutating Litho's cached parameters.
    val params = ::lithoLayoutParams.field
    val text = ::lithoLayoutText.field
    val setMaxLines = StaticLayout.Builder::class.java.getMethod("setMaxLines", Int::class.javaPrimitiveType)
    LithoTextLayoutMaxLinesFingerprint.hookMethod(scopedHook(setMaxLines) {
        before {
            if (innerDepth != 0) return@before
            val layoutText = text.get(params.get(outerParam.thisObject)) as? CharSequence
            it.args[0] = RestoreOldVideoActionBarPatch.getTextMaxLines(layoutText, it.args[0] as Int)
        }
    })

    if (is_21_25_or_greater) {
        ::renderNextTextLayouts.dexMethodList.forEach { layout ->
            layout.hookMethod {
                before {
                    it.args[8] = RestoreOldVideoActionBarPatch.getTextMaxLines(it.args[0] as? CharSequence, it.args[8] as Int)
                }
            }
        }
        RenderNextTextLineCountFingerprint.hookMethod {
            before {
                it.args[0] = RestoreOldVideoActionBarPatch.getTextMaxLines((it.args[2] as Layout).text, it.args[0] as Int)
            }
        }
    }

    if (Utils.isTablet() || Settings.DISABLE_LAYOUT_UPDATES.get()) return@patch

    // The subscriber count can require a second row even if the user kept the default layout.
    // The extension checks the final display layout, including the single-row override.
    val layout = Settings.VIDEO_ACTION_BAR_LAYOUT.get()
    if (layout == VideoActionBarLayout.CLASSIC_TWO_ROWS ||
        (Settings.SHOW_ACTION_BAR_SUBSCRIBERS.isAvailable && Settings.SHOW_ACTION_BAR_SUBSCRIBERS.get())
    ) {
        hookTwoRows()
    }

    // Only an explicitly selected classic layout needs the request overrides.
    if (layout != VideoActionBarLayout.CLASSIC && layout != VideoActionBarLayout.CLASSIC_TWO_ROWS) return@patch

    if (is_20_39_or_greater) {
        insertLiteralOverride(45640404L, RestoreOldVideoActionBarPatch::useMediaSessionFeatureFlag)
    }

    hookBuildRequest(RestoreOldVideoActionBarPatch::fixVideoActionBar)

    val requestFields = ::innerTubeRequestFields.fieldList
    val endpointFields = ::innerTubeEndpointFields.fieldList
    val coldConfigField = ::coldConfigDataField.field
    val coldHashField = ::coldHashDataField.field
    val buildMethod = ::configInfoBuildMethod.method

    // Comment requests use the same 'next' endpoint as watch page requests.
    // Their config must not be overridden, so find out which requests are for the watch page.
    // Some app versions build requests in more than one class (21.16 has two, and the watch
    // page 'next' request uses the second one), so every request class is hooked.
    ::innerTubeRequestBodyMethods.dexMethodList.forEach { bodyMethod ->
        val requestClass = bodyMethod.toMethod().declaringClass
        val requestField = requestFields.single { it.declaringClass == requestClass }
        val endpointField = endpointFields.single { it.declaringClass.isAssignableFrom(requestField.type) }

        bodyMethod.hookMethod(scopedHook(buildMethod) {
            after {
                if (it.hasThrowable()) return@after
                val config = it.result ?: return@after
                if (!coldConfigField.declaringClass.isInstance(config)) return@after
                RestoreOldVideoActionBarPatch.fixVideoActionBar(object : ConfigInfoInterface {
                    override fun patch_setColdConfigData(value: String) = coldConfigField.set(config, value)
                    override fun patch_setColdHashData(value: String) = coldHashField.set(config, value)
                })
            }
        })
        bodyMethod.hookMethod {
            after {
                if (it.hasThrowable()) return@after
                val body = it.result ?: return@after
                val request = requestField.get(it.thisObject) ?: return@after
                RestoreOldVideoActionBarPatch.onBuildRequestBody(
                    Supplier { body.callMethod("toByteArray") as ByteArray },
                    RequestInterface { endpointField.get(request) as String? }
                )
            }
        }
    }

    // fix: related video overlay is broken due to patch.
    overrideRelatedVideoOverlay(RestoreOldVideoActionBarPatch::fixRelatedVideoOverlay)

    // fix: The comment of the fullscreen quick actions is only in the response for the current config.
    // Without it, a loading spinner is shown in its place until the video is closed.
    if (is_21_49_or_greater) {
        insertLiteralOverride(45901975L, RestoreOldVideoActionBarPatch::useFullscreenPivot)
        insertLiteralOverride(45901976L, RestoreOldVideoActionBarPatch::useFullscreenPivot)
    }
}

private fun PatchExecutor.hookTwoRows() {
    // The two rows of the Classic Two-Rows layout are two elements, and the server sends one.
    val sectionsField = ::watchNextSectionsField.field
    val isModifiable = ::protobufListIsModifiableMethod.method
    val mutableCopy = ::protobufListMutableCopyMethod.method
    val makeImmutable = ProtobufListMakeImmutableFingerprint.method
    val parse = ProtobufClassParseByteArrayWithRegistryFingerprint.method
    val registry = GeneratedRegistryFingerprint.method.invoke(null)
    ::watchNextRowsMethod.hookMethod {
        before {
            @Suppress("UNCHECKED_CAST")
            val sections = sectionsField.get(it.args[0]) as MutableList<Any>
            if (sections.isEmpty()) return@before
            val first = sections[0]
            // Serialize only the first section; other patches can change later sections in place.
            val section = SecondaryContents.parseFrom(first.callMethod("toByteArray") as ByteArray)
            val bytes = RestoreOldVideoActionBarPatch.getTwoRowsSection(section) ?: return@before
            val updated = parse.invoke(null, first, bytes, registry)!!
            if (isModifiable.invoke(sections) as Boolean) {
                sections[0] = updated
            } else {
                @Suppress("UNCHECKED_CAST")
                val copy = mutableCopy.invoke(null, sections) as MutableList<Any>
                copy[0] = updated
                makeImmutable.invoke(copy)
                sectionsField.set(it.args[0], copy)
            }
        }
    }
}
