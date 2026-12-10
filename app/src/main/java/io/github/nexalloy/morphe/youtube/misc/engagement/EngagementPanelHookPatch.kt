package io.github.nexalloy.morphe.youtube.misc.engagement

import app.morphe.extension.shared.innertube.MusicVideoActionBarElementOuterClass.ActionBarInnertubeCommand
import app.morphe.extension.youtube.innertube.queue.fullscreen.QueueFullscreenRenderer
import app.morphe.extension.youtube.shared.EngagementPanel
import io.github.nexalloy.callMethod
import io.github.nexalloy.morphe.youtube.shared.EngagementPanelControllerFingerprint
import io.github.nexalloy.patch

typealias EngagementPanelIdHook = (String?) -> Boolean

private val engagementPanelIdHooks = mutableListOf<EngagementPanelIdHook>()

val EngagementPanelHook = patch(
    description = "Hook to get the current engagement panel state.",
) {
    val panelId = ThreadLocal<String?>()
    ::panelInitFingerprint.hookMethod {
        after {
            panelId.set(it.args[0] as String?)
        }
    }
    EngagementPanelControllerFingerprint.hookMethod {
        before { param ->
            val command = param.args[0] ?: return@before
            if (engagementPanelIdHooks.isEmpty()) return@before

            // The controller can attach the panel before returning. Reject known blocked
            // show commands before it can create an empty panel.
            val bytes = command.callMethod("toByteArray") as ByteArray
            val endpoint = ActionBarInnertubeCommand.parseFrom(bytes)
            if (!endpoint.hasShowEngagementPanelEndpoint()) return@before
            val id = endpoint.showEngagementPanelEndpoint.identifier.tag.ifEmpty {
                QueueFullscreenRenderer.Endpoint.parseFrom(bytes).showEngagementPanel.panelId
            }
            if (id.isNotEmpty() && engagementPanelIdHooks.any { it(id) }) {
                panelId.remove()
                param.result = null
            }
        }

        after { param ->
            val id = panelId.get()
            panelId.remove()
            if (param.hasThrowable()) return@after
            engagementPanelIdHooks.forEach { hook ->
                if (hook(id)) {
                    param.result = null
                    return@after
                }
            }

            EngagementPanel.open(id)
        }
    }

    EngagementPanelUpdateFingerprint.hookMethod {
        val panelIdField = ::panelIdField.field
        before {
            val p1 = it.args[0]
            if (p1 != null) {
                EngagementPanel.close(panelIdField.get(p1) as String?)
            }
        }
    }
}

fun addEngagementPanelIdHook(hook: EngagementPanelIdHook) {
    engagementPanelIdHooks.add(hook)
}
