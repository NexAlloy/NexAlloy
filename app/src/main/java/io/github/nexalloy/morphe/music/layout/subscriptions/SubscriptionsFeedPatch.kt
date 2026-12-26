package io.github.nexalloy.morphe.music.layout.subscriptions

import app.morphe.extension.music.patches.subscriptions.SubscriptionsFeedPatch
import app.morphe.extension.music.patches.subscriptions.SubscriptionsClient
import de.robv.android.xposed.XposedBridge
import io.github.nexalloy.createProxy
import io.github.nexalloy.hookMethod
import io.github.nexalloy.morphe.music.misc.browse.browseId
import io.github.nexalloy.morphe.music.misc.browse.browseResponseDefaultInstance
import io.github.nexalloy.morphe.music.misc.browse.browseResponseMessage
import io.github.nexalloy.morphe.music.misc.browse.continuation
import io.github.nexalloy.morphe.music.misc.browse.createBrowseRequest
import io.github.nexalloy.morphe.music.misc.browse.initializeTracking
import io.github.nexalloy.morphe.music.misc.browse.sendBrowseRequest
import io.github.nexalloy.morphe.music.misc.browse.setBrowseId
import io.github.nexalloy.morphe.shared.misc.proto.parseWithRegistry
import io.github.nexalloy.patch
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Proxy
import java.util.concurrent.Executor
import java.util.concurrent.Future

internal val subscriptionsFeedPatch = patch(
    description = "Adds a page with the new videos and releases of the subscribed artists."
) {
    val create = ::createBrowseRequest.method
    val setId = ::setBrowseId.method
    val track = ::initializeTracking.method
    val send = ::sendBrowseRequest.method
    val id = ::browseId.field
    val token = ::continuation.field
    val message = ::browseResponseMessage.field
    val serialize = message.type.getMethod("toByteArray")
    val default = ::browseResponseDefaultInstance.field.get(null)!!
    val parse = parseWithRegistry()
    val response = message.declaringClass.getDeclaredConstructor(message.type).apply { isAccessible = true }
    val read = ContinuationRowsReaderFingerprint.method
    // The callback can inherit this method from a parent interface.
    val callbackMethod = ::deliverRows.dexMethod
    val deliver = classLoader.loadClass(callbackMethod.className)
        .getMethod(callbackMethod.name, Any::class.java).apply { isAccessible = true }
    val list = ::rowsList.field
    val refresh = RefreshListFingerprint.method

    // Keep the host client alive for the duration of each asynchronous request.
    class Client(private val host: Any) : SubscriptionsClient {
        private fun request(executor: Executor, configure: (Any) -> Unit): Future<*> {
            val request = create.invoke(host)!!
            configure(request)
            track.invoke(request)
            return XposedBridge.invokeOriginalMethod(send, host, arrayOf(request, executor)) as Future<*>
        }

        override fun patch_requestBrowse(browseId: String, executor: Executor) =
            request(executor) { setId.invoke(it, browseId) }

        override fun patch_requestBrowseContinuation(continuation: String, executor: Executor) =
            request(executor) { token.set(it, continuation) }

        override fun patch_getResponse(value: Any) = serialize.invoke(message.get(value)) as ByteArray

        override fun patch_createResponse(page: ByteArray): Any = response.newInstance(parse(default, page))

        override fun patch_deliverRows(reader: Any, callback: Any, value: Any) {
            read.invoke(reader, value)
            deliver.invoke(callback, value)
        }
    }

    // The app and the module have separate copies of Guava's ListenableFuture.
    // Forward the host interface to the extension future without wrapping its response.
    send.hookMethod {
        before {
            val request = it.args[0] ?: return@before
            val future = SubscriptionsFeedPatch.getPage(Client(it.thisObject), id.get(request) as String?) ?: return@before
            it.result = Proxy.newProxyInstance(classLoader, arrayOf(send.returnType)) { proxy, method, args ->
                when (method.name) {
                    "addListener" -> future.addListener(args!![0] as Runnable, args[1] as Executor)
                    "equals" -> proxy === args!![0]
                    "hashCode" -> System.identityHashCode(proxy)
                    else -> try {
                        method.invoke(future, *args.orEmpty())
                    } catch (e: InvocationTargetException) {
                        throw e.targetException
                    }
                }
            }
        }
    }

    // The app can also load rows in the background, without a list.
    ContinuationRequestFingerprint.hookMethod {
        before {
            val request = it.args[0] ?: return@before
            if (!token.declaringClass.isInstance(request)) return@before
            val value = token.get(request) as? String ?: return@before
            val reader = it.args[1]
            val rows = if (list.declaringClass.isInstance(reader)) {
                reader.createProxy { ref ->
                    SubscriptionsFeedPatch.RowsReader { ref.get()?.let { refresh.invoke(list.get(it)) } }
                }
            } else null
            if (SubscriptionsFeedPatch.loadRows(Client(it.thisObject), value, reader, it.args[2], rows)) {
                it.result = null
            }
        }
    }
}
