package io.github.nexalloy.morphe.twitter.timeline.tweetInfoHook

import io.github.nexalloy.patch

internal var forceTranslateEnabled = false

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
