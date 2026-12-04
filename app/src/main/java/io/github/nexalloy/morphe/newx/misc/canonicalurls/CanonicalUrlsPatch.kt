/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.misc.canonicalurls

import android.util.LruCache
import app.morphe.extension.crimera.settings.SettingsRegistry
import io.github.nexalloy.hookMethod
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook

internal const val USE_CANONICAL_URLS = "newx.content.use_canonical_urls"

internal val UseCanonicalUrls = patch(
    name = "NewX: Open canonical URLs",
    description = "Opens the expanded (canonical) URL directly when clicking links instead of the shortened t.co link.",
    legacyNames = listOf("No shortened URL"),
) {
    // The card carries its own URL, separately from the URL entity used for text.
    val expandedUrls = LruCache<String, String>(512)
    for (target in ::UrlEntityConstructors.dexMethodList.map { it.toConstructor() }) {
        val (display, expanded, url) = target.parameterTypes.indices.filter {
            target.parameterTypes[it] == String::class.java
        }
        target.hookMethod {
            before {
                val full = (it.args[expanded] as? String)?.takeIf(String::isNotBlank) ?: return@before
                val short = it.args[url] as? String ?: return@before
                if (short != full) expandedUrls.put(short, full)
                if (SettingsRegistry.getBooleanOrDefault(USE_CANONICAL_URLS, true)) {
                    it.args[display] = full
                    it.args[url] = full
                }
            }
        }
    }
    val (openCard, urlBuilder) = ::PostCardUrlBuilder.dexMethodList
    openCard.hookMethod(scopedHook(urlBuilder.toMember()) {
        before {
            if (!SettingsRegistry.getBooleanOrDefault(USE_CANONICAL_URLS, true)) return@before
            val url = it.args[0] as? String ?: return@before
            expandedUrls.get(url)?.let { full -> it.args[0] = full }
        }
    })
}
