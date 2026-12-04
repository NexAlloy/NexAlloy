package io.github.nexalloy.morphe.twitter.timeline.tweetInfoHook

import io.github.nexalloy.patch

internal var forceTranslateEnabled = false
internal var removePremiumUpsellPredicate: (() -> Boolean)? = null

val TweetInfoHook = patch(name = "<TweetInfoHook>") {
    val isTranslatable = ::canonicalPostIsTranslatableField.field
    val premiumUpsellArgs = ::availablePostPremiumUpsellField.field

    ::canonicalPostConstructorFingerprint.hookMethod {
        after { param ->
            val post = param.thisObject ?: return@after
            if (forceTranslateEnabled) {
                isTranslatable.setBoolean(post, true)
            }
        }
    }

    ::availablePostConstructorFingerprint.hookMethod {
        after { param ->
            val post = param.thisObject ?: return@after
            if (removePremiumUpsellPredicate?.invoke() == true) {
                premiumUpsellArgs.set(post, null)
            }
        }
    }
}
