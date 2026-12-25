package io.github.nexalloy.morphe.youtube.misc.fix.contentprovider

import app.morphe.extension.youtube.patches.FixContentProviderPatch
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook
import java.util.concurrent.ConcurrentMap

internal val fixContentProviderPatch = patch {
    val destination = ::providerCache.field
    // The newer app uses the desugared implementation behind ConcurrentMap.
    val mapClass = if (destination.type == ConcurrentMap::class.java) {
        classLoader.loadClass("j$.util.concurrent.ConcurrentHashMap")
    } else {
        destination.type
    }
    val putAll = mapClass.getMethod("putAll", Map::class.java)
    UnstableContentProviderFingerprint.hookMethod(scopedHook(putAll) {
        before {
            if (destination.get(outerParam.thisObject) === it.thisObject) {
                FixContentProviderPatch.removeNullMapEntries(it.args[0] as MutableMap<*, *>)
            }
        }
    })
}
