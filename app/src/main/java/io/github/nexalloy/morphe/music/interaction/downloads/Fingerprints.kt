/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 */

package io.github.nexalloy.morphe.music.interaction.downloads

import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.SkipTest
import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.ResourceType
import io.github.nexalloy.morphe.checkCast
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findMethodListDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.instanceOf
import io.github.nexalloy.morphe.literal
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.music.layout.hide.flyoutmenu.MenuItemFingerprint
import io.github.nexalloy.morphe.opcode
import io.github.nexalloy.morphe.resourceLiteral
import io.github.nexalloy.morphe.shared.misc.proto.defaultInstance
import io.github.nexalloy.morphe.string
import io.github.nexalloy.morphe.youtube.interaction.downloads.UpdateOfflineVideoPolicyFingerprint
import org.luckypray.dexkit.DexKitBridge
import org.luckypray.dexkit.result.ClassData
import org.luckypray.dexkit.result.MethodData

internal object MusicOfflineVideoEndpointFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("L", "Ljava/util/Map;"),
    strings = listOf("Object is not an offlineable video: %s"),
    filters = listOf(
        methodCall(
            opcodes = listOf(Opcode.INVOKE_INTERFACE, Opcode.INVOKE_VIRTUAL),
            parameters = listOf("Ljava/lang/String;", "L", "L", "L"),
            returnType = "V"
        )
    )
)

internal object MusicOfflinePlaylistEndpointFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("L", "Ljava/util/Map;"),
    strings = listOf("Object is not an offlineable playlist: %s")
)

internal object SaveOfflinePlaylistCallFingerprint : Fingerprint(
    classFingerprint = MusicOfflinePlaylistEndpointFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("L", "Ljava/util/Map;", "L"),
    filters = listOf(
        methodCall(
            opcodes = listOf(Opcode.INVOKE_INTERFACE_RANGE, Opcode.INVOKE_VIRTUAL_RANGE),
            parameters = listOf("Ljava/lang/String;", "L", "L", "L", "L"),
            returnType = "V"
        )
    )
)

internal object MusicOfflineUpsellResponseFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("Ljava/lang/Object;"),
    filters = listOf(
        checkCast("L"), // Response.
        literal(131899791), // Upsell renderer of the response.
        fieldAccess(opcode = Opcode.IGET_OBJECT, definingClass = "this"), // Endpoint command.
        string("com.google.android.libraries.youtube.logging.interaction_logger")
    )
)

/**
 * Fetches the player response of a track to save. 9.49+ fetches it in two places: with and without
 * the shared in-flight request.
 */
@RequireAppVersion(minVersion = "9.49.000")
internal object MusicOfflinePlayerResponseFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "L",
    parameters = listOf("L"),
    filters = listOf(
        string("Shared in-flight offline player request did not complete for "),
        // Builds the player request.
        methodCall(
            opcode = Opcode.INVOKE_DIRECT,
            parameters = listOf("L", "I"),
            returnType = "L"
        ),
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            parameters = listOf("L"),
            returnType = "L",
            location = MatchAfterWithin(10)
        ),
        opcode(Opcode.MOVE_RESULT_OBJECT, location = MatchAfterImmediately())
    )
)

/**
 * Fetches the player response of a track to save. Before 9.49.
 */
@RequireAppVersion(maxVersion = "9.48.999")
internal object MusicOfflinePlayerResponseLegacyFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "L",
    parameters = listOf("L"),
    filters = listOf(
        string("Some error occurred when reading from the cache player response"),
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            parameters = listOf("L"),
            returnType = "L"
        ),
        opcode(Opcode.MOVE_RESULT_OBJECT, location = MatchAfterImmediately())
    )
)

/**
 * Creates a player response model from the bytes of a player response.
 */
internal fun MusicPlayerResponseModelFromBytesFingerprint(playerResponseModel: String) = Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = playerResponseModel,
    parameters = listOf("[B", "J"),
    filters = listOf(
        methodCall(
            parameters = listOf("[B", "Lcom/google/protobuf/MessageLite;"),
            returnType = "Lcom/google/protobuf/MessageLite;"
        ),
        // Player response. YT Music 9.45+ has another method with these parameters,
        // which parses with a fallback and casts another object much later.
        opcode(Opcode.CHECK_CAST, location = MatchAfterWithin(2))
    )
)

internal fun MusicPlayerResponseGetterFingerprint(
    playerResponseModelClass: String,
    playerResponse: String
) = Fingerprint(
    definingClass = playerResponseModelClass,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = playerResponse,
    parameters = listOf()
)

/**
 * Builds the entries of the media quality setting from the qualities the app offers.
 */
internal object MusicDownloadQualitySettingFingerprint : Fingerprint(
    definingClass = "Lcom/google/android/apps/youtube/music/settings/fragment/OfflineSettingsFragmentCompat;",
    name = "onCreatePreferences",
    filters = listOf(
        // Qualities with 720p.
        fieldAccess(opcode = Opcode.SGET_OBJECT, type = "Ljava/util/List;"),
        // Qualities without 720p.
        fieldAccess(opcode = Opcode.SGET_OBJECT, location = MatchAfterWithin(5)),
        methodCall(smali = "Ljava/util/List;->size()I", location = MatchAfterImmediately())
    )
)

/**
 * Picks the video and audio streams when a download starts, and pairs them.
 */
internal object MusicDownloadStreamPairFingerprint : Fingerprint(
    returnType = "L",
    parameters = listOf(
        "L", // Streaming data.
        "L", // Player config.
        "I", // Height of the quality.
        "I", // Max height.
        "L", // Audio quality.
        "Z", // Audio only.
        "Ljava/lang/String;" // Audio track.
    ),
    filters = listOf(
        literal(45738203L),
        // Picks the streams.
        methodCall(
            opcode = Opcode.INVOKE_INTERFACE,
            parameters = listOf("L", "L", "L")
        ),
        // Pairs the video stream with the audio stream.
        methodCall(
            opcode = Opcode.INVOKE_DIRECT,
            name = "<init>",
            parameters = listOf("L", "L"),
            location = MatchAfterWithin(30)
        )
    )
)

/**
 * The offline settings keep only the download qualities up to the height of the screen,
 * which the download quality settings and the quality picker of Music show.
 */
internal object MusicOfflineSettingsConstructorFingerprint : Fingerprint(
    name = "<init>",
    parameters = listOf(
        "Landroid/content/SharedPreferences;",
        "L",
        "I", // Height of the highest download quality.
        "L",
        "L"
    ),
    filters = listOf(
        // Format types of the heights map.
        methodCall(smali = "Ljava/util/Map;->keySet()Ljava/util/Set;"),
        // Copies the format types into an immutable list.
        methodCall(
            opcode = Opcode.INVOKE_STATIC,
            parameters = listOf("Ljava/util/Collection;")
        )
    )
)

/**
 * Maps the format types to their heights and to the labels of the quality settings.
 */
internal object MusicFormatTypeMapsFingerprint : Fingerprint(
    name = "<clinit>",
    filters = listOf(
        resourceLiteral(ResourceType.STRING, "offline_video_quality_1080p")
    )
)

/**
 * Label of a format type in the quality settings, or -1 if it has none.
 */
internal object MusicFormatTypeLabelFingerprint : Fingerprint(
    classFingerprint = MusicFormatTypeMapsFingerprint,
    returnType = "I",
    parameters = listOf("L")
)

/**
 * Height of a format type, or the given default value if it has none.
 */
internal object MusicFormatTypeValueFingerprint : Fingerprint(
    classFingerprint = MusicFormatTypeMapsFingerprint,
    returnType = "I",
    parameters = {
        listOf(MusicFormatTypeLabelFingerprint().paramTypes.first().descriptor, "I")
    }
)

internal object MusicStreamingDataToStringFingerprint : Fingerprint(
    name = "toString",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Ljava/lang/String;",
    filters = listOf(string("VideoStreamingData(itags="))
)

/**
 * Constructor of the streaming data, which saves the list of every stream of the video.
 */
internal object MusicStreamingDataFormatStreamsFingerprint : Fingerprint(
    classFingerprint = MusicStreamingDataToStringFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR),
    returnType = "V",
    filters = listOf(
        methodCall(
            name = "unmodifiableList",
            parameters = listOf("Ljava/util/List;"),
            returnType = "Ljava/util/List;"
        ),
        opcode(Opcode.MOVE_RESULT_OBJECT, location = MatchAfterImmediately()),
        fieldAccess(
            opcode = Opcode.IPUT_OBJECT,
            definingClass = "this",
            type = "Ljava/util/List;",
            location = MatchAfterImmediately()
        )
    )
)

/**
 * Layout of the menu bottom sheet of songs and videos.
 */
internal object MusicMenuBottomSheetLayoutFingerprint : Fingerprint(
    returnType = "I",
    parameters = listOf(),
    filters = listOf(
        resourceLiteral(ResourceType.LAYOUT, "music_menu_bottom_sheet_dialog_fragment")
    )
)

/**
 * Creates the items of the menu bottom sheet of songs and videos, such as the menus of the downloads list,
 * from the items of the menu renderer.
 */
internal object MusicMenuBottomSheetItemsFingerprint : Fingerprint(
    classFingerprint = MusicMenuBottomSheetLayoutFingerprint,
    accessFlags = listOf(AccessFlags.PROTECTED, AccessFlags.FINAL),
    returnType = "L",
    parameters = listOf(),
    filters = listOf(
        // Menu renderer of the bottom sheet.
        fieldAccess(opcode = Opcode.IGET_OBJECT, type = "Ljava/lang/Object;"),
        methodCall(smali = "Ljava/util/List;->iterator()Ljava/util/Iterator;"),
        methodCall(smali = "Ljava/util/Iterator;->next()Ljava/lang/Object;"),
        // Menu item renderer.
        opcode(Opcode.CHECK_CAST, location = MatchAfterWithin(3)),
        // Adds it to the items of the bottom sheet.
        methodCall(
            name = "add",
            parameters = listOf("Ljava/lang/Object;"),
            returnType = "Z",
            location = MatchAfterImmediately()
        )
    )
)

/**
 * Click of an item of a native menu.
 */
internal object MenuItemClickFingerprint : Fingerprint(
    classFingerprint = MenuItemFingerprint,
    name = "onClick",
    returnType = "V",
    parameters = listOf("Landroid/view/View;"),
    filters = listOf(
        // Menu item renderer of the item.
        fieldAccess(definingClass = "this", opcode = Opcode.IGET_OBJECT)
    )
)

/**
 * Constructor of the resolver of the offline video endpoint.
 */
internal object MusicOfflineVideoEndpointConstructorFingerprint : Fingerprint(
    classFingerprint = MusicOfflineVideoEndpointFingerprint,
    name = "<init>",
    filters = listOf(
        opcode(Opcode.RETURN_VOID)
    )
)

/**
 * Download controller of songs and videos.
 */
internal object MusicTrackActionsControllerFingerprint : Fingerprint(
    name = "<clinit>",
    strings = listOf(
        "com/google/android/apps/youtube/music/offline/actionscontroller/MusicOfflineTrackEntityActionsController"
    )
)

/**
 * Saves a song or video, after reading if it's already saved.
 */
internal object MusicSaveTrackFingerprint : Fingerprint(
    classFingerprint = MusicTrackActionsControllerFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("Ljava/lang/String;", "L", "L", "L"),
    filters = listOf(
        // Track store of the controller.
        fieldAccess(opcode = Opcode.IGET_OBJECT, definingClass = "this"),
        // Reads the download state of the track.
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            parameters = listOf("Ljava/lang/String;"),
            returnType = "Lcom/google/common/util/concurrent/ListenableFuture;",
            location = MatchAfterImmediately()
        )
    )
)

/**
 * Constructor of the track store, matched in the class of the track store field.
 * The track store is created when the first list with download badges is shown.
 */
internal object MusicTrackStoreConstructorFingerprint : Fingerprint(
    definingClass = { MusicSaveTrackFingerprint.instructionMatches.first().instruction.fieldRef!!.typeSign },
    name = "<init>",
    parameters = listOf("Landroid/content/Context;", "L", "L", "Ljava/util/concurrent/Executor;"),
    filters = listOf(
        opcode(Opcode.RETURN_VOID)
    )
)

/**
 * Shows the notification of a song or video that finished downloading.
 */
@SkipTest
internal object MusicDownloadCompletedNotificationFingerprint : Fingerprint(
    filters = listOf(
        // If the download failed.
        methodCall(opcode = Opcode.INVOKE_VIRTUAL, parameters = listOf("L"), returnType = "Z"),
        // If the download is complete.
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            parameters = listOf("L"),
            returnType = "Z",
            location = MatchAfterWithin(5)
        ),
        resourceLiteral(ResourceType.STRING, "notification_offline_video_completed")
    )
)

/**
 * Shows "Video already saved" when a song or video that is already saved is saved again.
 */
internal object MusicVideoAlreadySavedFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf("Ljava/lang/Object;"),
    strings = listOf("PPSV"),
    filters = listOf(
        resourceLiteral(ResourceType.STRING, "video_already_added_to_offline"),
        // NexAlloy: only this branch should offer removal, not every save callback.
        methodCall(parameters = listOf("I"), returnType = "V", location = MatchAfterImmediately()),
        // Video ID of the save.
        fieldAccess(opcode = Opcode.IGET_OBJECT, definingClass = "this", type = "Ljava/lang/String;")
    )
)

private const val REMOVE_OFFLINE_TRACK_STRING = "Couldn't delete single track through orchestration: %s"

/**
 * Matches {@code MusicTrackDownloadController.removeSingleTrack(String, String)}.
 * Removes a saved song or video, after any prompt is confirmed.
 */
internal object MusicRemoveOfflineTrackFingerprint : Fingerprint(
    returnType = "L",
    parameters = listOf(
        "Ljava/lang/String;", // Video ID
        "Ljava/lang/String;"
    ),
    filters = listOf(
        string(REMOVE_OFFLINE_TRACK_STRING)
    )
)

/**
 * Constructor of the class of [MusicRemoveOfflineTrackFingerprint].
 */
internal object MusicRemoveOfflineTrackConstructorFingerprint : Fingerprint(
    classFingerprint = MusicRemoveOfflineTrackFingerprint,
    name = "<init>",
    filters = listOf(
        opcode(Opcode.RETURN_VOID)
    )
)

private const val ANDROID_CONTEXT = "Landroid/content/Context;"
private const val DRAWABLE = "Landroid/graphics/drawable/Drawable;"

internal object GlideImageFingerprint : Fingerprint(
    name = "<init>",
    strings = listOf("GlideImage"),
)

/**
 * Applies the image processors of an Elements image to its drawable.
 * Parameter 1 is the Elements image source.
 */
internal object ElementsImageTargetFingerprint : Fingerprint(
    returnType = DRAWABLE,
    parameters = listOf(DRAWABLE, "L", "L"),
    strings = listOf("Failed to parse PB Image Processor Extension in ImageProcessorExtensionResolver."),
    filters = listOf(methodCall(smali = "$DRAWABLE->setAutoMirrored(Z)V")),
)

/**
 * Checks if the drawable of an Elements image source is a vector drawable.
 * The first call gets the resource id of the image source.
 */
internal object ElementsVectorDrawableFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = "Z",
    parameters = listOf(ANDROID_CONTEXT, "L"),
    filters = listOf(
        methodCall(
            opcode = Opcode.INVOKE_STATIC,
            parameters = listOf(ANDROID_CONTEXT, "L"),
            returnType = "I",
        ),
        methodCall(
            smali = "Landroid/content/res/Resources;->getDrawable(ILandroid/content/res/Resources\$Theme;)$DRAWABLE"
        ),
        instanceOf("Landroid/graphics/drawable/BitmapDrawable;"),
        instanceOf("Landroid/graphics/drawable/NinePatchDrawable;"),
    ),
)

/**
 * Converts an Elements image to a Glide image component, and stores the image source in it.
 * Parameter 0 is the Litho ComponentContext.
 */
internal object ElementsImageConverterFingerprint : Fingerprint(
    returnType = "L",
    strings = listOf("ImageType.image missing"),
    filters = listOf(
        methodCall(reference = { GlideImageFingerprint() }),
        // NexAlloy: the converter returns a builder holding the Glide image.
        fieldAccess(opcode = Opcode.IGET_OBJECT, type = { GlideImageFingerprint().declaredClass!!.descriptor }),
        fieldAccess(
            opcode = Opcode.IPUT_OBJECT,
            definingClass = { GlideImageFingerprint().declaredClass!!.descriptor },
            type = { ElementsImageTargetFingerprint().paramTypes[1].descriptor },
        ),
    ),
)

/**
 * Litho ComponentContext getter of the Android context.
 */
internal object LithoComponentContextAndroidContextFingerprint : Fingerprint(
    definingClass = { ElementsImageConverterFingerprint().paramTypes.first().descriptor },
    returnType = ANDROID_CONTEXT,
    parameters = listOf(),
    filters = listOf(fieldAccess(opcode = Opcode.IGET_OBJECT, type = ANDROID_CONTEXT)),
)

internal val menuRendererField = findFieldDirect {
    MusicMenuBottomSheetItemsFingerprint.instructionMatches.first().instruction.fieldRef!!
}

internal val menuItemDefaultInstance = findFieldDirect {
    defaultInstance(MusicMenuBottomSheetItemsFingerprint.instructionMatches[3].instruction.classRef!!)
}

internal val addMenuItemMethod = findMethodDirect {
    MusicMenuBottomSheetItemsFingerprint.instructionMatches.last().instruction.methodRef!!
}

internal val menuItemField = findFieldDirect {
    MenuItemClickFingerprint.instructionMatches.first().instruction.fieldRef!!
}

internal val readTrackStateMethod = findMethodDirect {
    MusicSaveTrackFingerprint.instructionMatches[1].instruction.methodRef!!
}

internal val trackDownloadCompleteMethod = findMethodDirect {
    // NexAlloy: 9.44 has two notification paths. Both must call the same track store method.
    MusicDownloadCompletedNotificationFingerprint.matchAll().map {
        it.instructionMatches[1].instruction.methodRef!!
    }.distinctBy { it.descriptor }.single()
}

internal val showAlreadySavedMessageMethod = findMethodDirect {
    MusicVideoAlreadySavedFingerprint.instructionMatches[1].instruction.methodRef!!
}

internal val alreadySavedVideoIdField = findFieldDirect {
    MusicVideoAlreadySavedFingerprint.instructionMatches.last().instruction.fieldRef!!
}

internal val imageSourceResourceIdMethod = findMethodDirect {
    ElementsVectorDrawableFingerprint.instructionMatches.first().instruction.methodRef!!
}

internal val glideImageField = findFieldDirect {
    ElementsImageConverterFingerprint.instructionMatches[1].instruction.fieldRef!!
}

internal val imageSourceField = findFieldDirect {
    ElementsImageConverterFingerprint.instructionMatches.last().instruction.fieldRef!!
}

internal val androidContextField = findFieldDirect {
    LithoComponentContextAndroidContextFingerprint.instructionMatches.first().instruction.fieldRef!!
}

internal val musicOfflineVideoSaveMethod = findMethodDirect {
    implementationMethod(
        MusicOfflineVideoEndpointFingerprint.instructionMatches.first().instruction.methodRef!!
    )
}

internal val musicOfflinePlaylistSaveMethod = findMethodDirect {
    implementationMethod(
        SaveOfflinePlaylistCallFingerprint.instructionMatches.first().instruction.methodRef!!
    )
}

/** Finds the concrete method called, including the implementation of an interface method. */
private fun DexKitBridge.implementationMethod(call: MethodData): MethodData {
    val owner = call.declaredClass!!.descriptor
    fun implementsOwner(type: ClassData): Boolean = type.descriptor == owner ||
            type.interfaces.any(::implementsOwner) || type.superClass?.let(::implementsOwner) == true

    return findMethod {
        matcher {
            name = call.name
            paramTypes(*call.paramTypes.map { it.name }.toTypedArray())
            returnType = call.returnType!!.name
            not { accessFlags(AccessFlags.ABSTRACT.modifier) }
        }
    }.filter { implementsOwner(it.declaredClass!!) }.single()
}

internal val musicVideoOfflineabilityDefaultInstance = findFieldDirect {
    defaultInstance(musicOfflineVideoSaveMethod().paramTypes[1])
}

internal val musicPlaylistOfflineabilityDefaultInstance = findFieldDirect {
    defaultInstance(musicOfflinePlaylistSaveMethod().paramTypes[1])
}

internal val musicOfflineUpsellCommandField = findFieldDirect {
    MusicOfflineUpsellResponseFingerprint.instructionMatches[2].instruction.fieldRef!!
}

internal val musicOfflineUpsellDefaultInstance = findFieldDirect {
    defaultInstance(MusicOfflineUpsellResponseFingerprint.instructionMatches.first().instruction.classRef!!)
}

@get:RequireAppVersion(minVersion = "9.49.000")
internal val musicOfflinePlayerResponseFetchMethodModern = findMethodDirect {
    val matches = MusicOfflinePlayerResponseFingerprint.instructionMatches
    matches[matches.size - 2].instruction.methodRef!!
}

@get:RequireAppVersion(maxVersion = "9.48.999")
internal val musicOfflinePlayerResponseFetchMethodLegacy = findMethodDirect {
    val matches = MusicOfflinePlayerResponseLegacyFingerprint.instructionMatches
    matches[matches.size - 2].instruction.methodRef!!
}

@get:RequireAppVersion(minVersion = "9.49.000")
internal val musicPlayerResponseModelFromBytesModern = findMethodDirect {
    val modelType = MusicOfflinePlayerResponseFingerprint().returnType!!.descriptor
    MusicPlayerResponseModelFromBytesFingerprint(modelType)()
}

@get:RequireAppVersion(minVersion = "9.49.000")
internal val musicPlayerResponseGetterModern = findMethodDirect {
    val modelType = MusicOfflinePlayerResponseFingerprint().returnType!!.descriptor
    val match = MusicPlayerResponseModelFromBytesFingerprint(modelType).match()
    val responseType = match.instructionMatches.last().instruction.classRef!!.descriptor
    MusicPlayerResponseGetterFingerprint(match.method.declaredClass!!.descriptor, responseType)()
}

@get:RequireAppVersion(maxVersion = "9.48.999")
internal val musicPlayerResponseModelFromBytesLegacy = findMethodDirect {
    val modelType = MusicOfflinePlayerResponseLegacyFingerprint().returnType!!.descriptor
    MusicPlayerResponseModelFromBytesFingerprint(modelType)()
}

@get:RequireAppVersion(maxVersion = "9.48.999")
internal val musicPlayerResponseGetterLegacy = findMethodDirect {
    val modelType = MusicOfflinePlayerResponseLegacyFingerprint().returnType!!.descriptor
    val match = MusicPlayerResponseModelFromBytesFingerprint(modelType).match()
    val responseType = match.instructionMatches.last().instruction.classRef!!.descriptor
    MusicPlayerResponseGetterFingerprint(match.method.declaredClass!!.descriptor, responseType)()
}

internal val musicUpdateOfflineVideoPolicyMethods = findMethodListDirect {
    UpdateOfflineVideoPolicyFingerprint.matchAll(2..2).map { it.method }
}

internal val musicOfflineStateDefaultInstance = findFieldDirect {
    defaultInstance(musicUpdateOfflineVideoPolicyMethods().first().paramTypes[2])
}

internal val musicDownloadQualityEntriesMethod = findMethodDirect {
    MusicDownloadQualitySettingFingerprint.match().method.instructions.first { instruction ->
        instruction.methodRef?.let { method ->
            method.declaredClass?.descriptor == "Landroidx/preference/ListPreference;" &&
                    method.paramTypes.singleOrNull()?.descriptor == "[Ljava/lang/CharSequence;" &&
                    method.returnType?.descriptor == "V"
        } == true
    }.methodRef!!
}

internal val musicDownloadQualityEntryValuesField = findFieldDirect {
    MusicDownloadQualitySettingFingerprint.match().method.instructions.first { instruction ->
        instruction.fieldRef?.let { field ->
            field.declaredClass.descriptor == "Landroidx/preference/ListPreference;" &&
                    field.type.descriptor == "[Ljava/lang/CharSequence;"
        } == true
    }.fieldRef!!
}

internal val musicStreamingDataFormatStreamsField = findFieldDirect {
    MusicStreamingDataFormatStreamsFingerprint.instructionMatches.last()
        .instruction.fieldRef!!
}

internal val musicDownloadFormatPairConstructor = findMethodDirect {
    MusicDownloadStreamPairFingerprint.instructionMatches.last()
        .instruction.methodRef!!
}
