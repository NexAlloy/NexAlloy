package io.github.nexalloy.morphe.youtube.interaction.downloads

import io.github.nexalloy.SkipTest
import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.ResourceType
import io.github.nexalloy.morphe.StringComparisonType
import io.github.nexalloy.morphe.anyInstruction
import io.github.nexalloy.morphe.checkCast
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findClassDirect
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.findMethodListDirect
import io.github.nexalloy.morphe.literal
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.opcode
import io.github.nexalloy.morphe.opcodeEnum
import io.github.nexalloy.morphe.resourceLiteral
import io.github.nexalloy.morphe.shared.FormatStreamModelToStringFingerprint
import io.github.nexalloy.morphe.shared.misc.downloads.offlineSaveMethods
import io.github.nexalloy.morphe.shared.misc.proto.defaultInstance
import io.github.nexalloy.morphe.string
import io.github.nexalloy.morphe.youtube.shared.VideoStreamingDataToStringFingerprint
import java.lang.reflect.Modifier
import org.luckypray.dexkit.DexKitBridge

internal object OfflineVideoEndpointFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf(
        "Ljava/util/Map;",
        "L",
        "Ljava/lang/String", // Video ID
        "L", // Action
    ),
    filters = listOf(
        anyInstruction(
            string("Unsupported Offline Video Action: "), // 21.14 and lower
            string("Unsupported Offline Video Action: %s") // 21.15+
        )
    ),
    custom = {
        addAnyOf { addEqString("Unsupported Offline Video Action: ") }
        addAnyOf { addEqString("Unsupported Offline Video Action: %s") }
    }
)

/**
 * Matches the offline video endpoint method, to find the call that saves a video with its offlineability renderer.
 * The quality picker and the Premium upsell of the video are both shown by the called method.
 */
internal object SaveOfflineVideoCallFingerprint : Fingerprint(
    classFingerprint = OfflineVideoEndpointFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf(
        "Ljava/util/Map;",
        "L",
        "Ljava/lang/String",
        "L",
    ),
    filters = listOf(
        methodCall(
            parameters = listOf(
                "Ljava/lang/String;", // Video ID
                "L", // Offlineability renderer
                "L",
                "L",
                "L",
                "I"
            ),
            returnType = "V"
        )
    )
)

/**
 * Response callback of the 'ypc/get_offline_upsell' endpoint.
 */
internal object OfflineUpsellResponseFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("Ljava/lang/Object;"),
    filters = listOf(
        checkCast("L"), // Response.
        literal(131899791), // Upsell renderer of the response.
        fieldAccess(opcode = Opcode.IGET_OBJECT, definingClass = "this"), // Endpoint command.
        string("YpcGetOfflineUpsellResponse_videoIdKey")
    )
)

/**
 * Reads the player response a video is saved with from the cache, or fetches it and puts it into the cache.
 * 21.47+ can also share a fetch that is in progress, and then caches a compressed copy.
 */
internal object OfflinePlayerResponseFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "L",
    parameters = listOf("L"),
    filters = listOf(
        // Cache read.
        methodCall(
            parameters = listOf("Ljava/lang/Object;"),
            returnType = "Lcom/google/common/util/concurrent/ListenableFuture;"
        ),
        // Cache write.
        methodCall(
            parameters = listOf("Ljava/lang/Object;", "Ljava/lang/Object;"),
            returnType = "Lcom/google/common/util/concurrent/ListenableFuture;"
        ),
        // Callback of the cache write.
        methodCall(
            opcode = Opcode.INVOKE_STATIC,
            parameters = listOf(
                "Lcom/google/common/util/concurrent/ListenableFuture;",
                "Ljava/util/concurrent/Executor;",
                "L"
            ),
            returnType = "V",
            location = MatchAfterWithin(8)
        )
    )
)

/**
 * Fetches the player response. 21.47+ has two calls.
 * Must be used with the method of [OfflinePlayerResponseFingerprint].
 */
internal fun offlinePlayerResponseFetchCall(playerResponseModel: String) = methodCall(
    parameters = listOf("L"),
    returnType = playerResponseModel
)

/**
 * Creates a player response model from the bytes of a player response.
 */
internal object PlayerResponseModelFromBytesFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = { OfflinePlayerResponseFingerprint().returnType!!.descriptor },
    parameters = listOf("[B", "J"),
    filters = listOf(
        methodCall(
            parameters = listOf("[B", "Lcom/google/protobuf/MessageLite;"),
            returnType = "Lcom/google/protobuf/MessageLite;"
        ),
        opcode(Opcode.CHECK_CAST) // Player response.
    )
)

internal object PlayerResponseGetterFingerprint : Fingerprint(
    definingClass = { PlayerResponseModelFromBytesFingerprint().declaredClass!!.descriptor },
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = {
        PlayerResponseModelFromBytesFingerprint.instructionMatches.last().instruction.classRef!!.descriptor
    },
    parameters = { emptyList() }
)

internal val saveOfflineVideoMethods = findMethodListDirect {
    SaveOfflineVideoCallFingerprint.offlineSaveMethods()
}

internal val offlineUpsellCommandField = findFieldDirect {
    OfflineUpsellResponseFingerprint.instructionMatches[2].instruction.fieldRef!!
}

internal val offlinePlayerResponseFactoryMethods = findMethodListDirect {
    val outer = OfflinePlayerResponseFingerprint.match()
    val modelType = outer.method.returnType!!.descriptor
    // Transform the freshly created model before the cache put, so both cache and caller receive it.
    outer.method.instructions.take(outer.instructionMatches.last().index).filter {
        (it.opcode == Opcode.INVOKE_VIRTUAL.opCode || it.opcode == Opcode.INVOKE_VIRTUAL_RANGE.opCode)
                && it.methodRef?.returnType?.descriptor == modelType
                && it.methodRef?.paramTypes?.size == 1
    }.map { it.methodRef!! }.distinctBy { it.descriptor }.also { check(it.isNotEmpty()) }
}

internal val offlineabilityDefaultInstance = findFieldDirect {
    defaultInstance(saveOfflineVideoMethods().first().paramTypes[1])
}

internal val offlineUpsellDefaultInstance = findFieldDirect {
    defaultInstance(OfflineUpsellResponseFingerprint.instructionMatches.first().instruction.classRef!!)
}

/**
 * Saves or removes a playlist, such as from the Download button of a playlist page header.
 */
internal object OfflinePlaylistEndpointFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf(
        "L",
        "Ljava/util/Map;",
        "Ljava/lang/String;", // Playlist ID
        "L", // Action
    ),
    filters = listOf(
        anyInstruction(
            string("Unsupported Offline Playlist Action: "), // 20.x
            string("Unsupported Offline Playlist Action: %d") // 21.x
        )
    ),
    custom = {
        addAnyOf { addEqString("Unsupported Offline Playlist Action: ") }
        addAnyOf { addEqString("Unsupported Offline Playlist Action: %d") }
    }
)

/**
 * Matches the offline playlist endpoint method, to find the call that saves a playlist with its offlineability
 * renderer. The quality picker of the playlist is shown by the called method.
 */
internal object SaveOfflinePlaylistCallFingerprint : Fingerprint(
    classFingerprint = OfflinePlaylistEndpointFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf(
        "L",
        "Ljava/util/Map;",
        "Ljava/lang/String;",
        "L",
    ),
    filters = listOf(
        methodCall(
            parameters = listOf(
                "Ljava/lang/String;", // Playlist ID
                "L", // Offlineability renderer
                "L",
                "L"
            ),
            returnType = "V"
        )
    )
)

internal val saveOfflinePlaylistMethods = findMethodListDirect {
    SaveOfflinePlaylistCallFingerprint.offlineSaveMethods()
}

internal val playlistOfflineabilityDefaultInstance = findFieldDirect {
    defaultInstance(saveOfflinePlaylistMethods().first().paramTypes[1])
}

/**
 * Updates the offline state of a saved video with the state of the 'player/refresh' response.
 * Matches two methods, one for each of the two ways the app refreshes saved videos.
 */
@SkipTest
internal object UpdateOfflineVideoPolicyFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf(
        "L",
        "J", // Time of the refresh.
        "L", // Offline state.
        "L" // Video policy.
    ),
    filters = listOf(
        anyInstruction(
            string("[Offline] UpdateVideoPolicy failed for video "), // 20.x
            string("[Offline] UpdateVideoPolicy failed for video %s") // 21.x
        )
    ),
    custom = {
        addAnyOf { addEqString("[Offline] UpdateVideoPolicy failed for video ") }
        addAnyOf { addEqString("[Offline] UpdateVideoPolicy failed for video %s") }
    }
)

internal val updateOfflineVideoPolicyMethods = findMethodListDirect {
    UpdateOfflineVideoPolicyFingerprint.matchAll(2..2).map { it.method }
}

internal val offlineStateDefaultInstance = findFieldDirect {
    defaultInstance(updateOfflineVideoPolicyMethods().first().paramTypes[2])
}

/** Reads the interaction logger interface from the context of commands. */
internal val interactionLoggerClass = findClassDirect {
    findMethod {
        matcher { usingStrings("com.google.android.libraries.youtube.logging.interaction_logger") }
    }.flatMap { method ->
        method.instructions.zipWithNext().mapNotNull { (key, type) ->
            if (key.string == "com.google.android.libraries.youtube.logging.interaction_logger" &&
                type.opcodeEnum == Opcode.CONST_CLASS) type.classRef else null
        }
    }.distinctBy { it.descriptor }.single()
}

internal val noOpInteractionLogger = findFieldDirect {
    val type = interactionLoggerClass()
    type.fields.single { Modifier.isStatic(it.modifiers) && it.type == type }
}

internal object OfflineSettingCategoryToStringFingerprint : Fingerprint(
    name = "toString",
    returnType = "Ljava/lang/String;",
    parameters = listOf(),
    filters = listOf(
        string("OfflineSettingCategory{isFullHdFormatOptionAvailable=")
    )
)

internal object OfflineSettingCategoryConstructorFingerprint : Fingerprint(
    classFingerprint = OfflineSettingCategoryToStringFingerprint,
    name = "<init>",
    parameters = listOf(
        "Z", // Full HD format option is available.
        "Z", // Recommendations are enabled.
        "Z", // Download quality is enabled.
        "Z", // Smart downloads are displayed.
        "L",
        "L",
        "L"
    )
)

internal object OfflineSettingsFingerprint : Fingerprint(
    filters = listOf(
        string("[Offline] Failed to set hasTransfersForOffline.")
    )
)

internal object OfflineSettingsConstructorFingerprint : Fingerprint(
    classFingerprint = OfflineSettingsFingerprint,
    name = "<init>",
    parameters = listOf(
        "Landroid/content/SharedPreferences;",
        "L",
        "I", // Height of the highest download quality.
        "L",
        "L"
    ),
    filters = listOf(
        // Copies the format types into an immutable list.
        methodCall(
            opcode = Opcode.INVOKE_STATIC,
            parameters = listOf("Ljava/util/Collection;")
        )
    )
)

internal object FormatTypeMapsFingerprint : Fingerprint(
    name = "<clinit>",
    filters = listOf(
        resourceLiteral(ResourceType.STRING, "offline_video_quality_1080p")
    )
)

internal object FormatTypeLabelFingerprint : Fingerprint(
    classFingerprint = FormatTypeMapsFingerprint,
    returnType = "I",
    parameters = listOf("L")
)

internal object SettingCategoriesFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PRIVATE, AccessFlags.STATIC, AccessFlags.FINAL),
    returnType = "Ljava/util/List;",
    parameters = listOf("[Ljava/lang/Object;", "L"),
    filters = listOf(
        opcode(Opcode.ARRAY_LENGTH),
        // Setting categories of a setting.
        methodCall(
            opcode = Opcode.INVOKE_INTERFACE,
            parameters = listOf("Ljava/lang/Object;"),
            returnType = "Ljava/lang/Object;"
        ),
        checkCast("Ljava/util/Collection;", location = MatchAfterWithin(3)),
        methodCall(
            smali = "Ljava/util/List;->addAll(Ljava/util/Collection;)Z",
            location = MatchAfterImmediately()
        ),
        opcode(Opcode.RETURN_OBJECT)
    )
)

internal object OfflineSettingCategoryFromProtoFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = { OfflineSettingCategoryToStringFingerprint().declaredClass!!.descriptor },
    parameters = listOf("L")
)
val offlineSettingCategoryDefaultInstance = findFieldDirect {
    defaultInstance(OfflineSettingCategoryFromProtoFingerprint().paramTypes[0])
}
val copyOfflineFormatListMethod = findMethodDirect {
    OfflineSettingsConstructorFingerprint.instructionMatches[0].instruction.methodRef!!
}

/** The first list in the streaming data constructor contains all available formats. */
internal object DownloadStreamingDataConstructorFingerprint : Fingerprint(
    classFingerprint = VideoStreamingDataToStringFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR),
    returnType = "V",
    filters = listOf(fieldAccess(opcode = Opcode.IPUT_OBJECT, definingClass = "this", type = "Ljava/util/List;"))
)

internal val downloadFormatStreamsField = findFieldDirect {
    DownloadStreamingDataConstructorFingerprint.instructionMatches.first().instruction.fieldRef!!
}

/** Pairs the formats selected for a new download, before resolving their content lengths. */
internal object DownloadTransferStreamsFingerprint : Fingerprint(
    returnType = "L",
    parameters = {
        listOf(
            "I", "I", "Ljava/lang/String;", "Ljava/lang/String;",
            VideoStreamingDataToStringFingerprint().declaredClass!!.descriptor, "L", "L", "Z",
        )
    },
    filters = listOf(
        methodCall(
            opcode = Opcode.INVOKE_INTERFACE,
            parameters = { listOf(VideoStreamingDataToStringFingerprint().declaredClass!!.descriptor, "L", "L") },
        ),
        opcode(Opcode.MOVE_RESULT_OBJECT, location = MatchAfterImmediately()),
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            parameters = emptyList(),
            returnType = { "[" + FormatStreamModelToStringFingerprint().declaredClass!!.descriptor },
            location = MatchAfterImmediately(),
        ),
        methodCall(
            opcode = Opcode.INVOKE_DIRECT,
            name = "<init>",
            parameters = {
                val format = FormatStreamModelToStringFingerprint().declaredClass!!.descriptor
                listOf(format, format)
            },
            location = MatchAfterWithin(30),
        ),
        string("Stream pair could not be found."),
    ),
)

internal val downloadSelectedVideoFormatsMethod = findMethodDirect {
    DownloadTransferStreamsFingerprint.instructionMatches[2].instruction.methodRef!!
}

internal val downloadFormatPairConstructor = findMethodDirect {
    DownloadTransferStreamsFingerprint.instructionMatches[3].instruction.methodRef!!
}

/**
 * Matches the action that adds a playlist to Downloads. It ends without adding videos if the playlist is already saved.
 */
internal object AddOfflinePlaylistActionFingerprint : Fingerprint(
    interfaces = listOf("Ljava/util/concurrent/Callable;"),
    returnType = "Ljava/lang/Object;",
    parameters = listOf(),
    filters = listOf(
        // The saved playlist, or null.
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            parameters = listOf("Ljava/lang/String;"),
            returnType = "L"
        ),
        opcode(Opcode.MOVE_RESULT_OBJECT, MatchAfterImmediately()),
        opcode(Opcode.IF_EQZ, MatchAfterImmediately()),
        opcode(Opcode.RETURN_OBJECT, MatchAfterWithin(20)),
        string("[Offline] Failed inserting playlist ", StringComparisonType.STARTS_WITH)
    )
)

/**
 * Matches the method that adds the videos to saved playlists that were added to the playlists since,
 * and removes the videos that were removed.
 */
internal object RefreshOfflinePlaylistsFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "L",
    parameters = listOf(
        "L", // Account
        "Ljava/util/List;", // Playlist IDs
        "Ljava/util/Map;",
        "Ljava/util/Map;",
        "Z",
        "Z" // If the server is not asked which playlists changed
    ),
    filters = listOf(
        string("[Offline] Playlist size doesn't match number of playlist videos")
    )
)

/**
 * Filters of the code that decides if a sync saves the videos that were added to a saved playlist since.
 * It does not save them if the saved playlist already has a video that is not saved.
 */
private val syncOfflinePlaylistFilters = listOf(
    methodCall(smali = "Ljava/util/Map;->get(Ljava/lang/Object;)Ljava/lang/Object;"),
    opcode(Opcode.MOVE_RESULT_OBJECT, MatchAfterImmediately()),
    checkCast("Ljava/lang/Integer;", MatchAfterImmediately()),
    opcode(Opcode.IF_EQZ, MatchAfterWithin(1)),
    methodCall(smali = "Ljava/lang/Integer;->intValue()I", location = MatchAfterImmediately()),
    opcode(Opcode.IF_EQ, MatchAfterWithin(4)),
    // Number of videos of the playlist that are not saved.
    methodCall(
        opcode = Opcode.INVOKE_VIRTUAL,
        parameters = listOf("Ljava/lang/String;"),
        returnType = "I",
        location = MatchAfterImmediately()
    ),
    opcode(Opcode.MOVE_RESULT, MatchAfterImmediately()),
    opcode(Opcode.IF_LEZ, MatchAfterImmediately())
)

/**
 * Same method as [RefreshOfflinePlaylistsFingerprint].
 */
internal object SyncOfflinePlaylistsFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "L",
    parameters = listOf("L", "Ljava/util/List;", "Ljava/util/Map;", "Ljava/util/Map;", "Z", "Z"),
    filters = syncOfflinePlaylistFilters
)

/**
 * Matches the sync that the app runs without the actions of Downloads.
 */
internal object SyncOfflinePlaylistsRunnableFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    name = "run",
    returnType = "V",
    parameters = listOf(),
    filters = syncOfflinePlaylistFilters
)

internal val savedPlaylistLookup = findMethodDirect {
    AddOfflinePlaylistActionFingerprint.instructionMatches.first().instruction.methodRef!!
}

context(_: DexKitBridge)
private fun playlistActionField(type: String) =
    AddOfflinePlaylistActionFingerprint().declaredClass!!.fields.single {
        !Modifier.isStatic(it.modifiers) && it.typeSign == type
    }

internal val savedPlaylistId = findFieldDirect { playlistActionField("Ljava/lang/String;") }
internal val savedPlaylistController = findFieldDirect {
    playlistActionField(RefreshOfflinePlaylistsFingerprint().declaredClass!!.descriptor)
}
internal val savedPlaylistAccount = findFieldDirect {
    playlistActionField(RefreshOfflinePlaylistsFingerprint().paramTypes.first().descriptor)
}

// The controller builds the mode map for both the server response and a manual refresh.
context(_: DexKitBridge)
private fun syncModeMap(fingerprint: Fingerprint) = fingerprint.match().let { match ->
    val get = match.instructionMatches.first().instruction
    match.method.registerFlow.sourceAt(get, get.register(0))!!.fieldRef!!
}

internal val playlistSyncDataConstructor = findMethodDirect {
    val field = syncModeMap(SyncOfflinePlaylistsFingerprint)
    field.declaredClass.methods.single {
        it.name == "<init>" && it.paramTypes.getOrNull(1)?.descriptor == field.typeSign
    }
}

internal val copyPlaylistSyncModes = findMethodDirect {
    val field = syncModeMap(SyncOfflinePlaylistsFingerprint)
    field.type.methods.single {
        Modifier.isStatic(it.modifiers) && it.returnType?.descriptor == field.typeSign &&
            it.paramTypeNames == listOf("java.util.Map")
    }
}

internal val playlistSyncRunnableModes = findFieldDirect {
    syncModeMap(SyncOfflinePlaylistsRunnableFingerprint)
}

/**
 * Asks the server now which saved playlists changed, and syncs the changed playlists.
 * Matches both schedulers of the app, which a server flag picks from.
 */
private object CheckOfflinePlaylistsNowFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("Ljava/lang/String;"), // Identity of the account
    filters = listOf(
        string("forceSync"),
        string("offline_pas", StringComparisonType.STARTS_WITH)
    )
)

internal val checkOfflinePlaylistsNowMethods = findMethodListDirect {
    CheckOfflinePlaylistsNowFingerprint.matchAll().map { it.method }
}

/**
 * Schedules the next check of the saved playlists with the interval of the server,
 * when the saved videos of an account are loaded. Matches both schedulers of the app.
 */
private object ScheduleOfflinePlaylistsCheckFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("Ljava/lang/String;"), // Identity of the account
    filters = listOf(
        string("offline_pas", StringComparisonType.STARTS_WITH),
        methodCall(
            parameters = listOf("Ljava/lang/String;"),
            returnType = "J"
        )
    )
)

internal val scheduleOfflinePlaylistsCheckMethods = findMethodListDirect {
    ScheduleOfflinePlaylistsCheckFingerprint.matchAll().map { it.method }
}

/**
 * Checks the saved playlists, and syncs the playlists that changed for the server, or all playlists.
 */
internal object SyncOfflinePlaylistsCheckFingerprint : Fingerprint(
    returnType = "I",
    parameters = listOf(
        "Ljava/lang/String;", // Identity of the account
        "L",
        "Z" // If all playlists are synced
    ),
    filters = listOf(
        string("[Offline] PlaylistSyncCheckRequest failed")
    )
)
