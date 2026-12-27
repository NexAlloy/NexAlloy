package io.github.nexalloy.morphe.youtube.layout.hide.general

import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.SkipTest
import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterLast
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.OpcodesFilter.Companion.opcodesToFilters
import io.github.nexalloy.morphe.ResourceType
import io.github.nexalloy.morphe.StringComparisonType
import io.github.nexalloy.morphe.checkCast
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findClassDirect
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findFieldListDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.findMethodListDirect
import io.github.nexalloy.morphe.literal
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.opcode
import io.github.nexalloy.morphe.resourceLiteral
import io.github.nexalloy.morphe.shared.layout.comments.InformationButtonFingerprint
import io.github.nexalloy.morphe.string
import io.github.nexalloy.morphe.youtube.video.speed.custom.TapAndHoldSpeedFingerprint
import java.lang.reflect.Modifier
import org.luckypray.dexkit.DexKitBridge
import org.luckypray.dexkit.result.ClassData
import org.luckypray.dexkit.result.FieldData

internal object HideShowMoreButtonSetViewFingerprint : Fingerprint(
    returnType = "V",
    filters = listOf(
        resourceLiteral(ResourceType.ID, "link_text_start"),
        fieldAccess(
            opcode = Opcode.IPUT_OBJECT,
            definingClass = "this",
            type = "Landroid/widget/TextView;"
        ),
        resourceLiteral(ResourceType.ID, "expand_button_container"),
        fieldAccess(
            opcode = Opcode.IPUT_OBJECT,
            definingClass = "this",
            type = "Landroid/view/View;"
        )
    )
)

internal object HideShowMoreButtonGetParentViewFingerprint : Fingerprint(
    classFingerprint = HideShowMoreButtonSetViewFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Landroid/view/View;",
    parameters = listOf()
)

internal object HideShowMoreButtonFingerprint : Fingerprint(
    classFingerprint = HideShowMoreButtonSetViewFingerprint,
    returnType = "V",
    parameters = listOf("L", "Ljava/lang/Object;"),
    filters = listOf(
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            smali = "Landroid/view/View;->setContentDescription(Ljava/lang/CharSequence;)V"
        )
    )
)

internal val showMoreTextViewField = findFieldDirect {
    HideShowMoreButtonSetViewFingerprint.instructionMatches[1].instruction.fieldRef!!
}

internal val showMoreButtonContainerField = findFieldDirect {
    HideShowMoreButtonSetViewFingerprint.instructionMatches[3].instruction.fieldRef!!
}

internal object YouTubeDoodlesImageViewFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Landroid/view/View;",
    parameters = listOf("L", "L"),
    filters = listOf(
        resourceLiteral(ResourceType.ID, "youtube_logo")
    )
)

/**
 * Shows a HaTS survey ("Which of these issues do you have?") in the bottom UI container.
 */
internal object HatsSurveyDisplayFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("L"),
    filters = listOf(
        methodCall(
            definingClass = "Lcom/google/android/apps/youtube/app/common/ui/bottomui/BottomUiContainer;",
            parameters = listOf(),
            returnType = "Lcom/google/android/apps/youtube/app/common/ui/bottomui/HatsContainer;"
        ),
        methodCall(
            definingClass = "Lcom/google/android/apps/youtube/app/common/ui/bottomui/BottomUiContainer;",
            parameters = listOf("L", "L", "L"),
            returnType = "V"
        )
    )
)

internal object PanelSubheaderFingerprint : Fingerprint(
    parameters = listOf("Landroid/view/ViewGroup;", "L"),
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = "V",
    filters = listOf(
        resourceLiteral(ResourceType.ID, "panel_header"),
        resourceLiteral(ResourceType.ID, "close_button"),
        resourceLiteral(ResourceType.ID, "panel_subheader"),
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            name = "removeAllViews",
            location = MatchAfterLast()
        ),
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            name = "setVisibility"
        )
    )
)

@SkipTest
internal object JewelsButtonContainerFingerprint : Fingerprint(
    returnType = "Landroid/view/ViewGroup;",
    parameters = listOf(),
    filters = listOf(
        resourceLiteral(ResourceType.ID, "jewels_button_container"),
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            name = "findViewById"
        ),
        opcode(Opcode.MOVE_RESULT_OBJECT, location = MatchAfterImmediately())
    )
)

internal val jewelsButtonContainerMethods = findMethodListDirect {
    JewelsButtonContainerFingerprint.matchAll().map { it.method }
}

internal object EngagementPanelHeaderButtonFingerprint : Fingerprint(
    classFingerprint = InformationButtonFingerprint,
    returnType = "V",
    parameters = listOf("Landroid/widget/ImageView;", "L"),
    filters = listOf(
        methodCall(
            smali = $$"Landroid/widget/ImageView;->setOnClickListener(Landroid/view/View$OnClickListener;)V"
        ),
        // Icon type to drawable resource.
        methodCall(
            returnType = "I",
            parameters = listOf("L")
        ),
        methodCall(
            smali = "Landroid/widget/ImageView;->setImageResource(I)V",
            location = MatchAfterWithin(5)
        )
    )
)

// The icon resolver is an interface. Only hook its implementations in the header button binder.
internal val engagementPanelIconResources = findMethodListDirect {
    val resolver = EngagementPanelHeaderButtonFingerprint.instructionMatches[1].instruction.methodRef!!
    Fingerprint(
        interfaces = listOf(resolver.declaredClass!!.descriptor),
        name = resolver.name,
        parameters = listOf(resolver.paramTypes.single().descriptor),
        returnType = "I"
    ).matchAll().map { it.method }.filterNot { Modifier.isAbstract(it.modifiers) }
        .also { check(it.isNotEmpty()) }
}

/**
 * Starts the live chat of a live chat renderer with the reload continuation data
 * of its first continuation. The match at index 2 is the read of the reload continuation data.
 */
internal object LiveChatControllerStartFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL, AccessFlags.DECLARED_SYNCHRONIZED),
    returnType = "V",
    parameters = listOf("L"),
    filters = listOf(
        methodCall(name = "get", parameters = listOf("I"), returnType = "Ljava/lang/Object;"),
        opcode(Opcode.CHECK_CAST, MatchAfterWithin(4)),
        fieldAccess(opcode = Opcode.IGET_OBJECT, location = MatchAfterWithin(5)),
        // Creates the continuation from the continuation data.
        methodCall(
            opcode = Opcode.INVOKE_STATIC,
            parameters = listOf("Ljava/lang/Object;"),
            location = MatchAfterWithin(6)
        ),
        methodCall(definingClass = "Ljava/lang/String;", name = "equals", location = MatchAfterWithin(10))
    )
)

internal val liveChatContinuationFactory = findMethodDirect {
    LiveChatControllerStartFingerprint.instructionMatches[3].instruction.methodRef!!
}

internal val liveChatContinuationField = findFieldDirect {
    LiveChatControllerStartFingerprint.instructionMatches[2].instruction.fieldRef!!.type.fields.single {
        it.type.descriptor == "Ljava/lang/String;"
    }
}

/**
 * Requests the chat of a continuation, when the live chat starts or its chat filter is changed.
 * The last match is the field that tells if the first response is still awaited.
 */
internal object LiveChatControllerRequestFingerprint : Fingerprint(
    classFingerprint = LiveChatControllerStartFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL, AccessFlags.DECLARED_SYNCHRONIZED),
    returnType = "V",
    parameters = listOf("L"),
    filters = listOf(
        methodCall(smali = "Ljava/util/Collections;->singletonList(Ljava/lang/Object;)Ljava/util/List;"),
        fieldAccess(opcode = Opcode.IPUT, definingClass = "this", type = "I"),
        // Requests the chat, unless the same request is in progress.
        fieldAccess(opcode = Opcode.IGET_OBJECT, definingClass = "this", location = MatchAfterWithin(5)),
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            returnType = "V",
            parameters = listOf("L"),
            location = MatchAfterImmediately()
        ),
        fieldAccess(
            opcode = Opcode.IPUT_BOOLEAN,
            definingClass = "this",
            location = MatchAfterImmediately()
        )
    )
)

/**
 * Resumes a paused live chat with the continuations of its last response, which the last match reads.
 */
internal object LiveChatControllerResumeFingerprint : Fingerprint(
    classFingerprint = LiveChatControllerStartFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL, AccessFlags.DECLARED_SYNCHRONIZED),
    returnType = "V",
    parameters = listOf(),
    filters = listOf(
        fieldAccess(opcode = Opcode.IGET, definingClass = "this", type = "I"),
        // The state of a paused chat.
        literal(2, location = MatchAfterImmediately()),
        opcode(Opcode.IF_EQ, location = MatchAfterImmediately()),
        fieldAccess(opcode = Opcode.IGET_OBJECT, definingClass = "this", type = "Ljava/util/List;")
    )
)

/**
 * Pauses a started live chat. The responses of a paused live chat are dropped.
 */
internal object LiveChatControllerPauseFingerprint : Fingerprint(
    classFingerprint = LiveChatControllerStartFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL, AccessFlags.DECLARED_SYNCHRONIZED),
    returnType = "V",
    parameters = listOf(),
    filters = listOf(
        fieldAccess(opcode = Opcode.IGET, definingClass = "this", type = "I"),
        // The state of a started chat.
        literal(1, location = MatchAfterImmediately()),
        // The state of a paused chat.
        literal(2, location = MatchAfterWithin(5)),
        fieldAccess(opcode = Opcode.IPUT, definingClass = "this", type = "I", location = MatchAfterImmediately())
    )
)

/**
 * Stops the live chat and clears its messages.
 */
internal object LiveChatControllerStopFingerprint : Fingerprint(
    classFingerprint = LiveChatControllerStartFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("Z"),
    filters = listOf(
        fieldAccess(opcode = Opcode.IPUT_OBJECT, definingClass = "this", type = "Ljava/util/List;"),
        fieldAccess(opcode = Opcode.IPUT, definingClass = "this", type = "I")
    )
)

/**
 * Shows the messages of a response that was not dropped.
 */
internal object LiveChatControllerResponseFingerprint : Fingerprint(
    classFingerprint = LiveChatControllerStartFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("L"),
    filters = listOf(
        fieldAccess(opcode = Opcode.IPUT_OBJECT, definingClass = "this", type = "Ljava/util/List;")
    )
)

/**
 * Shows an error message with a retry button in the live chat.
 */
internal object LiveChatControllerErrorFingerprint : Fingerprint(
    classFingerprint = LiveChatControllerStartFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("Ljava/lang/CharSequence;", "Ljava/lang/Runnable;")
)

/**
 * Starts the live chat when its panel is shown, unless the panel already shows the same chat and
 * the live chat controller is not stopped, which the last match checks.
 */
internal object LiveChatPanelStartFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("L"),
    filters = listOf(
        methodCall(
            opcode = Opcode.INVOKE_STATIC,
            parameters = listOf("Ljava/lang/Object;", "Ljava/lang/Object;"),
            returnType = "Z"
        ),
        methodCall(
            definingClass = { LiveChatControllerStartFingerprint().declaredClass!!.descriptor },
            parameters = listOf(),
            returnType = "Z",
            location = MatchAfterWithin(5)
        )
    )
)

internal val chatController = findFieldDirect {
    LiveChatControllerRequestFingerprint.instructionMatches[2].instruction.fieldRef!!
}

internal val requestChat = findMethodDirect {
    LiveChatControllerRequestFingerprint.instructionMatches[3].instruction.methodRef!!
}

internal val awaitsFirstResponse = findFieldDirect {
    LiveChatControllerRequestFingerprint.instructionMatches.last().instruction.fieldRef!!
}

internal val chatState = findFieldDirect {
    LiveChatControllerResumeFingerprint.instructionMatches.first().instruction.fieldRef!!
}

internal val chatIsNotStopped = findMethodDirect {
    LiveChatPanelStartFingerprint.instructionMatches.last().instruction.methodRef!!
}

@get:RequireAppVersion(minVersion = "21.46.000")
internal val liveChatHeartButtonContainerMethods = findMethodListDirect {
    Fingerprint(
        returnType = "Landroid/view/ViewGroup;",
        parameters = emptyList(),
        filters = listOf(
            resourceLiteral(ResourceType.ID, "lwe_heart_button_container"),
            methodCall(opcode = Opcode.INVOKE_VIRTUAL, name = "findViewById"),
            opcode(Opcode.MOVE_RESULT_OBJECT, location = MatchAfterImmediately())
        )
    ).matchAll().map { it.method }
}

internal object ParseElementFromBufferFingerprint : Fingerprint(
    parameters = listOf("L", "L", "[B", "L", "L"),
    filters = listOf(
        string("Failed to parse Element", StringComparisonType.STARTS_WITH),
    ),
)

private object PlayerOverlayFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "L",
    strings = listOf("player_overlay_in_video_programming"),
)

/** Sets the visibility of the channel watermark from a boolean field of the overlay. */
internal object ShowWatermarkFingerprint : Fingerprint(
    classFingerprint = PlayerOverlayFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("Landroid/content/Context;", "Landroid/view/View;"),
    filters = listOf(
        fieldAccess(opcode = Opcode.IGET_BOOLEAN, definingClass = "this"),
        methodCall(
            opcode = Opcode.INVOKE_STATIC,
            parameters = listOf("Landroid/view/View;", "Z"),
            returnType = "V",
            location = MatchAfterImmediately()
        )
    )
)

internal val showWatermarkSubFingerprint = findMethodDirect {
    ShowWatermarkFingerprint.instructionMatches[1].instruction.methodRef!!
}

@SkipTest
internal object MoreCommentsIconFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Landroid/view/View;",
    parameters = listOf(),
    filters = listOf(
        resourceLiteral(ResourceType.ID, "more_comments_icon"),
        methodCall(opcode = Opcode.INVOKE_VIRTUAL, name = "findViewById"),
        opcode(Opcode.MOVE_RESULT_OBJECT, location = MatchAfterImmediately())
    )
)

val moreCommentsIconMethods = findMethodListDirect {
    MoreCommentsIconFingerprint.matchAll().map { it.method }
}

@SkipTest
internal object BottomSheetMenuItemBuilderFingerprint : Fingerprint(
    returnType = "L",
    parameters = listOf("L"),
    filters = listOf(
        methodCall(
            opcode = Opcode.INVOKE_STATIC,
            returnType = "Ljava/lang/CharSequence;",
            parameters = listOf("L")
        ),
        opcode(Opcode.MOVE_RESULT_OBJECT, location = MatchAfterImmediately()),
        string("Text missing for BottomSheetMenuItem.")
    )
)

val bottomSheetMenuItemBuilders = findMethodListDirect {
    BottomSheetMenuItemBuilderFingerprint.matchAll().map { it.method }
}

val bottomSheetMenuItemTextFingerprint = findMethodDirect {
    BottomSheetMenuItemBuilderFingerprint.matchAll().map {
        it.instructionMatches[0].instruction.methodRef!!
    }.distinct().single()
}

// NexAlloy: The text color resource is shared; validate the complete text binding sequence.
internal object ContextualMenuItemBuilderFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL, AccessFlags.SYNTHETIC),
    returnType = "V",
    parameters = listOf("L", "L"),
    filters = listOf(
        methodCall(
            opcode = Opcode.INVOKE_STATIC,
            returnType = "Ljava/lang/CharSequence;",
            parameters = listOf("L")
        ),
        opcode(Opcode.MOVE_RESULT_OBJECT, location = MatchAfterImmediately()),
        fieldAccess(
            opcode = Opcode.IGET_OBJECT,
            type = "Landroid/view/View;",
            location = MatchAfterImmediately()
        ),
        checkCast("Landroid/widget/TextView;", location = MatchAfterImmediately()),
        methodCall(
            smali = "Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V",
            location = MatchAfterWithin(5)
        ),
        methodCall(
            opcode = Opcode.INVOKE_STATIC,
            returnType = "I",
            location = MatchAfterWithin(7),
        ),
        resourceLiteral(ResourceType.ATTR, "ytTextPrimary"),
    )
)

val contextualMenuItemTextViewField = findFieldDirect {
    ContextualMenuItemBuilderFingerprint.instructionMatches[2].instruction.fieldRef!!
}

val contextualMenuItemTextFingerprint = findMethodDirect {
    ContextualMenuItemBuilderFingerprint.instructionMatches[0].instruction.methodRef!!
}

internal object ContextualMenuItemBuilderOnClickFingerprint : Fingerprint(
    classFingerprint = ContextualMenuItemBuilderFingerprint,
    name = "onClick",
    parameters = listOf("Landroid/view/View;"),
    filters = listOf(
        // NexAlloy: R8 may retain the protobuf base type instead of erasing it to Object.
        fieldAccess(
            opcode = Opcode.IGET_OBJECT,
            definingClass = "this"
        ),
        opcode(Opcode.CHECK_CAST, location = MatchAfterImmediately()),
        opcode(Opcode.INVOKE_STATIC, location = MatchAfterImmediately()),
        opcode(Opcode.MOVE_RESULT_OBJECT, location = MatchAfterImmediately())
    )
)

val contextualMenuItemMessageField = findFieldDirect {
    ContextualMenuItemBuilderOnClickFingerprint.instructionMatches.first().instruction.fieldRef!!
}

/**
 * 21.23+
 *
 * Sets the visibility of the button next to the timestamp, which shows the chapter title,
 * or 'In this video' for videos without chapters.
 */
@RequireAppVersion(minVersion = "21.23.000")
internal object TimeBarEntryPointVisibilityFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf("Z"),
    filters = listOf(
        methodCall(smali = "Landroid/text/TextUtils;->isEmpty(Ljava/lang/CharSequence;)Z"),
        methodCall( // If the chapter title is shown.
            definingClass = "this",
            returnType = "Z",
            parameters = listOf("Z")
        ),
        opcode(Opcode.MOVE_RESULT, location = MatchAfterImmediately()),
        fieldAccess( // The button.
            opcode = Opcode.IGET_OBJECT,
            definingClass = "this",
            location = MatchAfterImmediately()
        ),
        methodCall( // Sets the visibility of the button.
            opcode = Opcode.INVOKE_VIRTUAL,
            returnType = "V",
            parameters = listOf("Z", "Z"),
            location = MatchAfterWithin(6)
        ),
        opcode(Opcode.RETURN_VOID, location = MatchAfterImmediately())
    )
)

/**
 * 21.22 and lower. Legacy version of [TimeBarEntryPointVisibilityFingerprint].
 *
 * The button next to the timestamp is always shown, and the chapter title and 'In this video'
 * inside it are shown separately. Sets the visibility of the chapter title.
 */
@RequireAppVersion(maxVersion = "21.23.000")
internal object TimeBarChapterTitleVisibilityLegacyFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf("Z"),
    filters = listOf(
        methodCall(smali = "Landroid/text/TextUtils;->isEmpty(Ljava/lang/CharSequence;)Z"),
        methodCall(smali = "Landroid/widget/TextView;->setContentDescription(Ljava/lang/CharSequence;)V"),
        fieldAccess( // The chapter title.
            opcode = Opcode.IGET_OBJECT,
            definingClass = "this",
            location = MatchAfterWithin(3)
        ),
        methodCall( // Sets the visibility of the chapter title.
            opcode = Opcode.INVOKE_VIRTUAL,
            returnType = "V",
            parameters = listOf("Z", "Z"),
            location = MatchAfterImmediately()
        ),
        opcode(Opcode.RETURN_VOID, location = MatchAfterImmediately())
    )
)

/**
 * 21.22 and lower. Legacy version of [TimeBarEntryPointVisibilityFingerprint].
 *
 * Sets the text and the visibility of 'In this video'.
 *
 * @param timeBarType Class of [TimeBarChapterTitleVisibilityLegacyFingerprint].
 */
internal fun getTimeBarTimelineTitleVisibilityLegacyFingerprint(timeBarType: String) = Fingerprint(
    name = "accept",
    returnType = "V",
    parameters = listOf("Ljava/lang/Object;"),
    filters = listOf(
        methodCall(smali = "Landroid/widget/TextView;->setContentDescription(Ljava/lang/CharSequence;)V"),
        fieldAccess(
            opcode = Opcode.IGET_BOOLEAN,
            definingClass = timeBarType
        ),
        methodCall( // Sets the visibility of 'In this video'.
            opcode = Opcode.INVOKE_VIRTUAL,
            returnType = "V",
            parameters = listOf("Z", "Z")
        )
    )
)

/**
 * Creates the text of an element, such as the subtitle of a feed video.
 *
 * Without the first string, this also matches a similar method of the experimental
 * multiplatform text, which does not create the feed video subtitles.
 */
internal object HideViewCountFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = "Ljava/lang/CharSequence;",
    filters = listOf(
        string("Font fetching future task failed."), // Unique string in only one method.
        string("Has attachmentRuns but drawableRequester is missing."),
        methodCall(smali = "Landroid/util/TypedValue;->applyDimension(IFLandroid/util/DisplayMetrics;)F"),
        // NexAlloy: identify the truncation span among other calls to the same span setter.
        opcode(Opcode.NEW_INSTANCE, MatchAfterWithin(2)),
        methodCall( // Sets the span of the returned string.
            opcode = Opcode.INVOKE_STATIC,
            parameters = listOf("Landroid/text/SpannableString;", "Ljava/lang/Object;", "I", "Z", "I"),
            returnType = "V",
            location = MatchAfterWithin(10)
        )
    )
)

internal val feedSubtitleTruncationSpan = findClassDirect {
    HideViewCountFingerprint.instructionMatches[3].instruction.classRef!!
}

internal val feedSubtitleSetSpan = findMethodDirect {
    HideViewCountFingerprint.instructionMatches.last().instruction.methodRef!!
}

/**
 * Binds a video of a list of native views. Its text is the upload time and the view count
 * of the video, such as "2 years ago - 1M" with a dot, and either can be missing.
 */
internal object CompactVideoViewCountFingerprint : Fingerprint(
    returnType = "V",
    filters = listOf(
        string("fixed_width"),
        methodCall(smali = "Landroid/text/TextUtils;->isEmpty(Ljava/lang/CharSequence;)Z"),
        string(" \u00b7 ", location = MatchAfterWithin(5)),
        // NexAlloy: upload time, then either of two view count fields of the renderer.
        methodCall(returnType = "Landroid/text/Spanned;"),
        fieldAccess(opcode = Opcode.IGET_OBJECT),
        methodCall(returnType = "Landroid/text/Spanned;"),
        fieldAccess(opcode = Opcode.IGET_OBJECT),
        methodCall(returnType = "Landroid/text/Spanned;"),
        // Checks if the video has a view count.
        methodCall(smali = "Landroid/text/TextUtils;->isEmpty(Ljava/lang/CharSequence;)Z")
    )
)

internal val compactVideoViewCountFields = findFieldListDirect {
    CompactVideoViewCountFingerprint.instructionMatches.mapNotNull { it.instruction.fieldRef }
}

internal val compactVideoText = findMethodDirect {
    CompactVideoViewCountFingerprint.instructionMatches[5].instruction.methodRef!!
}

/**
 * Binds a video of the watch history. It is the same row of [CompactVideoViewCountFingerprint] with another
 * renderer, and the text is only created if the video has a view count.
 */
internal object HistoryVideoViewCountFingerprint : Fingerprint(
    returnType = "V",
    filters = listOf(
        // NexAlloy: the view count can be displayed on its own or as part of the concatenation.
        methodCall(smali = "Landroid/text/TextUtils;->isEmpty(Ljava/lang/CharSequence;)Z"),
        fieldAccess(opcode = Opcode.IGET_OBJECT),
        methodCall(returnType = "Landroid/text/Spanned;"),
        methodCall(smali = "Landroid/text/TextUtils;->isEmpty(Ljava/lang/CharSequence;)Z"),
        // Checks if the video has an upload time.
        methodCall(smali = "Landroid/text/TextUtils;->isEmpty(Ljava/lang/CharSequence;)Z"),
        string(" \u00b7 ", location = MatchAfterWithin(6)),
        opcode(Opcode.APUT_OBJECT, MatchAfterImmediately()),
        // Adds the view count to the texts.
        opcode(Opcode.APUT_OBJECT, MatchAfterImmediately()),
        methodCall(
            smali = "Landroid/text/TextUtils;->concat([Ljava/lang/CharSequence;)Ljava/lang/CharSequence;",
            location = MatchAfterImmediately()
        ),
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            parameters = listOf("Ljava/lang/CharSequence;", "Ljava/lang/CharSequence;", "Z"),
            returnType = "V",
            location = MatchAfterWithin(8)
        )
    )
)

internal val historyVideoViewCountField = findFieldDirect {
    HistoryVideoViewCountFingerprint.instructionMatches[1].instruction.fieldRef!!
}

internal val historyVideoText = findMethodDirect {
    HistoryVideoViewCountFingerprint.instructionMatches[2].instruction.methodRef!!
}

internal val historyVideoSetText = findMethodDirect {
    HistoryVideoViewCountFingerprint.instructionMatches.last().instruction.methodRef!!
}

/**
 * Constructor of a row of the playlist panel of the player, also used by the mixes, which shows
 * the view count and the upload time of its video in a text view of its own, such as "1M - 2y ago" with a dot.
 */
internal object PlaylistPanelVideoInfoConstructorFingerprint : Fingerprint(
    name = "<init>",
    filters = listOf(
        resourceLiteral(ResourceType.ID, "video_info"),
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            name = "findViewById",
            location = MatchAfterWithin(3)
        ),
        checkCast("Landroid/widget/TextView;", location = MatchAfterWithin(2)),
        fieldAccess(
            opcode = Opcode.IPUT_OBJECT,
            definingClass = "this",
            type = "Landroid/widget/TextView;",
            location = MatchAfterImmediately()
        )
    )
)

internal val playlistPanelVideoInfoField = findFieldDirect {
    PlaylistPanelVideoInfoConstructorFingerprint.instructionMatches.last().instruction.fieldRef!!
}

/**
 * Sets the text of the view count and upload time of a row of the playlist panel.
 */
internal object PlaylistPanelVideoInfoSetTextFingerprint : Fingerprint(
    classFingerprint = PlaylistPanelVideoInfoConstructorFingerprint,
    filters = listOf(
        fieldAccess(
            opcode = Opcode.IGET_OBJECT,
            reference = { playlistPanelVideoInfoField() }
        ),
        methodCall(
            smali = "Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V",
            location = MatchAfterWithin(6)
        )
    )
)

/**
 * 20.51 and lower. 21.23+ shows the rows of a playlist as Litho elements,
 * whose metadata is changed by [HideViewCountFingerprint].
 *
 * Constructor of a row of a playlist, which shows the view count and the upload time
 * of its video in a text view of its own, such as "1M views • 2 years ago".
 */
@SkipTest
internal object PlaylistVideoViewCountConstructorFingerprint : Fingerprint(
    name = "<init>",
    filters = listOf(
        resourceLiteral(ResourceType.ID, "view_count_upload_info"),
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            name = "findViewById",
            location = MatchAfterWithin(3)
        ),
        checkCast("Landroid/widget/TextView;", location = MatchAfterWithin(2)),
        fieldAccess(
            opcode = Opcode.IPUT_OBJECT,
            definingClass = "this",
            type = "Landroid/widget/TextView;",
            location = MatchAfterImmediately()
        )
    )
)

@get:RequireAppVersion(maxVersion = "21.23.000")
internal val playlistVideoViewCountFields = findFieldListDirect {
    PlaylistVideoViewCountConstructorFingerprint.matchAll().map {
        it.instructionMatches.last().instruction.fieldRef!!
    }
}

/**
 * 20.51 and lower.
 *
 * Sets the text of the view count and upload time of a row of a playlist.
 *
 * @param viewCountField The text view of [PlaylistVideoViewCountConstructorFingerprint].
 */
private fun getPlaylistVideoViewCountSetTextFingerprint(viewCountField: FieldData) = Fingerprint(
    definingClass = viewCountField.declaredClass.descriptor,
    filters = listOf(
        fieldAccess(
            opcode = Opcode.IGET_OBJECT,
            reference = { viewCountField }
        ),
        methodCall( // Sets the text of the text view.
            opcode = Opcode.INVOKE_STATIC,
            parameters = listOf("Landroid/widget/TextView;", "Ljava/lang/CharSequence;"),
            returnType = "V",
            location = MatchAfterWithin(20)
        )
    )
)

@get:RequireAppVersion(maxVersion = "21.23.000")
internal val playlistVideoViewCountBinders = findMethodListDirect {
    playlistVideoViewCountFields().map { getPlaylistVideoViewCountSetTextFingerprint(it)() }
}

@get:RequireAppVersion(maxVersion = "21.23.000")
internal val playlistVideoSetText = findMethodDirect {
    playlistVideoViewCountFields().map {
        getPlaylistVideoViewCountSetTextFingerprint(it).instructionMatches.last().instruction.methodRef!!
    }.distinctBy { it.descriptor }.single()
}

/**
 * A row of an app bar menu.
 */
internal object ListMenuItemViewOnMeasureFingerprint : Fingerprint(
    definingClass = "Landroid/support/v7/view/menu/ListMenuItemView;",
    name = "onMeasure",
    returnType = "V",
    parameters = listOf("I", "I")
)

val tapAndHoldCanStartMethod = findMethodDirect {
    TapAndHoldSpeedFingerprint.instructionMatches[2].instruction.methodRef!!
}

val tapAndHoldRunnableOwnerField = findFieldDirect {
    val match = TapAndHoldSpeedFingerprint.match()
    val runnableType = match.method.declaredClass!!.descriptor
    match.method.instructions
        .take(match.instructionMatches[0].index)
        .last {
            it.opcode == Opcode.IGET_OBJECT.ordinal &&
                    it.fieldRef!!.declaredClass.descriptor == runnableType
        }.fieldRef!!
}

val tapAndHoldAlreadySpeedingUpField = findFieldDirect {
    TapAndHoldSpeedFingerprint.instructionMatches[4].instruction.fieldRef!!
}

internal object TapAndHoldEndFingerprint : Fingerprint(
    definingClass = {
        TapAndHoldSpeedFingerprint.instructionMatches[6].instruction.fieldRef!!.type.descriptor
    },
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf()
)

internal object ShowControlsOnRelatedPanelDragFingerprint : Fingerprint(
    classFingerprint = object : Fingerprint(
        returnType = "V",
        filters = listOf(
            resourceLiteral(ResourceType.ID, "scrim_overlay"),
            checkCast("Landroid/widget/ImageView;", location = MatchAfterWithin(10))
        )
    ) {},
    accessFlags = listOf(AccessFlags.PRIVATE, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("F"),
    filters = listOf(
        opcode(Opcode.IF_GEZ),
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            definingClass = "this",
            parameters = listOf(),
            returnType = "V"
        ),
        opcode(Opcode.RETURN_VOID, MatchAfterImmediately())
    )
)

internal object MenuItemListBuilderFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = "L",
    parameters = listOf("L", "Ljava/lang/Object;", "L", "L"),
    filters = listOf(
        methodCall(smali = "Ljava/util/List;->iterator()Ljava/util/Iterator;"),
        methodCall(smali = "Ljava/util/Iterator;->hasNext()Z"),
        methodCall(smali = "Ljava/util/Iterator;->next()Ljava/lang/Object;"),
        opcode(Opcode.MOVE_RESULT_OBJECT, location = MatchAfterImmediately()),
        opcode(Opcode.CHECK_CAST, location = MatchAfterImmediately()),
        methodCall(
            opcode = Opcode.INVOKE_STATIC,
            parameters = listOf("L", "Ljava/lang/Object;", "L", "L"),
            returnType = "L",
            location = MatchAfterImmediately()
        ),
        opcode(Opcode.MOVE_RESULT_OBJECT, location = MatchAfterImmediately()),
        methodCall(parameters = listOf("Ljava/lang/Iterable;"), location = MatchAfterImmediately())
    )
)

internal object ActionBarMenuBuilderFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = "V",
    filters = listOf(
        methodCall(smali = "Landroid/util/SparseArray;->size()I"),
        methodCall(smali = "Landroid/view/MenuInflater;->inflate(ILandroid/view/Menu;)V"),
        methodCall(smali = "Landroid/view/Menu;->add(IIILjava/lang/CharSequence;)Landroid/view/MenuItem;"),
        // Titles and toolbar button visibility are finalized after all menu items are added.
        methodCall(smali = "Landroid/view/Menu;->getItem(I)Landroid/view/MenuItem;"),
        opcode(Opcode.RETURN_VOID)
    )
)

/**
 * Item of the menu of a toolbar.
 */
internal object ToolbarMenuItemSetShowAsActionFingerprint : Fingerprint(
    name = "setShowAsAction",
    returnType = "V",
    parameters = listOf("I"),
    filters = listOf(
        string("SHOW_AS_ACTION_ALWAYS, SHOW_AS_ACTION_IF_ROOM, and SHOW_AS_ACTION_NEVER are mutually exclusive."),
        fieldAccess(opcode = Opcode.IPUT, definingClass = "this", type = "I")
    )
)

internal val toolbarShowAsActionField = findFieldDirect {
    ToolbarMenuItemSetShowAsActionFingerprint.instructionMatches.last().instruction.fieldRef!!
}

internal object MetadataHighlightsColumnMeasureFingerprint : Fingerprint(
    definingClass = "Lcom/google/android/apps/youtube/app/player/overlay/fullscreenengagement/layout/MetadataHighlightsColumnLinearLayout;",
    name = "onMeasure",
    returnType = "V",
    parameters = listOf("I", "I")
)

/**
 * Replaces the placeholder of a conditional menu item, such as the download item, with the items
 * it resolves to, once they are loaded in the background.
 */
internal object ConditionalMenuItemResolvedFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf("Ljava/lang/Object;"),
    filters = listOf(
        methodCall(smali = "Lj$/util/Collection$-EL;->stream(Ljava/util/Collection;)Lj$/util/stream/Stream;"),
        methodCall(definingClass = "Lj$/util/stream/Stream;", name = "filter", location = MatchAfterWithin(15)),
        methodCall(definingClass = "Lj$/util/stream/Stream;", name = "collect", location = MatchAfterWithin(15)),
        methodCall(name = "remove", parameters = listOf("I"), returnType = "Ljava/lang/Object;"),
        methodCall(
            name = "addAll",
            parameters = listOf("I", "Ljava/util/Collection;"),
            location = MatchAfterImmediately()
        )
    )
)

val menuItemsCollectorMethod = findMethodDirect {
    MenuItemListBuilderFingerprint.instructionMatches.last().instruction.methodRef!!
}

val actionBarMenuAddMethods = findMethodListDirect {
    fun implementsMenu(type: ClassData): Boolean =
        type.descriptor == "Landroid/view/Menu;" || type.interfaces.any(::implementsMenu) ||
                type.superClass?.let(::implementsMenu) == true
    Fingerprint(
        name = "add",
        parameters = listOf("I", "I", "I", "Ljava/lang/CharSequence;"),
        returnType = "Landroid/view/MenuItem;"
    ).matchAll().map { it.method }.filter {
        !Modifier.isAbstract(it.modifiers) && implementsMenu(it.declaredClass!!)
    }.also { check(it.isNotEmpty()) }
}

@get:RequireAppVersion(minVersion = "21.23.000")
internal val timeBarIsChapterMethod = findMethodDirect {
    TimeBarEntryPointVisibilityFingerprint.instructionMatches[1].instruction.methodRef!!
}
@get:RequireAppVersion(minVersion = "21.23.000")
internal val timeBarSetVisibleMethod = findMethodDirect {
    TimeBarEntryPointVisibilityFingerprint.instructionMatches[4].instruction.methodRef!!
}
@get:RequireAppVersion(maxVersion = "21.23.000")
internal val timeBarChapterSetVisibleMethod = findMethodDirect {
    TimeBarChapterTitleVisibilityLegacyFingerprint.instructionMatches[3].instruction.methodRef!!
}
@get:RequireAppVersion(maxVersion = "21.23.000")
internal val timeBarTimelineSetVisibleMethod = findMethodDirect {
    timeBarTimelineVisibilityMatch().instructionMatches.last().instruction.methodRef!!
}
@get:RequireAppVersion(maxVersion = "21.23.000")
internal val timeBarTimelineVisibilityMethod = findMethodDirect {
    timeBarTimelineVisibilityMatch().method
}

context(_: DexKitBridge)
private fun timeBarTimelineVisibilityMatch() =
    getTimeBarTimelineTitleVisibilityLegacyFingerprint(TimeBarChapterTitleVisibilityLegacyFingerprint().declaredClass!!.descriptor)
        .matchAll().single()

/**
 * Enum of the timeline marker types, such as chapters.
 */
internal object TimelineMarkerTypeFingerprint : Fingerprint(
    name = "<clinit>",
    strings = listOf("AD_MARKER", "LIVE_AD_MARKER", "HEATMAP_MARKER")
)

/**
 * Adds a list of timeline markers of a type with a key, such as the Base64 entity key
 * of the auto-generated chapters.
 */
internal object AddTimelineMarkersFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("Ljava/lang/String;", "L", "L"),
    filters = listOf(
        methodCall(smali = "Ljava/util/Map;->containsKey(Ljava/lang/Object;)Z"),
        methodCall(smali = "Lj$/util/DesugarCollections;->synchronizedMap(Ljava/util/Map;)Ljava/util/Map;"),
        fieldAccess(
            opcode = Opcode.SGET_OBJECT,
            definingClass = { TimelineMarkerTypeFingerprint().declaredClass!!.descriptor },
            type = { TimelineMarkerTypeFingerprint().declaredClass!!.descriptor }
        )
    )
)

/**
 * Binds a chip cloud renderer shown as an item of a list, such as the filter bar
 * at the top of the search results (server A/B test).
 * The last two matches add the chip cloud to the container of the item.
 */
internal object ChipCloudPresenterBindFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf("L", "Ljava/lang/Object;"),
    filters = listOf(
        fieldAccess(opcode = Opcode.IGET_OBJECT, definingClass = "this", type = "Landroid/widget/FrameLayout;"),
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            definingClass = "Landroid/widget/FrameLayout;",
            name = "removeAllViews",
            location = MatchAfterWithin(2)
        ),
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            definingClass = "Landroid/widget/HorizontalScrollView;",
            name = "removeAllViews",
            location = MatchAfterWithin(3)
        ),
        string("chipCloudController"),
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            definingClass = "Landroid/widget/FrameLayout;",
            name = "addView",
            parameters = listOf("Landroid/view/View;")
        ),
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            definingClass = "Landroid/widget/FrameLayout;",
            name = "addView",
            parameters = listOf("Landroid/view/View;")
        )
    )
)

internal val chipCloudPresenterContainerField = findFieldDirect {
    ChipCloudPresenterBindFingerprint.instructionMatches.first().instruction.fieldRef!!
}

/**
 * Builds the layouts of Litho texts.
 */
internal object LithoTextLayoutFingerprint : Fingerprint(
    returnType = "Landroid/text/Layout;",
    parameters = listOf(),
    filters = listOf(
        methodCall(definingClass = $$"Landroid/text/StaticLayout$Builder;", name = "obtain"),
        methodCall(definingClass = $$"Landroid/text/StaticLayout$Builder;", name = "setMaxLines"),
        methodCall(definingClass = $$"Landroid/text/StaticLayout$Builder;", name = "build")
    ),
    strings = listOf(
        "TextLayoutBuilder",
        "Hit bug #35412, retrying with Spannables removed"
    )
)

/**
 * Matches the RenderNext paragraph implementations. Each chooses between a single-line
 * BoringLayout and a StaticLayout. Only one implementation is present in 21.23.
 */
@SkipTest
internal object RenderNextParagraphLayoutFingerprint : Fingerprint(
    isStatic = true,
    returnType = "Landroid/text/Layout;",
    parameters = listOf(
        "Ljava/lang/CharSequence;",
        "Landroid/text/TextPaint;",
        "I",
        $$"Landroid/text/Layout$Alignment;",
        "Landroid/text/TextDirectionHeuristic;",
        "Z",
        "Z",
        $$"Landroid/text/TextUtils$TruncateAt;",
        "I",
        "Z",
        "L",
        "L",
        "Ljava/lang/Integer;"
    ),
    filters = listOf(
        methodCall(definingClass = $$"Landroid/text/StaticLayout$Builder;", name = "obtain"),
        methodCall(definingClass = $$"Landroid/text/StaticLayout$Builder;", name = "setMaxLines"),
        methodCall(definingClass = $$"Landroid/text/StaticLayout$Builder;", name = "build")
    )
)

@get:RequireAppVersion(minVersion = "21.13.000")
internal val renderNextParagraphLayouts = findMethodListDirect {
    RenderNextParagraphLayoutFingerprint.matchAll().map { it.method }
}

private object AccountListParentFingerprint : Fingerprint(
    filters = listOf(
        resourceLiteral(ResourceType.LAYOUT, "compact_list_item")
    )
)

internal object AccountListFingerprint : Fingerprint(
    classFingerprint = AccountListParentFingerprint,
    accessFlags = listOf(AccessFlags.PROTECTED, AccessFlags.FINAL, AccessFlags.SYNTHETIC),
    returnType = "V",
    filters = listOf(
        resourceLiteral(ResourceType.ATTR, "ytCallToAction"),
        methodCall(opcode = Opcode.INVOKE_VIRTUAL, name = "setText")
    )
)

private object AccountMenuParentFingerprint : Fingerprint(
    filters = listOf(
        resourceLiteral(ResourceType.LAYOUT, "account_compact_link"),
        opcode(Opcode.CONST_4, location = MatchAfterWithin(5)),
        opcode(Opcode.INVOKE_VIRTUAL, location = MatchAfterWithin(5)),
        opcode(Opcode.MOVE_RESULT_OBJECT, location = MatchAfterImmediately())
    )
)

internal object AccountMenuFingerprint : Fingerprint(
    classFingerprint = AccountMenuParentFingerprint,
    returnType = "V",
    filters = opcodesToFilters(
        Opcode.INVOKE_STATIC,
        Opcode.MOVE_RESULT_OBJECT,
        Opcode.INVOKE_STATIC,
        Opcode.IGET,
        Opcode.AND_INT_LIT16
    )
)

private object AccountMenuLegacyParentFingerprint : Fingerprint(
    filters = listOf(
        resourceLiteral(ResourceType.LAYOUT, "compact_link"),
        opcode(Opcode.CONST_4, location = MatchAfterWithin(5)),
        opcode(Opcode.INVOKE_VIRTUAL, location = MatchAfterWithin(5)),
        opcode(Opcode.MOVE_RESULT_OBJECT, location = MatchAfterImmediately())
    )
)

internal object AccountMenuLegacyFingerprint : Fingerprint(
    classFingerprint = AccountMenuLegacyParentFingerprint,
    returnType = "V",
    filters = opcodesToFilters(
        Opcode.INVOKE_STATIC,
        Opcode.MOVE_RESULT_OBJECT,
        Opcode.INVOKE_STATIC,
        Opcode.IGET,
        Opcode.AND_INT_LIT16
    )
)


internal val accountTopSetText = findMethodDirect {
    AccountListFingerprint.instructionMatches.last().instruction.methodRef!!
}

internal val accountBottomSetText = findMethodDirect {
    AccountMenuFingerprint.instructionMatches[2].instruction.methodRef!!
}

internal val accountBottomSetTextLegacy = findMethodDirect {
    AccountMenuLegacyFingerprint.instructionMatches[2].instruction.methodRef!!
}
