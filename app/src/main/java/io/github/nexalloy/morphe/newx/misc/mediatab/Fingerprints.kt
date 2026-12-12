/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.misc.mediatab

import io.github.nexalloy.AllowAbstract
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.checkCast
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findClassDirect
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.string
import org.luckypray.dexkit.DexKitBridge
import org.luckypray.dexkit.result.MethodData
import org.luckypray.dexkit.util.DexSignUtil.getTypeSign

private const val OBJECT = "Ljava/lang/Object;"
private const val STRING = "Ljava/lang/String;"
private const val LIST = "Ljava/util/List;"
private const val PROFILE = "Lcom/x/profile/"
private const val FEATURE_SWITCH_REPOSITORY = "Lcom/x/featureswitches/FeatureSwitchesRepositoryImpl;"
private const val PROFILE_TIMELINE = "${PROFILE}timeline/"
private const val URT_UI_SCOPE = "Lcom/x/urt/ui/"
private const val FLOW = "Lkotlinx/coroutines/flow/"
private const val IMMUTABLE_COLLECTIONS = "Lkotlinx/collections/immutable/"
private const val MODEL = "Lcom/x/models/"
private const val TIMELINE_MODEL_SCOPE = "${MODEL}timelines/"
private const val ITEMS = "${TIMELINE_MODEL_SCOPE}items/"
private const val PAGING = "Lcom/x/urt/paging/"
private const val NAVIGATION = "Lcom/x/navigation/"
private const val PADDING = "Landroidx/compose/foundation/layout/"
private const val MODIFIER = "Landroidx/compose/ui/Modifier;"
private const val COMPOSER = "Landroidx/compose/runtime/Composer;"
private const val FUNCTION1 = "Lkotlin/jvm/functions/Function1;"
private const val FUNCTION2 = "Lkotlin/jvm/functions/Function2;"
private const val FUNCTION3 = "Lkotlin/jvm/functions/Function3;"

internal object ProfileFeatureSwitch : Fingerprint(
    definingClass = FEATURE_SWITCH_REPOSITORY,
    name = "getBoolean",
    parameters = listOf(STRING, "Z"),
    returnType = "Z",
)

internal object ProfileFeatureSwitchPeek : Fingerprint(
    definingClass = FEATURE_SWITCH_REPOSITORY,
    name = "peekBoolean",
    parameters = listOf(STRING, "Z"),
    returnType = "Z",
)

private object CombinedProfileTimeline : Fingerprint(
    definingClass = PROFILE_TIMELINE,
    name = "<init>",
    filters = listOf(
        methodCall(smali = "Ljava/util/List;->contains(Ljava/lang/Object;)Z"),
        methodCall(definingClass = FLOW, parameters = listOf(OBJECT), returnType = FLOW, opcode = Opcode.INVOKE_STATIC),
        fieldAccess(definingClass = "this", type = PROFILE, opcode = Opcode.IPUT_OBJECT),
    ),
)

internal val CombinedProfileTimelineConstructor = findMethodDirect {
    CombinedProfileTimeline.match().method.also {
        check(it.paramTypes.take(2).map { type -> type.descriptor }.let { types ->
            types[0] == LIST && types[1].startsWith(PROFILE)
        })
    }
}

internal val InitialSubTabFlowFactory = findMethodDirect {
    CombinedProfileTimeline.instructionMatches[1].instruction.methodRef!!
}

internal val PendingProfileTab = findFieldDirect {
    val pending = CombinedProfileTimeline.instructionMatches.last().instruction.fieldRef!!
    check(pending.type!!.descriptor == CombinedProfileTimeline().paramTypes[1].descriptor)
    pending
}

private fun isDirectDescriptorInScope(type: String, scope: String): Boolean =
    type.startsWith(scope) && !type.removePrefix(scope).removeSuffix(";").contains('/')

private fun isNewXTimelineBody(method: MethodData): Boolean {
    val parameters = method.paramTypeNames.map(::getTypeSign)
    val timelineListDescriptor =
        parameters.singleOrNull { isDirectDescriptorInScope(it, IMMUTABLE_COLLECTIONS) }
            ?: return false
    if (parameters.count { isDirectDescriptorInScope(it, TIMELINE_MODEL_SCOPE) } != 1) return false
    if (parameters.count { it == MODIFIER } != 1) return false
    if (parameters.count { it == COMPOSER } != 1) return false
    val composerIndex = parameters.indexOf(COMPOSER)
    if (parameters.drop(composerIndex + 1) != listOf("I")) return false

    val instructions = method.instructions
    return instructions.withIndex().any { (index, instruction) ->
        if (instruction.opcode != Opcode.NEW_INSTANCE.opCode) return@any false
        val lambdaType = instruction.classRef?.descriptor ?: return@any false
        if (!lambdaType.startsWith(URT_UI_SCOPE)) return@any false
        instructions.asSequence().drop(index + 1).take(32).any constructorCall@{ constructorInstruction ->
            if (constructorInstruction.opcode != Opcode.INVOKE_DIRECT.opCode &&
                constructorInstruction.opcode != Opcode.INVOKE_DIRECT_RANGE.opCode
            ) return@constructorCall false
            val constructor = constructorInstruction.methodRef ?: return@constructorCall false
            if (constructor.name != "<init>" || getTypeSign(constructor.className) != lambdaType) {
                return@constructorCall false
            }
            val constructorParameters = constructor.paramTypeNames.map(::getTypeSign)
            constructorParameters.firstOrNull() == FUNCTION3 &&
                constructorParameters.count { it == timelineListDescriptor } == 1 &&
                constructorParameters.none { it == MODIFIER } &&
                constructorParameters.any { it.startsWith(PAGING) } &&
                constructorParameters.any { it == FUNCTION1 }
        }
    }
}

/** The URT timeline body. Owner and method names are release-specific. */
internal object NewXTimelineBodyFingerprint : Fingerprint(
    definingClass = URT_UI_SCOPE,
    isStatic = true,
    returnType = "V",
    // NexAlloy: The timeline list, timeline type, modifier, composer, and changed flags are required.
    custom = { paramCount(min = 5) },
) {
    override fun matchesMethod(method: MethodData) = isNewXTimelineBody(method)
}

internal object ComposeGalleryView : Fingerprint(
    definingClass = "Landroidx/compose/ui/viewinterop/",
    isStatic = true,
    parameters = listOf(FUNCTION1, MODIFIER, FUNCTION1, COMPOSER, "I", "I"),
    returnType = "V",
)

private object PaddingValues : Fingerprint(
    definingClass = PADDING,
    name = "toString",
    strings = listOf("PaddingValues(start=", ", top=", ", bottom="),
    filters = List(4) { fieldAccess(definingClass = "this", opcode = Opcode.IGET, type = "F") },
)

@get:AllowAbstract
internal val GalleryTopPadding = findMethodDirect {
    resolvePaddingAccessor(1)
}

@get:AllowAbstract
internal val GalleryBottomPadding = findMethodDirect {
    resolvePaddingAccessor(3)
}

private fun DexKitBridge.resolvePaddingAccessor(index: Int): MethodData {
    val match = PaddingValues.match()
    val field = match.instructionMatches[index].instruction.fieldRef!!
    val owner = match.method.declaredClass!!
    val accessor = Fingerprint(
        definingClass = owner.descriptor,
        parameters = emptyList(),
        returnType = "F",
        filters = listOf(fieldAccess(reference = { field })),
    )()
    return owner.interfaces.single().methods.single { it.name == accessor.name }
}

private class TimelineItemField(label: String, type: String) : Fingerprint(
    definingClass = ITEMS,
    name = "toString",
    filters = listOf(string(label), fieldAccess(definingClass = "this", type = type, opcode = Opcode.IGET_OBJECT)),
)

private val moduleItems = TimelineItemField("UrtTimelineModule(innerContent=", LIST)
private val moduleItem = TimelineItemField("UrtTimelineModuleItem(item=", ITEMS)
private val contextualPost = TimelineItemField("UrtTimelinePost(postResult=", MODEL)
private val clientEventInfo = Fingerprint(
    definingClass = ITEMS,
    name = "toString",
    strings = listOf("UrtTimelinePost(postResult="),
    filters = listOf(string(", clientEventInfo="), fieldAccess(definingClass = "this", type = MODEL, opcode = Opcode.IGET_OBJECT)),
)
internal val GalleryModuleItems = findFieldDirect { moduleItems.instructionMatches.last().instruction.fieldRef!! }
internal val GalleryModuleItemContent = findFieldDirect { moduleItem.instructionMatches.last().instruction.fieldRef!! }
internal val GalleryPostResult = findFieldDirect { contextualPost.instructionMatches.last().instruction.fieldRef!! }
internal val GalleryPostClientEvent = findFieldDirect { clientEventInfo.instructionMatches.last().instruction.fieldRef!! }

@get:AllowAbstract
internal val GalleryPostMedia = findMethodDirect {
    // NexAlloy: The current post interface has two immutable list getters. Use the one
    // called by the post renderer when it builds its media viewer destination.
    PhotoDestinationProducer.instructionMatches.first().instruction.methodRef!!
}

private object PhotoDestinationProducer : Fingerprint(
    definingClass = "Lcom/x/urt/items/post/",
    parameters = listOf(MODEL, MODEL, STRING, "Z", "Z"),
    returnType = NAVIGATION,
    filters = listOf(
        methodCall(definingClass = MODEL, parameters = emptyList(), returnType = IMMUTABLE_COLLECTIONS),
        methodCall(definingClass = NAVIGATION, name = "<init>", parameters = listOf(
            LIST, "I", NAVIGATION, STRING, STRING, STRING, "Z", "Z", "I",
        )),
    ),
)

internal val PhotoViewerDestination = findMethodDirect {
    PhotoDestinationProducer.instructionMatches.last().instruction.methodRef!!
}

internal val PhotoViewerReferrer = findMethodDirect {
    PhotoViewerDestination().paramTypes[2].methods.single {
        it.name == "<init>" && it.paramTypes.map { type -> type.descriptor }.let { types ->
            types.size == 5 && types[0].startsWith(MODEL) && types[4] == STRING
        }
    }
}

private object PhotoItemEvent : Fingerprint(
    definingClass = "Lcom/x/urt/",
    name = "toString",
    filters = listOf(string("ItemDisposed(item="), fieldAccess(definingClass = "this", type = ITEMS)),
)

internal val GalleryEventItem = findFieldDirect {
    PhotoItemEvent.instructionMatches.last().instruction.fieldRef!!
}

private class PhotoEventHandler(owner: String) : Fingerprint(
    definingClass = owner,
    returnType = "V",
    parameters = listOf("Lcom/x/urt/"),
    filters = listOf(fieldAccess(reference = { GalleryEventItem() })),
)

internal val GalleryUrtEventHandler: Fingerprint = PhotoEventHandler("Lcom/x/urt/")

// NexAlloy: The detail handler can receive a broader event type and read the same photo event subtype.
internal val GalleryDetailEventHandler: Fingerprint = PhotoEventHandler("Lcom/x/postdetail/")

private fun MethodData.isRouteNavigation(): Boolean =
    returnType?.descriptor == "V" && paramTypes.size == 2 &&
        paramTypes[0].descriptor.startsWith(NAVIGATION) && paramTypes[1].descriptor == "Z"

internal val UrtPhotoNavigator = findFieldDirect {
    GalleryUrtEventHandler().declaredClass!!.fields.single {
        val type = it.type!!
        type.descriptor.startsWith(NAVIGATION) && type.methods.any(MethodData::isRouteNavigation)
    }
}

@get:AllowAbstract
internal val NavigateToPhoto = findMethodDirect {
    UrtPhotoNavigator().type!!.methods.single(MethodData::isRouteNavigation)
}

internal val DetailPhotoNavigator = findFieldDirect {
    val type = UrtPhotoNavigator().type!!.descriptor
    GalleryDetailEventHandler().declaredClass!!.fields.single { it.type!!.descriptor == type }
}

private object PagingEventModel : Fingerprint(
    definingClass = PAGING,
    name = "toString",
    strings = listOf("LoadMore(trigger=", ", visibleIndex=", ", itemCount="),
)

internal val GalleryPagingEvent = findMethodDirect {
    PagingEventModel().declaredClass!!.methods.single {
        it.name == "<init>" && it.paramTypes.map { type -> type.descriptor }.let { types ->
            types.size == 3 && types[0].startsWith("Lcom/x/scribing/analytics/pagination/") &&
                types.drop(1) == listOf("I", "I")
        }
    }
}

private object BottomPagination : Fingerprint(
    definingClass = "${PAGING}bottom/",
    strings = listOf("Duplicate bottom cursor request. Dropped."),
    filters = listOf(
        methodCall(definingClass = FLOW, name = "getValue", parameters = emptyList(), returnType = OBJECT),
        checkCast("${PAGING}bottom/", location = MatchAfterWithin(3)),
    ),
)

internal val GalleryPaginatorState = findMethodDirect {
    BottomPagination().declaredClass!!.methods.single {
        it.paramTypes.isEmpty() && it.returnType!!.descriptor.startsWith(FLOW)
    }
}

@get:AllowAbstract
internal val GalleryPagingStateValue = findMethodDirect {
    GalleryPaginatorState().returnType!!.methods.singleOrNull { it.name == "getValue" && it.paramTypes.isEmpty() }
        ?: BottomPagination.instructionMatches.first().instruction.methodRef!!
}

internal val PagingStateInterface = findClassDirect {
    BottomPagination.instructionMatches[1].instruction.classRef!!.interfaces
        .single { it.descriptor.startsWith(PAGING) }
}

private val SCROLL_TRIGGER_PARAMETERS = listOf(PAGING, "Landroidx/compose/foundation/lazy/", FUNCTION2, COMPOSER, "I")

// The native scroll trigger reads the threshold and decides whether to fetch another page.
private object BottomPaginationScrollTrigger : Fingerprint(
    isStatic = true,
    returnType = "V",
    // NexAlloy: X 12.51 reorders the parameters, so match them as a set.
    custom = { paramCount(SCROLL_TRIGGER_PARAMETERS.size) },
    filters = listOf(
        methodCall(
            definingClass = { PagingStateInterface().descriptor },
            parameters = emptyList(),
            returnType = "I",
        ),
    ),
) {
    override fun matchesMethod(method: MethodData): Boolean {
        val parameters = method.paramTypes.map { it.descriptor }
        return SCROLL_TRIGGER_PARAMETERS.all { type -> parameters.count { it.startsWith(type) } == 1 }
    }
}

internal val GalleryPagingTerminated = findMethodDirect {
    PagingStateInterface().methods.single {
        it.name == "isTerminated" && it.paramTypes.isEmpty() && it.returnType!!.descriptor == "Z"
    }
}

@get:AllowAbstract
internal val GalleryPagingNeedsMore = findMethodDirect {
    val state = PagingStateInterface().descriptor
    val terminated = GalleryPagingTerminated().descriptor
    BottomPaginationScrollTrigger.match().method.invokes.single {
        it.declaredClass?.descriptor == state && it.paramTypes.isEmpty() &&
            it.returnType?.descriptor == "Z" && it.descriptor != terminated
    }
}

@get:AllowAbstract
internal val GalleryPagingThreshold = findMethodDirect {
    BottomPaginationScrollTrigger.instructionMatches.single().instruction.methodRef!!
}
