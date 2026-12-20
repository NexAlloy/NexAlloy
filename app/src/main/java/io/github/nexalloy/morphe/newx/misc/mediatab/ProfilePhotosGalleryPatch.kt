/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.misc.mediatab

import app.morphe.extension.newx.misc.ProfilePhotosGallery
import io.github.nexalloy.PatchExecutor
import io.github.nexalloy.hookMethod
import io.github.nexalloy.morphe.newx.models.TimelineModuleChildren
import io.github.nexalloy.morphe.newx.models.TimelineModuleItem
import io.github.nexalloy.morphe.newx.models.TimelinePostClientEvent
import io.github.nexalloy.morphe.newx.models.TimelinePostResult
import io.github.nexalloy.morphe.newx.timeline.NewXTimelineSuccessFingerprint
import io.github.nexalloy.patch
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.lang.reflect.Proxy

internal val ProfilePhotosGrid = patch(
    name = "NewX: Gallery profile Photos tab",
    description = "Replaces the profile Photos timeline with a three-column media gallery.",
) {
    dependsOn(DefaultMediaTab)

    val androidView = ComposeGalleryView.method
    val topPadding = ::GalleryTopPadding.method
    val bottomPadding = ::GalleryBottomPadding.method
    val hostFunction = androidView.parameterTypes[0]
    val callbackInvoke = hostFunction.getMethod("invoke", Any::class.java)
    val viewer = ::nativePhotoViewerTarget.result
    val media = viewer.mediaGetter.toMethod()
    bindGalleryModels(media)
    bindGalleryPagination()
    hookGalleryPhotoViewer(viewer, media)

    fun hostCallback(action: (Any) -> Any?): Any {
        val actionHandler = { proxy: Any, method: Method, args: Array<out Any?>? ->
            when (method.name) {
                "invoke" -> action(requireNotNull(args?.get(0)))
                "equals" -> proxy === args?.get(0)
                "hashCode" -> System.identityHashCode(proxy)
                "toString" -> ProfilePhotosGallery::class.java.simpleName
                else -> error("Unexpected gallery callback method: ${method.name}")
            }
        }
        return Proxy.newProxyInstance(classLoader, arrayOf(hostFunction), actionHandler)
    }

    // NexAlloy: Call the same AndroidView composable as the upstream bytecode patch.
    // Adapt Function1 instances in both directions because X has its own Kotlin class loader.
    val renderer = NewXTimelineBodyFingerprint.method
    val parameters = renderer.parameterTypes
    val success = NewXTimelineSuccessFingerprint.constructor.parameterTypes
    val timelineTypeIndex = parameters.indexOf(success[0])
    val itemsIndex = parameters.indexOf(success[1])
    val callbackIndex = parameters.indexOf(hostFunction)
    val itemClickIndex = ::GalleryItemClickIndex.result
    val paddingIndex = parameters.indexOf(topPadding.declaringClass)
    val modifierIndex = parameters.indexOf(androidView.parameterTypes[1])
    val composerIndex = parameters.indexOf(androidView.parameterTypes[3])
    check(listOf(timelineTypeIndex, itemsIndex, callbackIndex, paddingIndex, modifierIndex, composerIndex).all { it >= 0 })
    renderer.hookMethod {
        before { param ->
            val args = param.args
            if ((args[timelineTypeIndex] as? Enum<*>)?.name != "USER_PROFILE_PHOTOS" || !ProfilePhotosGallery.isEnabled()) {
                return@before
            }
            val items = args[itemsIndex] as List<*>
            val callback = args[callbackIndex]
            val onItemClick = args[itemClickIndex]?.let { nativeCallback ->
                { item: Any -> callbackInvoke.invoke(nativeCallback, item) }
            }
            val padding = args[paddingIndex]
            val top = topPadding.invoke(padding) as Float
            val bottom = bottomPadding.invoke(padding) as Float
            val factory = ProfilePhotosGallery.createFactory(items, callback, onItemClick, top, bottom)
            val update = ProfilePhotosGallery.createUpdater(items, callback, onItemClick, top, bottom)
            androidView.invoke(null, hostCallback(factory), args[modifierIndex], hostCallback(update), args[composerIndex], 0, 0)
            param.result = null
        }
    }
}

private fun galleryBridge(name: String, vararg types: Class<*>, resolve: (Array<Any?>) -> Any?) {
    ProfilePhotosGallery::class.java.getDeclaredMethod(name, *types).hookMethod {
        before { it.result = resolve(it.args) }
    }
}

private fun Field.readOn(value: Any?): Any? = if (declaringClass.isInstance(value)) get(value) else null

private fun PatchExecutor.bindGalleryModels(media: Method) {
    val moduleItems = ::TimelineModuleChildren.field
    val moduleItemContent = ::TimelineModuleItem.field
    galleryBridge("timelineModuleItems", Any::class.java) { moduleItems.readOn(it[0]) }
    galleryBridge("timelineModuleItemContent", Any::class.java) { moduleItemContent.readOn(it[0]) }
    galleryBridge("postMediaList", Any::class.java) {
        it[0]?.takeIf(media.declaringClass::isInstance)?.let { post -> media.invoke(post) }
    }
}

private fun PatchExecutor.bindGalleryPagination() {
    val loadMore = ::GalleryPagingEvent.constructor
    val trigger = loadMore.parameterTypes[0].getField("LAZY_LIST_SCROLL").get(null)
    val paginatorState = ::GalleryPaginatorState.method
    val value = GalleryPagingStateValue.method
    val needsMore = ::GalleryPagingNeedsMore.method
    val terminated = GalleryPagingTerminated.method
    val threshold = GalleryPagingThreshold.method

    galleryBridge("createPagingEvent") { loadMore.newInstance(trigger, 0, 0) }
    galleryBridge("createBottomPaginatorClassName") { paginatorState.declaringClass.name }
    galleryBridge("readPagingState", Any::class.java) { args ->
        val state = value.invoke(paginatorState.invoke(args[0]))
        arrayOf(needsMore.invoke(state), terminated.invoke(state), threshold.invoke(state))
    }
}

private fun PatchExecutor.hookGalleryPhotoViewer(viewer: NativePhotoViewerTarget, postMedia: Method) {
    val eventItem = ::GalleryEventItem.field
    val postResult = ::TimelinePostResult.field
    val clientEvent = ::TimelinePostClientEvent.field
    val referrer = viewer.referrerConstructor.toConstructor()
    val destination = viewer.routeConstructor.toConstructor()
    val navigate = viewer.navigationCall.toMethod()
    // Auxiliary constructor parameters (between the strings and the mask) default to 0 / null.
    val flags = viewer.viewerFlags
    val parameters = destination.parameterTypes
    val viewerDefaults = Array<Any?>(parameters.size - 6) { offset ->
        val index = offset + 6
        if (index == parameters.lastIndex) flags else when (parameters[index]) {
            Boolean::class.java -> false
            Byte::class.java -> 0.toByte()
            Short::class.java -> 0.toShort()
            Char::class.java -> 0.toChar()
            Int::class.java -> 0
            else -> null
        }
    }

    for ((handler, navigator) in listOf(
        ::GalleryUrtEventHandler.method to viewer.urtNavigator.toField(),
        ::GalleryDetailEventHandler.method to viewer.detailNavigator.toField(),
    )) {
        handler.hookMethod {
            before { param ->
                val item = eventItem.readOn(param.args[0]) ?: return@before
                val post = postResult.readOn(item) ?: return@before
                if (!referrer.parameterTypes[0].isInstance(post) || !postMedia.declaringClass.isInstance(item)) {
                    return@before
                }
                val index = ProfilePhotosGallery.takePendingPhotoIndex(item)
                if (index < 0) return@before
                val media = postMedia.invoke(item) as? List<*> ?: return@before
                ProfilePhotosGallery.reportGalleryTap(media.size, index)
                if (index !in media.indices) return@before

                val source = referrer.newInstance(post, null, null, clientEvent.readOn(item), null)
                val route = destination.newInstance(media, index, source, null, null, null, *viewerDefaults)
                navigate.invoke(navigator.get(param.thisObject), route, false)
                param.result = null
            }
        }
    }
}
