/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 */

package io.github.nexalloy.morphe.music.interaction.downloads

import io.github.nexalloy.SkipTest
import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.ResourceType
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.instanceOf
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.music.layout.hide.flyoutmenu.MenuItemFingerprint
import io.github.nexalloy.morphe.opcode
import io.github.nexalloy.morphe.resourceLiteral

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
