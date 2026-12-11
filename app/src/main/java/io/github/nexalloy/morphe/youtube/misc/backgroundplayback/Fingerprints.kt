package io.github.nexalloy.morphe.youtube.misc.backgroundplayback

import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.SkipTest
import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.StrictQuery
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.OpcodesFilter
import io.github.nexalloy.morphe.ResourceType
import io.github.nexalloy.morphe.accessFlags
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.opcode
import io.github.nexalloy.morphe.string
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.findMethodListDirect
import io.github.nexalloy.morphe.literal
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.parameters
import io.github.nexalloy.morphe.resourceLiteral
import io.github.nexalloy.morphe.resourceMappings
import io.github.nexalloy.morphe.returns

val prefBackgroundAndOfflineCategoryId get() = resourceMappings["string", "pref_background_and_offline_category"]

object BackgroundPlaybackManagerFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = "Z",
    parameters = listOf("L"),
    filters = OpcodesFilter.opcodesToFilters(
        Opcode.CONST_4,
        Opcode.IF_EQZ,
        Opcode.IGET,
        Opcode.AND_INT_LIT16,
        Opcode.IF_EQZ,
        Opcode.IGET_OBJECT,
        Opcode.IF_NEZ,
        Opcode.SGET_OBJECT,
        Opcode.IGET,
        Opcode.CONST,
        Opcode.IF_NE,
        Opcode.IGET_OBJECT,
        Opcode.IF_NEZ,
        Opcode.SGET_OBJECT,
        Opcode.IGET,
        Opcode.IF_NE,
        Opcode.IGET_OBJECT,
        Opcode.CHECK_CAST,
        Opcode.GOTO,
        Opcode.SGET_OBJECT,
        Opcode.GOTO,
        Opcode.CONST_4,
        Opcode.IF_EQZ,
        Opcode.IGET_BOOLEAN,
        Opcode.IF_EQZ,
    )
)

/**
 * 21.23+
 */
@RequireAppVersion("21.23.000")
internal object BackgroundPlaybackSettingsFingerprint : Fingerprint(
    returnType = "Ljava/lang/Object;",
    parameters = listOf("Ljava/lang/Object;"),
    filters = listOf(
        // Background playback allowed.
        methodCall(opcode = Opcode.INVOKE_VIRTUAL, returnType = "Z", parameters = listOf()),
        methodCall(
            smali = "Ljava/lang/Boolean;->booleanValue()Z",
            location = MatchAfterWithin(2)
        ),
        resourceLiteral(
            ResourceType.STRING,
            "pref_background_and_offline_category",
            location = MatchAfterWithin(10)
        ),
        resourceLiteral(ResourceType.STRING, "pref_background_category")
    )
)

/**
 * 21.22 and lower.
 */
@RequireAppVersion(maxVersion = "21.23.000")
internal object BackgroundPlaybackSettingsLegacyFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Ljava/lang/String;",
    parameters = listOf(),
    filters = listOf(
        methodCall(returnType = "Z"),
        // Background playback allowed.
        methodCall(returnType = "Z"),
        resourceLiteral(ResourceType.STRING, "pref_background_and_offline_category"),
        resourceLiteral(ResourceType.STRING, "pref_background_category")
    )
)

@get:RequireAppVersion("21.23.000")
val backgroundPlaybackSettingsSubFingerprint = findMethodDirect {
    BackgroundPlaybackSettingsFingerprint.instructionMatches.first().instruction.methodRef!!
}

@get:RequireAppVersion(maxVersion = "21.23.000")
val backgroundPlaybackSettingsLegacySubFingerprint = findMethodDirect {
    BackgroundPlaybackSettingsLegacyFingerprint.instructionMatches[1].instruction.methodRef!!
}

@RequireAppVersion(maxVersion = "21.46.000")
object KidsBackgroundPlaybackPolicyControllerLegacyFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("I", "L", "L"),
    filters = OpcodesFilter.opcodesToFilters(
        Opcode.CONST_4,
        Opcode.IF_NE,
        Opcode.SGET_OBJECT,
        Opcode.IF_NE,
        Opcode.IGET,
        Opcode.CONST_4,
        Opcode.IF_NE,
        Opcode.IGET_OBJECT,
    )
)

val backgroundPlaybackManagerShortsFingerprint = findMethodListDirect {
    /*
    * two matches in versions 21.02.32
    * It doesn't seem to be an A/B test;
    * it seems to be a different method that checks an additional property to determine the result.
    * */
    findMethod {
        matcher {
            accessFlags(AccessFlags.PUBLIC, AccessFlags.STATIC)
            returns("Z")
            parameters("L")
            literal { 151635310 }
        }
    }
}

@get:RequireAppVersion("21.15.000")
val playingWhenBackgroundedMethods = findMethodListDirect {
    findMethod { matcher { addEqString("was_playing_when_backgrounded") } }
        .map { it.declaredClass!! }.distinctBy { it.descriptor }
        .flatMap { it.methods }
}

@RequireAppVersion(minVersion = "21.46.000")
internal object KidsBackgroundPlaybackPolicyControllerFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf("I", "Z", "Z", "Z", "L"),
    filters = listOf(
        opcode(Opcode.IGET),
        literal(5, location = MatchAfterWithin(8)),
        literal(2, location = MatchAfterWithin(5)),
        literal(3, location = MatchAfterWithin(8)),
        literal(0x13, location = MatchAfterWithin(12)),
    )
)
internal object BackgroundPlaybackSettingAllowedFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = "Z",
    parameters = listOf("L", "L", "L"),
    filters = listOf(
        methodCall(definingClass = "Landroid/media/AudioManager;", name = "isWiredHeadsetOn"),
        methodCall(definingClass = "Landroid/media/AudioManager;", name = "isBluetoothA2dpOn"),
        methodCall(definingClass = "Landroid/media/AudioManager;", name = "isBluetoothScoOn")
    )
)
@RequireAppVersion(minVersion = "21.15.000")
internal object BackgroundPlaybackSettingFingerprint : Fingerprint(
    classFingerprint = BackgroundPlaybackSettingAllowedFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Z",
    parameters = listOf(),
    filters = listOf(
        methodCall(opcode = Opcode.INVOKE_INTERFACE, returnType = "Lcom/google/protobuf/MessageLite;", parameters = listOf()),
        methodCall(opcode = Opcode.INVOKE_STATIC, parameters = listOf("L", "L", "L"), returnType = "Z")
    )
)
@get:RequireAppVersion(minVersion = "21.15.000")
val backgroundPlaybackSettingConstructor = findMethodDirect {
    val setting = BackgroundPlaybackSettingFingerprint.match()
    val store = setting.instructionMatches[0].instruction.methodRef!!.declaredClass!!
    val audio = BackgroundPlaybackSettingAllowedFingerprint().paramTypes[1]
    setting.method.declaredClass!!.methods.single {
        it.name == "<init>" && it.paramTypes.size >= 2 && it.paramTypes[0] == store && it.paramTypes[1] == audio
    }
}

@SkipTest
internal object MediaSessionArtworkStateFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "I",
    parameters = listOf("Landroid/graphics/Bitmap;", "Landroid/graphics/Bitmap;"),
    filters = listOf(
        opcode(Opcode.IF_NEZ),
        opcode(Opcode.IF_NEZ, location = MatchAfterImmediately()),
        fieldAccess(opcode = Opcode.IGET_OBJECT, type = "Landroid/graphics/Bitmap;", location = MatchAfterImmediately()),
        opcode(Opcode.IF_NEZ, location = MatchAfterImmediately()),
        fieldAccess(opcode = Opcode.IGET_OBJECT, type = "Landroid/graphics/Bitmap;", location = MatchAfterImmediately()),
        opcode(Opcode.IF_NEZ, location = MatchAfterImmediately()),
        // No change.
        opcode(Opcode.CONST_4, location = MatchAfterImmediately()),
        fieldAccess(opcode = Opcode.IPUT_OBJECT, type = "Landroid/graphics/Bitmap;"),
        fieldAccess(opcode = Opcode.IPUT_OBJECT, type = "Landroid/graphics/Bitmap;", location = MatchAfterImmediately()),
        // Change of the artwork.
        opcode(Opcode.CONST_16, location = MatchAfterImmediately())
    )
)
@get:RequireAppVersion(minVersion = "20.51.000")
val mediaSessionArtworkStateMethod = findMethodDirect {
    MediaSessionArtworkStateFingerprint.matchAll().single {
        it.method.declaredClass!!.interfaces.isNotEmpty()
    }.also { check(it.instructionMatches.last().instruction.literal == 0x100L) }.method
}

/**
 * Sets if the player plays when ready: the only call of setPlayWhenReady of ExoPlayer in the player.
 */
@RequireAppVersion("21.15.000")
@StrictQuery
internal object PlayerSetPlayWhenReadyFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf("Z", "Z"),
    filters = listOf(
        // Requested play when ready state.
        fieldAccess(opcode = Opcode.IGET_BOOLEAN, type = "Z"),
        fieldAccess(opcode = Opcode.IPUT_BOOLEAN, type = "Z"),
        opcode(Opcode.IF_EQZ, location = MatchAfterImmediately()),
        opcode(Opcode.CONST_4, location = MatchAfterImmediately()),
        // Resume after seek state, cleared when playback starts.
        fieldAccess(opcode = Opcode.IPUT_BOOLEAN, type = "Z", location = MatchAfterImmediately()),
        methodCall(
            definingClass = "Landroidx/media3/exoplayer/ExoPlayer;",
            returnType = "V",
            parameters = listOf("Z")
        )
    )
)

/**
 * Loads a video in the player of [PlayerSetPlayWhenReadyFingerprint], and sets the requested
 * play when ready state from the load request.
 */
@RequireAppVersion("21.15.000")
@StrictQuery
internal object PlayerLoadVideoFingerprint : Fingerprint(
    returnType = "L",
    parameters = listOf("L"),
    filters = listOf(
        string("loadVideo."),
        // NexAlloy hooks the value producer just before the requested state is written.
        methodCall(returnType = "Z", opcodes = listOf(Opcode.INVOKE_STATIC, Opcode.INVOKE_VIRTUAL)),
        opcode(Opcode.MOVE_RESULT, location = MatchAfterImmediately()),
        fieldAccess(
            opcodes = listOf(Opcode.IPUT_BOOLEAN),
            location = MatchAfterWithin(2),
            reference = { PlayerSetPlayWhenReadyFingerprint.instructionMatches.first().instruction.fieldRef!! }
        ),
        // Applies the state to ExoPlayer.
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            returnType = "V",
            parameters = listOf("L"),
            location = MatchAfterImmediately()
        )
    )
)

/**
 * Starts the reload that recovers from a playback error: logs the error and stops the player.
 */
@RequireAppVersion("21.15.000")
@StrictQuery
internal object PlaybackRecoveryFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("L", "L", "L"),
    filters = listOf(
        string("sabr.fallback"),
        string("c.")
    )
)

/**
 * Calls [PlaybackRecoveryFingerprint] and reloads the video with a load request that starts playback.
 */
@RequireAppVersion("21.15.000")
@StrictQuery
internal object PlaybackRecoveryReloadFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf(),
    filters = listOf(
        methodCall(reference = { PlaybackRecoveryFingerprint() })
    )
)

@get:RequireAppVersion("21.15.000")
internal val playbackRequestedPlayWhenReadyField = findFieldDirect {
    PlayerSetPlayWhenReadyFingerprint.instructionMatches.first().instruction.fieldRef!!
}

@get:RequireAppVersion("21.15.000")
internal val playbackResumeAfterSeekField = findFieldDirect {
    PlayerSetPlayWhenReadyFingerprint.instructionMatches[4].instruction.fieldRef!!
}

@get:RequireAppVersion("21.15.000")
internal val playbackPreviousStateField = findFieldDirect {
    val stateClass = playbackRequestedPlayWhenReadyField().declaredClass
    val load = PlayerLoadVideoFingerprint.match()
    load.method.instructions.take(load.instructionMatches[3].index)
        .mapNotNull { it.fieldRef }
        .filter { it.declaredClass == load.method.declaredClass && it.type == stateClass }
        .distinctBy { it.descriptor }
        .single()
}

@get:RequireAppVersion("21.15.000")
internal val playbackLoadRequestShouldPlayMethod = findMethodDirect {
    PlayerLoadVideoFingerprint.instructionMatches[1].instruction.methodRef!!
}
