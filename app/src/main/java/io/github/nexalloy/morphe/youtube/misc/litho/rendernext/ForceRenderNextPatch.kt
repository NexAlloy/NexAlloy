/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/6685
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package io.github.nexalloy.morphe.youtube.misc.litho.rendernext

import android.content.Context
import android.view.View
import android.view.ViewGroup
import app.morphe.extension.shared.Logger
import app.morphe.extension.youtube.patches.ForceRenderNextPatch
import app.morphe.extension.youtube.settings.Settings
import io.github.nexalloy.PatchExecutor
import io.github.nexalloy.ScopedHook
import io.github.nexalloy.atLast
import io.github.nexalloy.createProxy
import io.github.nexalloy.morphe.setExtensionIsPatchIncluded
import io.github.nexalloy.morphe.shared.misc.proto.RenderNextEnablementCheckFingerprint
import io.github.nexalloy.morphe.youtube.insertLiteralOverride
import io.github.nexalloy.morphe.youtube.misc.litho.filter.renderNextFilterPatch
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_50_or_greater
import io.github.nexalloy.morphe.youtube.misc.sectionlist.SectionListControllerConstructorFingerprint
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Proxy

private const val TEXT_ENGINE_FLAG = 45900114L
internal const val RENDER_NEXT_UI_FLAG = 45649743L
internal const val RENDER_NEXT_SHORTS_OVERLAY_FLAG = 45649742L

internal val forceRenderNextPatch = patch(
    description = "Adds an option to draw the layout components with RenderNext instead of Litho."
) {
    dependsOn(VersionCheck, renderNextFilterPatch)
    // Forcing RenderNext is more stable with the latest versions than with the earlier ones.
    if (!is_21_50_or_greater) return@patch

    setExtensionIsPatchIncluded(ForceRenderNextPatch::class.java)
    // The elements of the lists, such as the feed. The filter checks the bytes first so the
    // elements that a Litho filter hides stay in Litho.
    // NexAlloy: forceRenderNextElement returns its input when forcing is off at startup.
    // Keep the presenter fixes below for lists where YouTube chooses RenderNext itself.
    val force = Settings.FORCE_RENDERNEXT.get()
    if (force) {
        val check = RenderNextEnablementCheckFingerprint.method
        ::renderNextEnablementCheckResults.dexMethodList.forEach { converter ->
            converter.hookMethod(scopedHook(check) {
                after {
                    if (innerDepth == 0 && !it.hasThrowable()) {
                        it.result = ForceRenderNextPatch.forceRenderNextElement(it.result as Boolean)
                    }
                }
            })
        }
    }

    // The elements that the app draws with RenderNext in a view of their own, such as the
    // headers of the You tab and of the channels. Their presentation can lack the services
    // of RenderNext, and then the element stays empty.
    hookElementsServices()

    // The configuration of RenderNext, the features of the drawing of the elements.
    // Each flag is turned on where it is read, but the flag that draws the texts with a paragraph
    // of native code, which is turned off: the paragraph is released once laid out, and the
    // patches can't read or replace these texts, such as the likes and the views of the videos,
    // the titles of DeArrow and the dislikes of the player.
    // NexAlloy: Morphe patches every flag read in RenderNextConfigFingerprint.
    // With forcing off, forceRenderConfigFlag returns its input. Only TEXT_ENGINE_FLAG
    // still changes. Keep the per-reader hooks to preserve the order of debug overrides.
    if (!force && !Logger.isDebugEnabled()) {
        val config = ScopedHook()
        RenderNextConfigFingerprint.hookMethod(config)
        insertLiteralOverride(TEXT_ENGINE_FLAG) { enabled ->
            if (config.outerParam.get() != null) ForceRenderNextPatch.disableRenderTextEngineFlag(enabled)
            else enabled
        }
    } else {
        ::renderNextConfigFlagReaders.dexMethodList.forEach { reader ->
            RenderNextConfigFingerprint.hookMethod(scopedHook(reader.toMethod()) {
                after {
                    if (innerDepth != 0 || it.hasThrowable()) return@after
                    val enabled = it.result as Boolean
                    it.result = if (it.args.atLast(2) == TEXT_ENGINE_FLAG) {
                        ForceRenderNextPatch.disableRenderTextEngineFlag(enabled)
                    } else {
                        ForceRenderNextPatch.forceRenderConfigFlag(enabled)
                    }
                }
            })
        }
    }

    // Some lists, such as the menu of the player, have no presenter for the elements drawn
    // with RenderNext, and draw them as an empty space. These lists are given the presenter
    // of the other lists, as the app does when it draws these lists with RenderNext.
    hookPresenterViewPool()

    // The images are loaded with the application context, which has no theme of the app. The color
    // of a tinted icon, such as the one of a like notification, is of the theme, and the app
    // crashes without it.
    ImageSourceTintFingerprint.hookMethod(scopedHook(::imageSourceTintColor.method) {
        before {
            if (innerDepth == 0) it.args[0] = ForceRenderNextPatch.getThemedContext(it.args[0] as Context)
        }
    })

    // A touch can remove a touch listener of a list, but the lists read the number of listeners only
    // once before the loop that calls them, and the app crashes.
    // Xposed cannot update the loop bound. Finish a shortened loop with its normal result:
    // false when searching for an interceptor, true when cancelling the other listeners.
    ::recyclerViewItemTouchListeners.dexMethodList.forEach { method ->
        val intercepted = method.name == "onInterceptTouchEvent"
        method.hookMethod {
            after { param ->
                val error = param.throwable as? IndexOutOfBoundsException ?: return@after
                // Leave exceptions thrown inside a listener untouched.
                val frames = error.stackTrace
                val get = frames.indexOfFirst { it.className == "java.util.ArrayList" && it.methodName == "get" }
                if (get < 0) return@after
                val caller = frames.getOrNull(get + 1) ?: return@after
                if (caller.className == method.declaredClassName && caller.methodName == method.name) {
                    param.result = intercepted
                }
            }
        }
    }

    // The elements outside of the lists, such as the overlay of the Shorts player.
    hookRenderNextUiWidth()

    // The Shorts player also reads these flags to keep its overlay.
    insertLiteralOverride(RENDER_NEXT_UI_FLAG, ForceRenderNextPatch::forceRenderNextUi)
    insertLiteralOverride(RENDER_NEXT_SHORTS_OVERLAY_FLAG, ForceRenderNextPatch::forceRenderNextUi)
}

private fun PatchExecutor.hookElementsServices() {
    val context = ::renderNextPresenterContext.field
    val getter = ::renderNextServicesGetter.method
    val supplier = getter.declaringClass
    val servicesType = classLoader.loadClass("com.google.android.libraries.multiplatform.elements.ElementsServices")
    RenderNextElementsViewPresenterFingerprint.hookMethod(scopedHook(::renderNextPresentationLookup.method) {
        after {
            if (innerDepth != 0 || it.hasThrowable() || it.thisObject !== outerParam.args[0] ||
                it.args[0] != "RenderNextPresenter.ELEMENTS_SERVICES_KEY") return@after

            // NexAlloy: the presenter expects a supplier. Resolve it once and let the extension
            // replace missing services from the same context or the last created list.
            val original = it.result
            val services = try {
                if (supplier.isInstance(original)) getter.invoke(original) else null
            } catch (e: InvocationTargetException) {
                it.throwable = e.targetException
                return@after
            }
            val resolved = ForceRenderNextPatch.getElementsServices(
                services?.takeIf(servicesType::isInstance), context.get(outerParam.thisObject) as Context
            )
            it.result = resolved?.let { value ->
                Proxy.newProxyInstance(classLoader, arrayOf(supplier)) { proxy, method, args ->
                    when (method.name) {
                        "equals" -> proxy === args?.firstOrNull()
                        "hashCode" -> System.identityHashCode(proxy)
                        "toString" -> value.toString()
                        else -> value
                    }
                }
            }
        }
    })

    // NexAlloy: a channel opened from a cold start can create a section list without the
    // standalone decorator. Both lists have a supplier before the header is presented.
    fun rememberSupplier(provider: Any?) {
        if (provider == null) return
        val decorator = provider.createProxy { reference ->
            ForceRenderNextPatch.ElementsServicesDecoratorInterface {
                reference.get()?.let { getter.invoke(it) }
            }
        }
        ForceRenderNextPatch.setElementsServicesDecorator(decorator)
    }

    val supplierField = ::elementsServicesSupplier.field
    ElementsServicesDecoratorConstructorFingerprint.hookMethod {
        after { if (!it.hasThrowable()) rememberSupplier(supplierField.get(it.thisObject)) }
    }
    val sectionSupplier = ::sectionListElementsServicesSupplier.field
    SectionListControllerConstructorFingerprint.hookMethod {
        after { if (!it.hasThrowable()) rememberSupplier(sectionSupplier.get(it.thisObject)) }
    }
}

private fun PatchExecutor.hookPresenterViewPool() {
    val elementClass = ::renderNextElementClass.clazz
    PresenterViewPoolConstructorFingerprint.hookMethod {
        before {
            ForceRenderNextPatch.setRenderNextPresenterProvider(
                it.args[0] as Map<*, *>, it.args[1] as Map<*, *>, elementClass
            )
        }
    }

    val viewTypes = ::presenterViewTypes.field
    val factory = ::providerPresenterFactoryConstructor.constructor
    val register = RegisterPresenterFactoryFingerprint.method
    PresenterViewTypeFingerprint.hookMethod {
        before {
            val item = it.args[0] ?: return@before
            if (!elementClass.isInstance(item)) return@before
            // NexAlloy: the registry uses the superclass as the key for AutoValue models.
            val type = item.javaClass
            val key = if (type.simpleName.startsWith("AutoValue_")) type.superclass else type
            val provider = ForceRenderNextPatch.getMissingRenderNextPresenterProvider(
                viewTypes.get(it.thisObject) as Map<*, *>, key, elementClass
            ) ?: return@before
            register.invoke(it.thisObject, key, factory.newInstance(provider))
        }
    }
}

private fun PatchExecutor.hookRenderNextUiWidth() {
    // NexAlloy: Litho receives the same width argument. Only the RenderNext branch checks
    // the mode and passes the size to its constructor, so leave the shared argument intact.
    fun widthSpec(args: Array<out Any?>) =
        ForceRenderNextPatch.getRenderNextUiWidthSpec(args[0] as ViewGroup, args[4] as Int)

    RenderNextUiPresenterFingerprint.hookMethod(scopedHook(
        ::renderNextUiWidthCheck.method to {
            before {
                if (innerDepth == 0 && it.args[0] == false && it.args[1] == "Presenting RenderNext UI with unknown width") {
                    it.args[0] = View.MeasureSpec.getMode(widthSpec(outerParam.args)) != View.MeasureSpec.UNSPECIFIED
                }
            }
        },
        ::renderNextUiConstructor.constructor to {
            before {
                if (innerDepth != 0) return@before
                it.args[2] = View.MeasureSpec.getSize(widthSpec(outerParam.args))
            }
        }
    ))
}
