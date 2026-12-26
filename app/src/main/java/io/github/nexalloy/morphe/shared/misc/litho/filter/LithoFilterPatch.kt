package io.github.nexalloy.morphe.shared.misc.litho.filter

import app.morphe.extension.shared.patches.components.Filter
import app.morphe.extension.shared.patches.components.LithoFilterPatch
import app.morphe.extension.shared.patches.components.LithoFilterPatch.ElementBytesInterface
import de.robv.android.xposed.XposedHelpers
import io.github.nexalloy.Patch
import io.github.nexalloy.PatchExecutor
import io.github.nexalloy.createProxy
import io.github.nexalloy.hookMethod
import io.github.nexalloy.morphe.shared.misc.litho.context.ConversionContext
import io.github.nexalloy.morphe.shared.misc.litho.context.commandEventDataDecorators
import io.github.nexalloy.morphe.shared.misc.proto.ParsedMessageEncodeFingerprint
import io.github.nexalloy.morphe.youtube.insertLiteralOverride
import io.github.nexalloy.new
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook
import java.util.concurrent.ThreadPoolExecutor

fun addLithoFilter(filter: Filter){
    LithoFilterPatch.addFilter(filter)
}

/**
 * Shared Litho component filter factory used by both YouTube and YT Music.
 *
 * The following patch inserts a hook into the method that parses the bytes into a ComponentContext.
 * This method contains a StringBuilder object that represents the pathBuilder of the component.
 * The pathBuilder is used to filter components by their path.
 *
 * Additionally, the method contains a reference to the component's identifier.
 * The identifier is used to filter components by their identifier.
 *
 * The protobuf buffer is passed along from a different injection point before the filtering occurs.
 * The buffer is a large byte array that represents the component tree.
 * This byte array is searched for strings that indicate the current component.
 *
 * All modifications done here must allow all the original code to still execute
 * even when filtering, otherwise memory leaks or poor app performance may occur.
 *
 * The following pseudocode shows how this patch works:
 *
 * class ComponentContextParser {
 *    public Component parseComponent() {
 *        ...
 *
 *        if (extensionClass.shouldFilter()) {  // Inserted by this patch.
 *            return emptyComponent;
 *        }
 *        return originalUnpatchedComponent; // Original code.
 *    }
 * }
 *
 * @param overrideUpbFeatureFlag Whether to override the A/B feature flag that enables Upb-native
 *                               protobuf parsing (only present on older YouTube; absent in Music).
 * @param removeFilteredListItems Remove fully filtered elements from their backing lists.
 * @param block Callback to add app-specific dependencies (sharedExtensionPatch, conversionContextPatch,
 *              versionCheckPatch, and any app-specific fixes).
 */
internal fun sharedLithoFilterPatch(
    overrideUpbFeatureFlag: () -> Boolean,
    removeFilteredListItems: Boolean,
    hasReorderedListSections: () -> Boolean = { false },
    block: PatchExecutor.() -> Unit,
): Patch = patch(
    description = "Hooks the method which parses the bytes into a ComponentContext to filter components."
) {
    block()

    // region Hook the method that parses bytes into a ComponentContext.

    // Return an EmptyComponent instead of the original component if the filterState method returns true.

    val buttonViewModelThreadLocal = ThreadLocal<Any?>()
    ComponentCreateFingerprint.hookMethod(scopedHook(::buttonViewModelReceiver.method) {
        before {
            buttonViewModelThreadLocal.set(it.args[0])
        }
    })

    ComponentCreateFingerprint.hookMethod {
        val emptyComponentClazz = ::emptyComponentClass.clazz
        val protoBufferEncodeMethod = ParsedMessageEncodeFingerprint.method
        val protoBufferEncodeClass = ParsedMessageEncodeFingerprint.declaredClass
        val accessibilityIdMethod = ::AccessibilityIdMethod.method
        val accessibilityTextMethod = ::accessibilityTextMethod.method
        after { param ->
            val conversion = param.args[1]
            val element = param.args[2]
            // Encode the host message only if a matching filter needs its bytes.
            val elementBytes = if (protoBufferEncodeClass.isInstance(element)) {
                ElementBytesInterface { protoBufferEncodeMethod.invoke(element) as ByteArray? }
            } else null
            val buttonViewModel = buttonViewModelThreadLocal.get()
            buttonViewModelThreadLocal.remove()
            val accessibilityId = buttonViewModel?.let { accessibilityIdMethod(it) as String? }
            val accessibilityText = buttonViewModel?.let { accessibilityTextMethod(it) as String? }

            if (LithoFilterPatch.isFiltered(
                    ConversionContext(conversion),
                    elementBytes,
                    accessibilityId,
                    accessibilityText
                )
            ) {
                param.result = emptyComponentClazz.new()
            }
        }
    }

    //endregion

    // region Remove the items of the lists whose whole element is filtered.

    if (removeFilteredListItems) {
        val decorators = CommandEventDataDecoratorsFingerprint.method
        val dataField = ::listItemDecoratorDataField.field
        val itemField = ::listItemDataField.field
        val holderField = ::listItemDecoratorHolderField.field
        val elementItem = ElementItemConstructorFingerprint.declaredClass
        commandEventDataDecorators = { context ->
            (decorators.invoke(context) as? List<*>)?.map { decorator ->
                // The decorator of an element laid out on the main thread is in a holder.
                // Other items, such as native items, can show more than the element.
                val held = holderField.declaringClass.isInstance(decorator)
                if (held || dataField.declaringClass.isInstance(decorator)) {
                    object : LithoFilterPatch.ListItemDecoratorInterface {
                        override fun patch_getListItem(): Any? {
                            val current = if (held) holderField.get(decorator) else decorator
                            if (!dataField.declaringClass.isInstance(current)) return null
                            val item = dataField.get(current)?.let { itemField.get(it) }
                            return if (!held || elementItem.isInstance(item)) item else null
                        }
                    }
                } else decorator
            }
        }

        // Keep the observable lists, to remove the items from them.
        ObservableListConstructorFingerprint.hookMethod {
            after { LithoFilterPatch.addObservableList(it.thisObject as List<*>) }
        }

        val gridBytes = ::gridElementBytesField.field
        // The filters cannot see elements hidden by removing their bytes (including CSS
        // elements rejected by RenderNext). Remove the item once its constructor stores them.
        ElementItemConstructorFingerprint.hookMethod {
            after {
                if (!it.hasThrowable()) {
                    LithoFilterPatch.removeHiddenElementListItem(it.thisObject, gridBytes.get(it.thisObject) as? ByteArray)
                }
            }
        }

        val itemsField = ::listSectionItemsField.field
        val removeItem = ListSectionRemoveItemFingerprint.method
        val isGrid = ::listSectionIsGridMethod.method
        val layOutRows = ::listSectionLayOutRowsMethod.method
        val updateSection = ::listSectionUpdateMethod.method
        val proxyKey = "lithoListSection"
        removeItem.declaringClass.declaredConstructors.forEach { constructor ->
            constructor.hookMethod {
                after {
                    if (XposedHelpers.getAdditionalInstanceField(it.thisObject, proxyKey) != null) return@after
                    val proxy = it.thisObject.createProxy { impl ->
                        LithoFilterPatch.ListSectionInterface { item ->
                            val section = impl.get() ?: return@ListSectionInterface false
                            val items = itemsField.get(section) as List<*>
                            val position = items.indexOf(item)
                            val contains = position >= 0
                            if (contains) {
                                val wasGrid = isGrid.invoke(section) as Boolean
                                removeItem.invoke(section, item)
                                if (wasGrid) {
                                    (itemsField.get(section) as List<*>).drop(position).forEach { remaining ->
                                        if (gridBytes.declaringClass.isInstance(remaining)) {
                                            LithoFilterPatch.moveGridItemBack(gridBytes.get(remaining) as? ByteArray)
                                        }
                                    }
                                }
                                if (wasGrid && !(isGrid.invoke(section) as Boolean) &&
                                    (itemsField.get(section) as List<*>).isNotEmpty()) {
                                    layOutRows.invoke(section)
                                    updateSection.invoke(section)
                                }
                            }
                            contains
                        }
                    }
                    XposedHelpers.setAdditionalInstanceField(it.thisObject, proxyKey, proxy)
                    LithoFilterPatch.addListSection(proxy)
                }
            }
        }
        ListSectionReleaseFingerprint.hookMethod {
            before {
                val proxy = XposedHelpers.getAdditionalInstanceField(it.thisObject, proxyKey)
                    as? LithoFilterPatch.ListSectionInterface
                if (proxy != null) LithoFilterPatch.removeListSection(proxy)
            }
        }
    }

    if (removeFilteredListItems && hasReorderedListSections()) {
        val listsField = ::reorderedSectionListsField.field
        val listField = ::reorderedSectionListField.field
        val remove = ReorderedListSectionRemoveListFingerprint.method
        val count = ::reorderedListItemCountMethod.method
        val contains = listField.type.getMethod("contains", Any::class.java)
        val sectionClass = ReorderedListSectionFingerprint.declaredClass
        val proxyKey = "lithoReorderedSection"
        sectionClass.declaredConstructors.forEach { constructor ->
            constructor.hookMethod {
                after {
                    if (XposedHelpers.getAdditionalInstanceField(it.thisObject, proxyKey) != null) return@after
                    val proxy = it.thisObject.createProxy { reference ->
                        LithoFilterPatch.ListSectionInterface { item ->
                            val section = reference.get() ?: return@ListSectionInterface false
                            val lists = listsField.get(section) as List<*>
                            val list = lists.asReversed().map { holder -> listField.get(holder) }.firstOrNull { child ->
                                !sectionClass.isInstance(child) && count.invoke(child) == 1 &&
                                        contains.invoke(child, item) == true
                            } ?: return@ListSectionInterface false
                            if (remove.parameterCount == 2) remove.invoke(section, list, true)
                            else remove.invoke(section, list)
                            true
                        }
                    }
                    XposedHelpers.setAdditionalInstanceField(it.thisObject, proxyKey, proxy)
                    LithoFilterPatch.addListSection(proxy)
                }
            }
        }
    }

    // TODO: Port list observer removal/reload callbacks and scroll-position remapping.
    // endregion

    if (removeFilteredListItems) {
        val alpha = ::stickyHeaderAlphaField.field
        StickyHeaderRestoreItemFingerprint.hookMethod {
            before { if (alpha.getFloat(it.thisObject) == 0f) alpha.setFloat(it.thisObject, 1f) }
        }

        val listField = ::stickyHeaderListField.field
        val indexField = ::stickyHeaderIndexField.field
        val entriesField = ::stickyHeaderEntriesField.field
        val positionField = ::stickyHeaderPositionField.field
        val savedPosition = ::stickyHeaderSavedPositionField.field
        val ownerField = ::stickyHeaderOwnerField.field
        StickyHeaderCreateFingerprint.hookMethod {
            before {
                val owner = ownerField.get(it.thisObject)
                // The same R8 runnable may also handle unrelated tasks.
                if (!listField.declaringClass.isInstance(owner)) return@before
                val list = listField.get(owner)
                val index = indexField.getInt(list)
                if (index < 0) return@before
                val entries = entriesField.get(list) as List<*>
                it.setObjectExtra("stickyHeaderSavedPosition", savedPosition.getInt(it.thisObject))
                // Update every use, including RecyclerView's lookup of the original item.
                savedPosition.setInt(it.thisObject, positionField.getInt(entries[index]))
            }
            after {
                (it.getObjectExtra("stickyHeaderSavedPosition") as? Int)?.let { original ->
                    savedPosition.setInt(it.thisObject, original)
                }
            }
        }
    }

    // region Change Litho thread executor to 1 thread to fix layout issue in unpatched YouTube.

    LithoThreadExecutorFingerprint.hookMethod {
        before {
            it.args[0] = LithoFilterPatch.getExecutorCorePoolSize(it.args[0] as Int)
            it.args[1] = LithoFilterPatch.getExecutorMaxThreads(it.args[1] as Int)
        }
    }

    // The host inherits these callbacks. Only observe the Litho executor.
    val executor = LithoThreadExecutorFingerprint.declaredClass
    ThreadPoolExecutor::class.java.getDeclaredMethod(
        "beforeExecute", Thread::class.java, Runnable::class.java
    ).hookMethod {
        before { if (executor.isInstance(it.thisObject)) LithoFilterPatch.onLayoutStarted() }
    }
    ThreadPoolExecutor::class.java.getDeclaredMethod(
        "afterExecute", Runnable::class.java, Throwable::class.java
    ).hookMethod {
        before {
            if (executor.isInstance(it.thisObject)) {
                LithoFilterPatch.onLayoutFinished(it.thisObject as ThreadPoolExecutor)
            }
        }
    }

    // endregion

    // region A/B test of new Litho native code.

    // Turn off a feature flag that enables native code of protobuf parsing (Upb protobuf).
    // If this is enabled, then the litho protobuffer hook will always show an empty buffer
    // since it's no longer handled by the hooked Java code.
    if (overrideUpbFeatureFlag()) {
        insertLiteralOverride(45419603L)
    }

    // endregion
}
