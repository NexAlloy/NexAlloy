package io.github.nexalloy.morphe.youtube.misc.backgroundplayback

import io.github.nexalloy.AllowAbstract
import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.SkipTest
import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.OpcodesFilter
import io.github.nexalloy.morphe.ResourceType
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findClassDirect
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.findMethodListDirect
import io.github.nexalloy.morphe.literal
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.opcode
import io.github.nexalloy.morphe.resourceLiteral
import io.github.nexalloy.morphe.string
import io.github.nexalloy.morphe.youtube.layout.hide.shorts.ReelWatchFragmentClassFingerprint
import io.github.nexalloy.morphe.youtube.layout.shortsautoplay.ReelEnumConstructorFingerprint
import io.github.nexalloy.morphe.youtube.misc.fix.mediasession.BackgroundPlaybackStopFingerprint
import java.lang.reflect.Modifier
import org.luckypray.dexkit.result.ClassData
import org.luckypray.dexkit.result.MethodData

internal object BackgroundPlaybackManagerFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = "Z",
    parameters = listOf("L"),
    filters = listOf(
        opcode(Opcode.AND_INT_LIT16),
        // Case number of a proto oneof field.
        literal(64657230, location = MatchAfterWithin(10)),
        opcode(Opcode.IF_NE, location = MatchAfterImmediately()),
        opcode(Opcode.CHECK_CAST, location = MatchAfterWithin(10)),
        fieldAccess(opcode = Opcode.IGET_BOOLEAN, type = "Z")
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

internal const val AUTOMATIC_FOREGROUND_PLAYBACK_RESUME_FLAG = 45770945L

/**
 * 21.50 and older. 21.51+ always does what this flag enables.
 */
@RequireAppVersion("21.15.000", maxVersion = "21.30.000")
internal object AutomaticForegroundPlaybackResumeFeatureFlagFingerprint : Fingerprint(
    filters = listOf(
        literal(AUTOMATIC_FOREGROUND_PLAYBACK_RESUME_FLAG)
    )
)

/**
 * Calls of the flag accessor of [AutomaticForegroundPlaybackResumeFeatureFlagFingerprint] in a class.
 * 21.29 and older only.
 */
@get:RequireAppVersion("21.15.000", maxVersion = "21.30.000")
internal val automaticForegroundPlaybackResumeFlagAccessorCallers = findMethodListDirect {
    Fingerprint(
        classFingerprint = PlayingWhenBackgroundedFingerprint,
        filters = listOf(
            methodCall(reference = { AutomaticForegroundPlaybackResumeFeatureFlagFingerprint() })
        )
    ).matchAll().map { it.method }
}

/**
 * Saves and restores if the video was playing when the app went to the background. Its class and
 * the class of the main activity that restores it read the automatic foreground playback resume flag
 * when the app goes to the background and returns to the foreground.
 */
@SkipTest
internal object PlayingWhenBackgroundedFingerprint : Fingerprint(
    filters = listOf(
        string("was_playing_when_backgrounded")
    )
)

@get:RequireAppVersion("21.30.000", maxVersion = "21.51.000")
internal val playingWhenBackgroundedMethods = findMethodListDirect {
    Fingerprint(
        classFingerprint = PlayingWhenBackgroundedFingerprint,
        filters = AutomaticForegroundPlaybackResumeFeatureFlagFingerprint.filters
    ).matchAll().map { it.method }
}

/**
 * Restores if the video was playing when the app went to the background.
 * 21.51+, older versions read [AutomaticForegroundPlaybackResumeFeatureFlagFingerprint] first.
 */
@RequireAppVersion("21.51.000")
internal object RestorePlayingWhenBackgroundedFingerprint : Fingerprint(
    name = "<init>",
    filters = listOf(
        string("was_playing_when_backgrounded"),
        methodCall(
            smali = "Landroid/os/Bundle;->getBoolean(Ljava/lang/String;)Z",
            location = MatchAfterWithin(5)
        ),
        opcode(Opcode.MOVE_RESULT, location = MatchAfterImmediately()),
        fieldAccess(opcode = Opcode.IPUT_BOOLEAN, location = MatchAfterWithin(5))
    )
)

/**
 * Saves if the video was playing when the app went to the background.
 * 21.51+, older versions read [AutomaticForegroundPlaybackResumeFeatureFlagFingerprint] first.
 */
@RequireAppVersion("21.51.000")
internal object SavePlayingWhenBackgroundedFingerprint : Fingerprint(
    filters = listOf(
        fieldAccess(
            reference = { RestorePlayingWhenBackgroundedFingerprint.instructionMatches.last().instruction.fieldRef!! },
            opcode = Opcode.IGET_BOOLEAN
        ),
        string("was_playing_when_backgrounded", location = MatchAfterWithin(5))
    )
)

/**
 * The app goes to the background. The match is the call that keeps if the video is playing.
 * 21.51+, older versions read [AutomaticForegroundPlaybackResumeFeatureFlagFingerprint] first.
 */
@RequireAppVersion("21.51.000")
internal object KeepPlayingWhenBackgroundedFingerprint : Fingerprint(
    classFingerprint = RestorePlayingWhenBackgroundedFingerprint,
    returnType = "V",
    parameters = listOf("Z"),
    filters = listOf(
        methodCall(
            definingClass = {
                RestorePlayingWhenBackgroundedFingerprint.instructionMatches.last().instruction.fieldRef!!.declaredClass.descriptor
            },
            parameters = listOf(),
            returnType = "V"
        )
    )
)

@get:RequireAppVersion(minVersion = "21.51.000")
internal val keepPlayingStateMethod = findMethodDirect {
    KeepPlayingWhenBackgroundedFingerprint.instructionMatches.first().instruction.methodRef!!
}

/**
 * The app returns to the foreground. The last call resumes the video if it was playing
 * when the app went to the background, and the first one after a configuration change.
 * 21.51+, older versions read [AutomaticForegroundPlaybackResumeFeatureFlagFingerprint] first.
 */
@RequireAppVersion("21.51.000")
internal object ResumePlayingWhenForegroundedFingerprint : Fingerprint(
    classFingerprint = RestorePlayingWhenBackgroundedFingerprint,
    returnType = "V",
    parameters = listOf("Z"),
    filters = listOf(
        methodCall(smali = "Ljava/util/concurrent/Executor;->execute(Ljava/lang/Runnable;)V"),
        opcode(Opcode.GOTO, location = MatchAfterImmediately()),
        // If a video is loaded.
        opcode(Opcode.IF_EQZ, location = MatchAfterImmediately()),
        // NexAlloy: intercept the resume task before it is wrapped for the executor.
        methodCall(opcode = Opcode.INVOKE_DIRECT, name = "<init>"),
        methodCall(
            opcode = Opcode.INVOKE_STATIC,
            parameters = listOf("Ljava/lang/Runnable;"),
            returnType = "Ljava/lang/Runnable;"
        ),
        methodCall(smali = "Ljava/util/concurrent/Executor;->execute(Ljava/lang/Runnable;)V")
    )
)

@get:RequireAppVersion("21.51.000")
internal val resumePlaybackTaskClass = findClassDirect {
    ResumePlayingWhenForegroundedFingerprint.instructionMatches[3].instruction.methodRef!!.declaredClass!!
}

@get:RequireAppVersion("21.51.000")
internal val wrapResumePlaybackTask = findMethodDirect {
    ResumePlayingWhenForegroundedFingerprint.instructionMatches[4].instruction.methodRef!!
}

/**
 * Returns if the background playback setting of YouTube (Settings > Background & downloads) allows
 * background playback now: always, or only with headphones and headphones are connected.
 */
@RequireAppVersion("21.15.000")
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

/**
 * Reads the background playback setting of the account and calls [BackgroundPlaybackSettingAllowedFingerprint].
 */
@RequireAppVersion("21.15.000")
internal object BackgroundPlaybackSettingFingerprint : Fingerprint(
    classFingerprint = BackgroundPlaybackSettingAllowedFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Z",
    parameters = listOf(),
    filters = listOf(
        // Setting store of the account.
        methodCall(
            opcode = Opcode.INVOKE_INTERFACE,
            returnType = "Lcom/google/protobuf/MessageLite;",
            parameters = listOf()
        ),
        methodCall(reference = { BackgroundPlaybackSettingAllowedFingerprint() })
    )
)

/**
 * Constructor of the class of [BackgroundPlaybackSettingFingerprint]. The class is merged with other classes,
 * and this is the constructor that takes the setting store and the audio manager the setting method reads.
 * The number of other parameters differs between app versions.
 */
@get:RequireAppVersion("21.15.000")
internal val backgroundPlaybackSettingConstructor = findMethodDirect {
    val setting = BackgroundPlaybackSettingFingerprint.match()
    val store = setting.instructionMatches.first().instruction.methodRef!!.declaredClass!!
    val audio = BackgroundPlaybackSettingAllowedFingerprint().paramTypes[1]
    object : Fingerprint(
        definingClass = setting.method.declaredClass!!.descriptor,
        accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR),
        filters = listOf(
            // Super constructor.
            methodCall(opcode = Opcode.INVOKE_DIRECT, name = "<init>")
        )
    ) {
        override fun matchesMethod(method: MethodData): Boolean {
            val parameters = method.paramTypes
            return parameters.size >= 2 && parameters[0] == store && parameters[1] == audio
        }
    }()
}

/**
 * Sets if the player plays when ready: the only call of setPlayWhenReady of ExoPlayer in the player.
 */
@RequireAppVersion("21.15.000")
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
internal object PlayerLoadVideoFingerprint : Fingerprint(
    returnType = "L",
    parameters = listOf("L"),
    filters = listOf(
        string("loadVideo."),
        // NexAlloy: hook the value producer just before the requested state is written.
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

internal const val AUTOMATIC_PLAYBACK_PAUSED_IN_FLYOUT_FLAG = 45741823L

/**
 * 21.46+
 */
@RequireAppVersion("21.46.000")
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

/**
 * 21.45 and older.
 */
@RequireAppVersion(maxVersion = "21.46.000")
internal object KidsBackgroundPlaybackPolicyControllerLegacyFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("I", "L", "L"),
    filters = listOf(
        literal(5),
    ) + OpcodesFilter.opcodesToFilters(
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

internal const val SHORTS_BACKGROUND_PLAYBACK_FLAG = 45415425L

// Fix 'E/InputDispatcher: Window handle pip_input_consumer has no registered input channel'
// PiP input consumer feature flag.
internal const val PIP_INPUT_CONSUMER_FLAG = 45638483L

internal const val NEW_PLAYER_TYPE_ENUM_FLAG = 45698813L

internal const val ARTWORK_CHANGE = 0x100

/**
 * Sets the artwork of the state of the playback media session, such as the thumbnail of the playback notification,
 * and returns the change of the state, or 0 if there is no artwork and there was none before.
 */
@RequireAppVersion("20.51.000")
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
        literal(ARTWORK_CHANGE, opcodes = listOf(Opcode.CONST_16), location = MatchAfterImmediately())
    )
) {
    // The state class implements the interface of the state. Some versions have a class
    // with the same method for a second state, which implements nothing.
    override fun matchesMethod(method: MethodData) = method.declaredClass!!.interfaces.isNotEmpty()
}

/**
 * If the Shorts player keeps its listeners in the picture in picture window.
 */
internal const val SHORTS_KEEP_LISTENERS_FEATURE_FLAG = 45621798L

/**
 * onPause of the Shorts watch fragment. Removes the listeners of the Shorts player,
 * except in the picture in picture window.
 */
@RequireAppVersion("21.51.000")
internal object ReelWatchFragmentOnPauseFingerprint : Fingerprint(
    classFingerprint = ReelWatchFragmentClassFingerprint,
    returnType = "V",
    parameters = listOf(),
    filters = listOf(
        literal(SHORTS_KEEP_LISTENERS_FEATURE_FLAG),
        // Picture in picture window.
        fieldAccess(opcode = Opcode.IGET_BOOLEAN, definingClass = "this", type = "Z"),
        // Removes the listeners.
        methodCall(opcode = Opcode.INVOKE_DIRECT, definingClass = "this", parameters = listOf(), returnType = "V"),
        // If the listeners are added again when the picture in picture window opens.
        fieldAccess(opcode = Opcode.IPUT_BOOLEAN, definingClass = "this", type = "Z")
    )
)

/**
 * onStop of the Shorts watch fragment. Always pauses the Short.
 */
@RequireAppVersion("21.51.000")
internal object ReelWatchFragmentOnStopFingerprint : Fingerprint(
    classFingerprint = ReelWatchFragmentClassFingerprint,
    returnType = "V",
    parameters = listOf(),
    filters = listOf(
        literal(SHORTS_KEEP_LISTENERS_FEATURE_FLAG),
        // Removes the listeners.
        methodCall(opcode = Opcode.INVOKE_DIRECT, definingClass = "this", parameters = listOf(), returnType = "V"),
        // Pauses the player.
        methodCall(opcode = Opcode.INVOKE_VIRTUAL, parameters = listOf("Z", "I"), returnType = "V"),
        methodCall(smali = "Landroid/app/Activity;->isFinishing()Z"),
        // Detaches the player from the activity.
        methodCall(opcode = Opcode.INVOKE_VIRTUAL, parameters = listOf("Z"), returnType = "V")
    )
)

/**
 * onResume of the Shorts watch fragment.
 */
@RequireAppVersion("21.51.000")
internal object ReelWatchFragmentOnResumeFingerprint : Fingerprint(
    classFingerprint = ReelWatchFragmentClassFingerprint,
    returnType = "V",
    parameters = listOf(),
    filters = listOf(
        string("r_fr")
    )
)

/**
 * Sets if the player repeats the Short.
 */
@RequireAppVersion("21.51.000")
internal object ReelWatchFragmentUpdateRepeatFingerprint : Fingerprint(
    classFingerprint = ReelWatchFragmentClassFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf(),
    filters = listOf(
        methodCall(
            definingClass = "this",
            parameters = listOf("L", "L"),
            returnType = { ReelEnumConstructorFingerprint().declaredClass!!.descriptor }
        ),
        methodCall(opcode = Opcode.INVOKE_INTERFACE, parameters = listOf("Z"), returnType = "V")
    )
)

/**
 * Starts the transition of the playback to the background, if the video can play in the background.
 */
@RequireAppVersion("21.51.000")
internal object BackgroundTransitionFingerprint : Fingerprint(
    classFingerprint = BackgroundPlaybackStopFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL, AccessFlags.DECLARED_SYNCHRONIZED),
    returnType = "L",
    parameters = listOf()
)

/**
 * If the Shorts player uses the background player service and the media notification.
 */
@RequireAppVersion("21.51.000")
internal object ShortsBackgroundServiceFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Z",
    parameters = listOf(),
    filters = listOf(
        literal(45840961L),
        methodCall(opcode = Opcode.INVOKE_VIRTUAL, parameters = listOf(), returnType = "Z")
    )
)

/**
 * If the controls of the media session work for Shorts. They do nothing if the flag is off.
 */
internal const val SHORTS_MEDIA_SESSION_CONTROLS_FLAG = 45728291L

/**
 * If the object that updates the information of a media session uses the events of its own player.
 * If the flag is off it uses the event bus of the app, that does not have the events of the Shorts player.
 */
internal const val MEDIA_SESSION_UPDATER_PLAYER_EVENTS_FLAG = 45673165L

/**
 * If the changes of the media session information are collected, and then sent together to the media session
 * and to the media notification. If the flag is off they get each change from the information itself.
 */
internal const val MEDIA_SESSION_UPDATE_BATCHING_FLAG = 45737166L

/**
 * If the media session gets the collected changes of [MEDIA_SESSION_UPDATE_BATCHING_FLAG].
 * It only gets them from the watch player, also if another player is the owner of the session.
 */
internal const val MEDIA_SESSION_UPDATE_BATCHING_LISTENER_FLAG = 45740757L

/**
 * Called with the image of the media session and of the media notification, or null while they are loaded.
 * Sets them for the watch player.
 */
@RequireAppVersion("21.51.000")
internal object MediaSessionImagesLoadedFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("Landroid/graphics/Bitmap;", "Landroid/graphics/Bitmap;"),
    filters = listOf(
        // Object that updates the information of the media session.
        methodCall(
            opcode = Opcode.INVOKE_INTERFACE,
            parameters = listOf("Landroid/graphics/Bitmap;", "Landroid/graphics/Bitmap;"),
            returnType = "V"
        ),
        // Information of the media session.
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            parameters = listOf("Landroid/graphics/Bitmap;", "Landroid/graphics/Bitmap;"),
            returnType = "I"
        )
    )
)

/**
 * Sets the title and the subtitle of the media session.
 */
@RequireAppVersion("21.51.000")
internal object MediaSessionInformationSetTitleFingerprint : Fingerprint(
    definingClass = { MediaSessionImagesLoadedFingerprint.instructionMatches.last().instruction.methodRef!!.declaredClass!!.descriptor },
    returnType = "V",
    parameters = listOf("Ljava/lang/CharSequence;", "Ljava/lang/CharSequence;")
)

/**
 * Method of the player that calls [BackgroundTransitionFingerprint].
 */
@RequireAppVersion("21.51.000")
internal object PlayerMoveToBackgroundFingerprint : Fingerprint(
    definingClass = { ReelWatchFragmentOnStopFingerprint.instructionMatches[2].instruction.methodRef!!.declaredClass!!.descriptor },
    returnType = "L",
    parameters = listOf(),
    filters = listOf(
        fieldAccess(
            opcode = Opcode.IGET_OBJECT,
            definingClass = "this",
            type = { BackgroundTransitionFingerprint().declaredClass!!.descriptor }
        ),
        methodCall(reference = { BackgroundTransitionFingerprint() })
    )
)

// Component of each player, that creates its objects when they are first used.
private fun ClassData.interfaceMethods(): Sequence<MethodData> =
    methods.asSequence() + interfaces.asSequence().flatMap { it.interfaceMethods() }

private fun MethodData.isGetterOf(type: ClassData) = paramCount == 0 && returnType == type

@get:RequireAppVersion("21.51.000")
internal val shortsPlayerComponent = findFieldDirect {
    val updater = MediaSessionImagesLoadedFingerprint.instructionMatches.first().instruction.methodRef!!.declaredClass!!
    ReelWatchFragmentOnStopFingerprint().declaredClass!!.fields.single { field ->
        Modifier.isInterface(field.type.modifiers) && field.type.interfaceMethods().any { it.isGetterOf(updater) }
    }
}

@get:AllowAbstract
@get:RequireAppVersion("21.51.000")
internal val shortsMediaSessionUpdater = findMethodDirect {
    val type = MediaSessionImagesLoadedFingerprint.instructionMatches.first().instruction.methodRef!!.declaredClass!!
    shortsPlayerComponent().type.interfaceMethods().filter { it.isGetterOf(type) }.distinctBy { it.descriptor }.single()
}

@get:AllowAbstract
@get:RequireAppVersion("21.51.000")
internal val shortsMediaSessionInformation = findMethodDirect {
    val type = MediaSessionImagesLoadedFingerprint.instructionMatches.last().instruction.methodRef!!.declaredClass!!
    shortsPlayerComponent().type.interfaceMethods().filter { it.isGetterOf(type) }.distinctBy { it.descriptor }.single()
}

@get:RequireAppVersion("21.51.000")
internal val shortsPlayer = findFieldDirect {
    val stop = ReelWatchFragmentOnStopFingerprint.match()
    val pause = stop.instructionMatches[2]
    val player = pause.instruction.methodRef!!.declaredClass!!
    stop.method.instructions.take(pause.index).last {
        it.opcode == Opcode.IGET_OBJECT.opCode && it.fieldRef!!.type == player
    }.fieldRef!!
}

@get:RequireAppVersion("21.51.000")
internal val shortsBackgroundTransition = findFieldDirect {
    PlayerMoveToBackgroundFingerprint.instructionMatches.first().instruction.fieldRef!!
}

@get:RequireAppVersion("21.51.000")
internal val shortsPlayerInBackground = findMethodDirect {
    // The player is not detached from the activity if it is in the background.
    val detach = ReelWatchFragmentOnStopFingerprint.instructionMatches.last().instruction.methodRef!!
    val player = shortsPlayer().type
    detach.instructions.mapNotNull { it.methodRef }.single {
        it.declaredClass == player && it.paramCount == 0 && it.returnTypeName == "boolean"
    }
}

@get:RequireAppVersion("21.51.000")
internal val shortsRemoveListeners = findMethodDirect {
    val remove = ReelWatchFragmentOnStopFingerprint.instructionMatches[1].instruction.methodRef!!
    check(remove == ReelWatchFragmentOnPauseFingerprint.instructionMatches[2].instruction.methodRef)
    remove
}

@get:RequireAppVersion("21.51.000")
internal val shortsPlayerPause = findMethodDirect {
    ReelWatchFragmentOnStopFingerprint.instructionMatches[2].instruction.methodRef!!
}

@get:RequireAppVersion("21.51.000")
internal val shortsListenersRemoved = findFieldDirect {
    ReelWatchFragmentOnPauseFingerprint.instructionMatches.last().instruction.fieldRef!!
}
