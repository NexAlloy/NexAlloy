package io.github.nexalloy.morphe.twitter.timeline.tweetInfoHook

import io.github.nexalloy.patch

@Volatile
internal var forceTranslateEnabled = false

@Volatile
internal var removePremiumUpsellPredicate: (() -> Boolean)? = null

val TweetInfoHook = patch(name = "<TweetInfoHook>") {
    val isTranslatable = ::canonicalPostIsTranslatableField.field

    ::canonicalPostConstructorFingerprint.hookMethod {
        after { param ->
            val post = param.thisObject ?: return@after
            if (forceTranslateEnabled) {
                isTranslatable.setBoolean(post, true)
            }
        }
    }
}

val AvailablePostUpsellHook = patch(name = "<AvailablePostUpsellHook>") {
    val premiumUpsellArgs = ::availablePostPremiumUpsellField.field

    ::availablePostConstructorFingerprint.hookMethod {
        after { param ->
            val post = param.thisObject ?: return@after
            if (removePremiumUpsellPredicate?.invoke() == true) {
                premiumUpsellArgs.set(post, null)
            }
        }
    }
}
