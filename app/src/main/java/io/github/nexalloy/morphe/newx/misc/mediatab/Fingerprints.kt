/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package io.github.nexalloy.morphe.newx.misc.mediatab

import io.github.nexalloy.AllowAbstract
import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.FieldReference
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.MethodReference
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.checkCast
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findClassDirect
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.newx.models.constructorFields
import io.github.nexalloy.morphe.newx.timeline.NewXTimelineSuccessFingerprint
import io.github.nexalloy.morphe.opcodeEnum
import io.github.nexalloy.morphe.parameters
import io.github.nexalloy.morphe.string
import kotlinx.serialization.Serializable
import org.luckypray.dexkit.DexKitBridge
import org.luckypray.dexkit.result.ClassData
import org.luckypray.dexkit.result.MethodData
import org.luckypray.dexkit.util.DexSignUtil.getTypeSign
import java.lang.reflect.Modifier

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
private const val COMPOSE_LAZY_SCOPE = "Landroidx/compose/foundation/lazy/"
private const val URT_POST = "Lcom/x/urt/items/post/"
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
    check(pending.type.descriptor == CombinedProfileTimeline().paramTypes[1].descriptor)
    pending
}

private fun isDirectDescriptorInScope(type: String, scope: String): Boolean =
    type.startsWith(scope) && !type.removePrefix(scope).removeSuffix(";").contains('/')

private fun MethodData.timelineStateCalls(timelineList: String) = instructions.asSequence().filter { call ->
    if (call.opcodeEnum != Opcode.INVOKE_DIRECT && call.opcodeEnum != Opcode.INVOKE_DIRECT_RANGE) {
        return@filter false
    }
    val constructor = call.methodRef!!
    val owner = getTypeSign(constructor.className)
    if (constructor.name != "<init>" || !owner.startsWith(URT_UI_SCOPE)) return@filter false
    val types = constructor.parameters
    FUNCTION3 in types && types.count { it == timelineList } == 1 &&
        MODIFIER !in types && types.any { it.startsWith(PAGING) } && FUNCTION1 in types &&
        instructions.subList(0, call.index).any {
            it.opcodeEnum == Opcode.NEW_INSTANCE && it.classRef?.descriptor == owner
        }
}

/** The URT timeline body. Owner and method names are release-specific. */
internal object NewXTimelineBodyFingerprint : Fingerprint(
    definingClass = URT_UI_SCOPE,
    isStatic = true,
    returnType = "V",
) {
    override fun matchesMethod(method: MethodData): Boolean {
        val parameters = method.parameters
        val timelineList = parameters.singleOrNull { isDirectDescriptorInScope(it, IMMUTABLE_COLLECTIONS) }
            ?: return false
        val trailing = parameters.drop(parameters.indexOf(COMPOSER) + 1)
        return parameters.count { isDirectDescriptorInScope(it, TIMELINE_MODEL_SCOPE) } == 1 &&
            parameters.count { it == MODIFIER } == 1 && parameters.count { it == COMPOSER } == 1 &&
            trailing.isNotEmpty() && trailing.all { it == "I" } && method.timelineStateCalls(timelineList).any()
    }
}

internal val GalleryItemClickIndex: DexKitBridge.() -> Int = {
    val renderer = NewXTimelineBodyFingerprint()
    val timelineList = renderer.parameters.single { isDirectDescriptorInScope(it, IMMUTABLE_COLLECTIONS) }
    val call = renderer.timelineStateCalls(timelineList).single()
    val constructor = call.methodRef!!
    // The state lambda's final Function1 is the item-click callback. The first renders each item.
    val callbacks = constructor.parameters.withIndex().filter { it.value == FUNCTION1 }
    if (callbacks.size != 2) error("NewX timeline state constructor must expose exactly two Function1 callbacks")
    val register = call.register(constructor.parameterWord(callbacks.last().index))
    renderer.registerFlow.parameterIndexAt(call, register)
        ?: error("NewX timeline item click callback is not a renderer parameter")
}

internal object ComposeGalleryView : Fingerprint(
    definingClass = "Landroidx/compose/ui/viewinterop/",
    isStatic = true,
    parameters = listOf(FUNCTION1, MODIFIER, FUNCTION1, COMPOSER, "I", "I"),
    returnType = "V",
)

private fun ClassData.isPaddingValues(): Boolean {
    if (!isDirectDescriptorInScope(descriptor, PADDING) || !Modifier.isInterface(accessFlags)) return false
    val getters = methods.filter { it.returnTypeName == "float" }
    if (getters.count { it.paramCount == 0 } != 2) return false
    // The horizontal accessors take the Compose LayoutDirection enum.
    val horizontal = getters.filter { it.paramCount == 1 }
    if (horizontal.size != 2) return false
    val direction = horizontal.map { it.paramTypes.single() }.distinct().singleOrNull() ?: return false
    return isDirectDescriptorInScope(direction.descriptor, "Landroidx/compose/ui/unit/") &&
        direction.superClass?.descriptor == "Ljava/lang/Enum;" &&
        direction.fields.filter { it.type == direction }.map { it.name }.toSet() == setOf("Ltr", "Rtl")
}

private object PaddingValuesModel : Fingerprint(
    name = "toString",
    parameters = emptyList(),
    returnType = STRING,
    strings = listOf("PaddingValues(start="),
)

private object PaddingValuesConstructor : Fingerprint(
    classFingerprint = PaddingValuesModel,
    name = "<init>",
    parameters = List(4) { "F" },
) {
    override fun matchesMethod(method: MethodData): Boolean {
        val owner = method.declaredClass!!
        return owner.interfaces.any { it.isPaddingValues() } &&
            owner.fields.count { !Modifier.isStatic(it.accessFlags) && it.typeSign == "F" } == 4
    }
}

// Compose's four-side constructor is ordered left, top, right, bottom.
@get:AllowAbstract
internal val GalleryTopPadding = findMethodDirect { resolvePaddingAccessor(1) }

@get:AllowAbstract
internal val GalleryBottomPadding = findMethodDirect { resolvePaddingAccessor(3) }

private fun DexKitBridge.resolvePaddingAccessor(index: Int): MethodData {
    val constructor = PaddingValuesConstructor()
    val owner = constructor.declaredClass!!
    val field = constructor.constructorFields()[index]
    val accessor = owner.methods.single { method ->
        !Modifier.isStatic(method.accessFlags) && method.paramCount == 0 && method.returnTypeName == "float" &&
            method.instructions.count { it.opcodeEnum == Opcode.IGET && it.fieldRef == field } == 1
    }
    return owner.interfaces.single { it.isPaddingValues() }.methods.single {
        it.name == accessor.name && it.paramCount == 0 && it.returnTypeName == "float"
    }
}

private object PostActionCallback : Fingerprint(
    definingClass = URT_POST,
    name = "invoke",
    parameters = listOf(OBJECT),
    returnType = OBJECT,
    filters = listOf(methodCall(definingClass = URT_POST, returnType = "V")),
) {
    override fun matchesMethod(method: MethodData) = method.invokes.any { it.isPostActionDispatcher() }
}

// The action dispatcher's argument count and the position of the post model can change with R8.
private fun MethodData.isPostActionDispatcher(): Boolean {
    if (returnTypeName != "void" || !getTypeSign(className).startsWith(URT_POST)) return false
    val types = parameters
    return types.count { it.startsWith(MODEL) } == 1 &&
        types.any { it.startsWith("Lkotlinx/coroutines/") } &&
        types.any { it.startsWith("Lcom/x/scribing/post/") } &&
        types.any { it.startsWith("Lcom/x/cards/api/") }
}

private val intLikePrimitives = setOf("Z", "B", "S", "C", "I")
private val navigationOpcodes = setOf(
    Opcode.INVOKE_INTERFACE, Opcode.INVOKE_INTERFACE_RANGE, Opcode.INVOKE_VIRTUAL, Opcode.INVOKE_VIRTUAL_RANGE,
)

@Serializable
internal data class NativePhotoViewerTarget(
    @get:AllowAbstract val mediaGetter: MethodReference,
    val referrerConstructor: MethodReference,
    val routeConstructor: MethodReference,
    val viewerFlags: Int,
    @get:AllowAbstract val navigationCall: MethodReference,
    val urtNavigator: FieldReference,
    val detailNavigator: FieldReference,
)

private fun ClassData.implementsDestination(type: ClassData): Boolean =
    this == type || interfaces.any { it.implementsDestination(type) }

private fun MethodData.resolveViewerFlags(constructor: MethodData): Int {
    val code = instructions
    return code.mapNotNull { call ->
        if (call.opcodeEnum != Opcode.INVOKE_DIRECT_RANGE || call.methodRef != constructor ||
            call.registerCount != constructor.paramCount + 1
        ) return@mapNotNull null
        fun constant(register: Int): Int? {
            val write = registerFlow.sourceAt(call, register) ?: return null
            return if (write.opcodeEnum in Opcode.CONST_4..Opcode.CONST_HIGH16) write.literal?.toInt() else null
        }
        // Only borrow flags from the media branch that defaults all auxiliary arguments to zero.
        val registers = call.registers
        if (registers.subList(7, registers.lastIndex).any { constant(it) != 0 }) return@mapNotNull null
        constant(registers.last())
    }.distinct().single()
}

internal val nativePhotoViewerTarget: DexKitBridge.() -> NativePhotoViewerTarget = {
    val host = PostActionCallback().instructions.mapNotNull { it.methodRef }.single { it.isPostActionDispatcher() }
    val post = host.paramTypes.single { it.descriptor.startsWith(MODEL) }
    val code = host.instructions
    val allocations = code.filter { it.opcodeEnum == Opcode.NEW_INSTANCE }
    val constructors = allocations.map { it.classRef!! }.distinct()
        .flatMap { it.methods }.filter { it.name == "<init>" }
    val referrer = constructors.single {
        it.accessFlags and AccessFlags.SYNTHETIC.modifier == 0 && it.paramCount == 5 && it.paramTypes[0] == post
    }
    // The full viewer has a media list, index, post context, three strings and a trailing mask.
    val prefix = listOf(LIST, "I", referrer.declaredClass!!.descriptor, STRING, STRING, STRING)
    val destination = constructors.single {
        val types = it.parameters
        types.size >= 7 && types.take(6) == prefix && types.last() == "I" &&
            types.subList(6, types.lastIndex).all { type -> type in intLikePrimitives || type.startsWith("L") }
    }
    val listType = NewXTimelineSuccessFingerprint().paramTypes[1]
    val media = code.mapNotNull { it.methodRef }.distinct().single {
        it.paramCount == 0 && it.returnType == listType && (it.declaredClass == post || it.declaredClass in post.interfaces)
    }

    // The route can implement several destination interfaces. Only the native call that
    // consumes this viewer allocation identifies the post's navigation controller.
    val route = destination.declaredClass!!
    val origins = host.registerFlow
    val calls = code.mapNotNull { call ->
        if (call.opcodeEnum !in navigationOpcodes) return@mapNotNull null
        val method = call.methodRef!!
        if (method.returnTypeName != "void" || method.paramCount != 2 || method.paramTypeNames[1] != "boolean") {
            return@mapNotNull null
        }
        val source = origins.sourceAt(call, call.register(1)) ?: return@mapNotNull null
        method.takeIf {
            source.index < call.index && source.opcodeEnum == Opcode.NEW_INSTANCE && source.classRef == route &&
                route.implementsDestination(method.paramTypes[0])
        }
    }.toSet()
    val navigate = host.declaredClass!!.fields.flatMap { field ->
        field.type.methods.filter { it in calls }
    }.single()
    fun navigator(handler: Fingerprint) = handler().declaredClass!!.fields
        .single { it.type == navigate.declaredClass }.toDexField()

    NativePhotoViewerTarget(
        mediaGetter = media.toDexMethod(),
        referrerConstructor = referrer.toDexMethod(),
        routeConstructor = destination.toDexMethod(),
        viewerFlags = host.resolveViewerFlags(destination),
        navigationCall = navigate.toDexMethod(),
        urtNavigator = navigator(GalleryUrtEventHandler),
        detailNavigator = navigator(GalleryDetailEventHandler),
    )
}

private object PhotoItemEvent : Fingerprint(
    definingClass = "Lcom/x/urt/",
    name = "toString",
    filters = listOf(string("ItemDisposed(item="), fieldAccess(definingClass = "this", type = ITEMS)),
)

// R8 also reduces Compose preview states to a single item field in 12.54.2.
// Only a real event is cast by a dispatcher. The URT handler itself can read the field without a cast.
private object PhotoItemEventDispatcher : Fingerprint(
    isStatic = false,
    returnType = "V",
    filters = listOf(checkCast(type = { PhotoItemEvent().declaredClass!! })),
)

internal val GalleryEventItem = findFieldDirect {
    PhotoItemEventDispatcher.matchAll()
    PhotoItemEvent.instructionMatches.last().instruction.fieldRef!!
}

private class PhotoEventHandler(owner: String) : Fingerprint(
    definingClass = owner,
    isStatic = false,
    returnType = "V",
    parameters = listOf("Lcom/x/urt/"),
    filters = listOf(fieldAccess(reference = { GalleryEventItem() }, opcode = Opcode.IGET_OBJECT)),
)

internal val GalleryUrtEventHandler: Fingerprint = PhotoEventHandler("Lcom/x/urt/")

// The detail dispatcher takes the event interface and reads the same concrete item field.
internal val GalleryDetailEventHandler: Fingerprint = PhotoEventHandler("Lcom/x/postdetail/")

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

@AllowAbstract
internal object GalleryPagingStateValue : Fingerprint(
    definingClass = { GalleryPaginatorState().returnType!!.descriptor },
    name = "getValue",
    parameters = emptyList(),
    returnType = OBJECT,
)

internal val PagingStateInterface = findClassDirect {
    BottomPagination.instructionMatches[1].instruction.classRef!!.interfaces
        .single { it.descriptor.startsWith(PAGING) }
}

internal object GalleryPagingTerminated : Fingerprint(
    definingClass = { PagingStateInterface().descriptor },
    name = "isTerminated",
    parameters = emptyList(),
    returnType = "Z",
)

@AllowAbstract
internal object GalleryPagingThreshold : Fingerprint(
    definingClass = { PagingStateInterface().descriptor },
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.ABSTRACT),
    parameters = emptyList(),
    returnType = "I",
)

private object BottomPaginationScrollTrigger : Fingerprint(
    isStatic = true,
    returnType = "V",
    custom = { paramCount(5) },
    filters = listOf(methodCall(reference = { GalleryPagingThreshold() })),
)

@get:AllowAbstract
internal val GalleryPagingNeedsMore = findMethodDirect {
    val state = PagingStateInterface().descriptor
    val terminated = GalleryPagingTerminated().descriptor
    // 12.53 R8 reorders the parameters, so only their roles are compared.
    val trigger = BottomPaginationScrollTrigger.matchAll().single { match ->
        val parameters = match.method.paramTypeNames.map(::getTypeSign)
        // LazyListState lives directly in the lazy package, unlike the grid state.
        val lazyState = parameters.singleOrNull { isDirectDescriptorInScope(it, COMPOSE_LAZY_SCOPE) }
            ?: return@single false
        parameters.toSet() == setOf(state, lazyState, FUNCTION2, COMPOSER, "I")
    }
    trigger.method.invokes.single {
        it.declaredClass?.descriptor == state && it.paramTypes.isEmpty() &&
            it.returnType?.descriptor == "Z" && it.descriptor != terminated
    }
}
