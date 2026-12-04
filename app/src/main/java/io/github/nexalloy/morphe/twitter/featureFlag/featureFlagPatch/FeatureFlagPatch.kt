package io.github.nexalloy.morphe.twitter.featureFlag.featureFlagPatch

import io.github.nexalloy.patch
import java.util.concurrent.ConcurrentHashMap

internal val featureFlagOverrides = ConcurrentHashMap<String, () -> Any?>()

val FeatureFlagHook = patch(name = "<FeatureFlagHook>") {
    ::featureSwitchValueFingerprint.hookMethod {
        before { param ->
            val key = param.args.getOrNull(0) as? String ?: return@before
            featureFlagOverrides[key]?.invoke()?.let { param.result = it }
        }
    }
}
