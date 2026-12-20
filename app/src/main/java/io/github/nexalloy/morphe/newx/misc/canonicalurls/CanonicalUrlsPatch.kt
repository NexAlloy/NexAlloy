/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.misc.canonicalurls

import app.morphe.extension.crimera.settings.SettingsRegistry
import app.morphe.extension.newx.misc.CanonicalUrlResolver
import io.github.nexalloy.PatchExecutor
import io.github.nexalloy.hookMethod
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook
import java.lang.reflect.Constructor
import java.lang.reflect.Field

internal const val USE_CANONICAL_URLS = "newx.content.use_canonical_urls"

private fun enabled() = SettingsRegistry.getBooleanOrDefault(USE_CANONICAL_URLS, true)

private fun Field.readOn(value: Any?): Any? = if (declaringClass.isInstance(value)) get(value) else null

internal val UseCanonicalUrls = patch(
    name = "NewX: Open canonical URLs",
    description = "Opens the expanded (canonical) URL directly when clicking links instead of the shortened t.co link.",
    legacyNames = listOf("No shortened URL"),
) {
    val expanded = ::ExpandedUrl.field
    val short = ::ShortUrl.field
    val eventEntity = ::PostLinkEntity.field

    // Replace just the short URL consumed at the click site. Other uses include click attribution.
    PostLinkClick.hookMethod(scopedHook(::PostLinkUrlBuilder.method) {
        before {
            val entity = eventEntity.readOn(outerParam.args[0]) ?: return@before
            val url = short.readOn(entity) ?: return@before
            if (url === it.args[0] && enabled()) {
                it.args[0] = expanded.get(entity)
            }
        }
    })
    TextEntityNavigation.hookMethod(scopedHook(::NormalizeTextUrl.method) {
        before {
            val entity = outerParam.args.singleOrNull(short.declaringClass::isInstance) ?: return@before
            if (short.get(entity) === it.args[0] && enabled()) it.args[0] = expanded.get(entity)
        }
    })
    preferExpandedUrlInUrlPicker(::urlPicker.result)
    patchProfileLinkValues(expanded, short)
    patchRichTextUrlDisplay(expanded)
    patchCardNavigation()
}

private fun PatchExecutor.patchCardNavigation() {
    val url = ::CardActionUrl.field
    val post = ::CardContextualPost.field
    CardNavigation.hookMethod(scopedHook(::CardNavigationUrlBuilder.method) {
        before {
            val cardUrl = url.readOn(outerParam.args[0]) as? String ?: return@before
            if (it.args[0] === cardUrl && enabled()) {
                it.args[0] = CanonicalUrlResolver.resolve(post.get(outerParam.thisObject), cardUrl)
            }
        }
    })
}

private fun PatchExecutor.preferExpandedUrlInUrlPicker(shape: UrlPickerShape) {
    when (shape) {
        is UrlPickerShape.Extracted -> shape.method.toMethod().hookMethod {
            before { if (it.args[1] != null && enabled()) it.result = it.args[1] }
        }
        is UrlPickerShape.Inlined -> {
            val fields = shape.expandedFields.map { it.toField() }
            shape.method.toMethod().hookMethod(scopedHook(shape.consumer.toMethod()) {
                before {
                    val expanded = fields.firstNotNullOfOrNull { it.readOn(outerParam.args[shape.argument]) }
                    if (expanded != null && enabled()) it.args[0] = expanded
                }
            })
        }
    }
}

private fun PatchExecutor.patchProfileLinkValues(expanded: Field, short: Field) {
    val display = ::DisplayUrl.field
    val path = ::ProfileUrlPath.fieldList
    val (label, link) = ::ProfileLinkConstructors.dexMethodList.map { it.toConstructor() }
    for ((target, source) in listOf(label to display, link to short)) {
        val index = target.parameterTypes.indices.single { target.parameterTypes[it] == String::class.java }
        ProfileLinkValues.hookMethod(scopedHook(target) {
            before {
                val entity = path.fold(outerParam.thisObject) { value, field -> field.readOn(value) } ?: return@before
                if (source.get(entity) === it.args[index] && enabled()) it.args[index] = expanded.get(entity)
            }
        })
    }
}

private fun Constructor<*>.copyReplacing(fields: List<Field>, replaced: Field): (Any, Any) -> Any {
    val index = fields.indexOf(replaced)
    check(index >= 0)
    return { original, value ->
        newInstance(*Array(fields.size) { if (it == index) value else fields[it].get(original) })
    }
}

private fun PatchExecutor.patchRichTextUrlDisplay(expanded: Field) {
    val entity = ::RichTextEntity.field
    val copyRange = ::RichTextRangeConstructor.constructor.copyReplacing(::RichTextRangeFields.fieldList, entity)
    val copyUrl = ::UrlEntityConstructor.constructor.copyReplacing(::UrlEntityFields.fieldList, ::DisplayUrl.field)
    val index = ::RichTextRangesIndex.result
    RichTextUrlDisplay.hookMethod {
        before { param ->
            val ranges = param.args[index] as? List<*> ?: return@before
            if (ranges.isEmpty() || !enabled()) return@before
            // Keep the original URL entity intact for other renderers and the post's card resolver.
            var updated: MutableList<Any?>? = null
            for ((i, range) in ranges.withIndex()) {
                if (range == null) continue
                val url = entity.readOn(range) ?: continue
                val full = expanded.readOn(url) ?: continue
                if (updated == null) updated = ranges.toMutableList()
                updated[i] = copyRange(range, copyUrl(url, full))
            }
            if (updated != null) param.args[index] = updated
        }
    }
}
