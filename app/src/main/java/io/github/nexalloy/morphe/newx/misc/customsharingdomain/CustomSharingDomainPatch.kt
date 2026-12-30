package io.github.nexalloy.morphe.newx.misc.customsharingdomain

import app.morphe.extension.newx.misc.ShareUrlResolver
import io.github.nexalloy.Patch
import io.github.nexalloy.hookMethod
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook

internal const val CUSTOM_SHARING_DOMAIN = "newx.content.custom_sharing_domain"

internal val CustomSharingDomain: Patch = patch(
    name = "NewX: Custom sharing domain",
    description = "Allows for using domains like fxtwitter when sharing tweets/posts.",
) {
    dependsOn(RewriteSharedUrls)
}

internal val RewriteSharedUrls: Patch = patch {
    for (target in listOf(AppendShareSource.method) + ::PostNavigationUrls.dexMethodList.map { it.toMember() }) {
        target.hookMethod {
            after {
                val url = it.result as? String ?: return@after
                it.result = ShareUrlResolver.rewriteSharedUrl(url)
            }
        }
    }

    val urlField = ::ShareSheetUrl.field
    ShareSheetUrlConstructor.constructor.hookMethod {
        after {
            if (it.throwable != null) return@after
            val url = urlField.get(it.thisObject) as? String ?: return@after
            urlField.set(it.thisObject, ShareUrlResolver.rewriteSharedUrl(url))
        }
    }

    val rewriteIntent = scopedHook(MovedShareIntentBuilder.method) {
        before { it.args[0] = ShareUrlResolver.rewriteSharedUrl(it.args[0] as? String) }
    }
    for (caller in ::ShareIntentBuilders.dexMethodList) caller.hookMethod(rewriteIntent)
}
