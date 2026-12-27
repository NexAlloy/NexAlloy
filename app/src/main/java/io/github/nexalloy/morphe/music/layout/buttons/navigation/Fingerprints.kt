/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/5254
 *
 * Original hard forked code:
 * https://github.com/ReVanced/revanced-patches/commit/724e6d61b2ecd868c1a9a37d465a688e83a74799
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to Morphe contributions.
 */

package io.github.nexalloy.morphe.music.layout.buttons.navigation

import io.github.nexalloy.RequireAppVersion
import io.github.nexalloy.SkipTest
import io.github.nexalloy.morphe.AccessFlags
import io.github.nexalloy.morphe.Fingerprint
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterImmediately
import io.github.nexalloy.morphe.InstructionLocation.MatchAfterWithin
import io.github.nexalloy.morphe.InstructionLocation.MatchBeforeWithin
import io.github.nexalloy.morphe.InstructionLocation.MatchFirst
import io.github.nexalloy.morphe.Opcode
import io.github.nexalloy.morphe.ResourceType
import io.github.nexalloy.morphe.anyInstruction
import io.github.nexalloy.morphe.checkCast
import io.github.nexalloy.morphe.fieldAccess
import io.github.nexalloy.morphe.findFieldDirect
import io.github.nexalloy.morphe.findMethodDirect
import io.github.nexalloy.morphe.findMethodListDirect
import io.github.nexalloy.morphe.methodCall
import io.github.nexalloy.morphe.newInstance
import io.github.nexalloy.morphe.opcode
import io.github.nexalloy.morphe.resourceLiteral
import io.github.nexalloy.morphe.string

internal object TabLayoutTextFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("L"),
    filters = listOf(
        anyInstruction(
            string("FEmusic_search"), // 8.49 and lower.
            string("FEsearch"), // 8.50+
            newInstance("Ljava/util/ArrayList;") // 9.21+
        ),

        // Hide navigation label.
        resourceLiteral(ResourceType.ID, "text1"),
        methodCall(
            smali = "Landroid/view/View;->findViewById(I)Landroid/view/View;",
            location = MatchAfterWithin(5)
        ),
        checkCast(
            type = "Landroid/widget/TextView;",
            location = MatchAfterWithin(5)
        ),

        // Set navigation enum.
        anyInstruction(
            opcode(Opcode.SGET_OBJECT),
            opcode(Opcode.IGET_OBJECT)
        ),
        fieldAccess(
            opcode = Opcode.IGET,
            type = "I",
            location = MatchAfterWithin(5)
        ),
        methodCall(
            opcode = Opcode.INVOKE_STATIC,
            returnType = "L",
            parameters = listOf("I"),
            location = MatchAfterWithin(5)
        ),
        opcode(Opcode.MOVE_RESULT_OBJECT, location = MatchAfterImmediately()),

        // Hide navigation buttons.
        // NexAlloy: obtain the attached tab view through the addTab argument.
        methodCall(
            definingClass = "Lcom/google/android/material/tabs/TabLayout;",
            returnType = "V",
            parameters = listOf("L", "I", "Z")
        ),
        fieldAccess(opcode = Opcode.IGET_OBJECT),
        methodCall(name = "getVisibility", location = MatchAfterWithin(2))
    )
)

internal val navigationEnumMethod = findMethodDirect {
    TabLayoutTextFingerprint.instructionMatches[6].instruction.methodRef!!
}

internal val navigationAddTabMethod = findMethodDirect {
    TabLayoutTextFingerprint.instructionMatches[8].instruction.methodRef!!
}

internal val navigationTabViewField = findFieldDirect {
    TabLayoutTextFingerprint.instructionMatches[9].instruction.fieldRef!!
}

/**
 * Matches the method that creates the navigation buttons, at the field put of the list of
 * the navigation button protos, which the buttons are then created from.
 */
internal object NavigationButtonsListFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf("Ljava/lang/Object;"),
    filters = listOf(
        newInstance("Ljava/util/ArrayList;"),
        // NexAlloy supplies the sorted list while the renderer reads the model.
        fieldAccess(opcode = Opcode.IGET_OBJECT, location = MatchBeforeWithin(2)),
        fieldAccess(
            opcode = Opcode.IPUT_OBJECT,
            type = "Ljava/util/List;",
            location = MatchAfterWithin(8),
        ),
        resourceLiteral(ResourceType.LAYOUT, "image_with_text_tab"),
    ),
)

internal val navigationButtonModelListField = findFieldDirect {
    NavigationButtonsListFingerprint.instructionMatches[1].instruction.fieldRef!!
}

// The object the list is stored in. Since 9.50 it is also the button factory.
internal val navigationButtonOwnerField = findFieldDirect {
    val owner = NavigationButtonsListFingerprint.instructionMatches[2].instruction.fieldRef!!.declaredClass
    NavigationButtonsListFingerprint().declaredClass!!.fields.single {
        it.type.descriptor == owner.descriptor
    }
}

/**
 * Matches the method that makes the navigation buttons shown before the guide response is loaded.
 * The last filter is the call of the factory of the navigation button protos,
 * which takes the browse id, the label and the icon type.
 * The factory is static before 9.50, and a private instance method since 9.50.
 */
internal object DefaultNavigationButtonsFingerprint : Fingerprint(
    filters = listOf(
        resourceLiteral(ResourceType.STRING, "pivot_home"),
        string("FEmusic_home"),
        methodCall(
            opcodes = listOf(Opcode.INVOKE_STATIC, Opcode.INVOKE_DIRECT),
            parameters = listOf("Ljava/lang/String;", "Ljava/lang/String;", "L"),
            location = MatchAfterWithin(5),
        ),
    ),
)

internal val navigationButtonFactory = findMethodDirect {
    DefaultNavigationButtonsFingerprint.instructionMatches.last().instruction.methodRef!!
}

internal object MediaRouteButtonFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PRIVATE, AccessFlags.FINAL),
    returnType = "Z",
    strings = listOf("MediaRouteButton")
)

internal val mediaRouteButtonSetVisibility = findMethodDirect {
    MediaRouteButtonFingerprint().declaredClass!!.methods.single { it.name == "setVisibility" }
}

@RequireAppVersion(maxVersion = "9.49.99")
internal object PlayerOverlayChipFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "L",
    filters = listOf(
        resourceLiteral(ResourceType.ID, "player_overlay_chip")
    )
)

internal object HistoryMenuItemFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("Landroid/view/Menu;"),
    filters = listOf(
        // Another method first looks up other menu items.
        resourceLiteral(ResourceType.ID, "history_menu_item", location = MatchFirst()),
        methodCall(smali = "Landroid/view/MenuItem;->setVisible(Z)Landroid/view/MenuItem;"),
        opcode(Opcode.RETURN_VOID, MatchAfterImmediately()),
    )
)

internal object HistoryMenuItemOfflineTabFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("Landroid/view/Menu;"),
    filters = listOf(
        resourceLiteral(ResourceType.ID, "offline_settings_menu_item"),
        resourceLiteral(ResourceType.ID, "history_menu_item"),
        methodCall(smali = "Landroid/view/MenuItem;->setVisible(Z)Landroid/view/MenuItem;"),
    )
)

internal object SearchActionViewFingerprint : Fingerprint(
    definingClass = "Lcom/google/android/apps/youtube/music/search/SearchActionProvider;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Landroid/view/View;",
    parameters = listOf(),
    filters = listOf(
        resourceLiteral(ResourceType.LAYOUT, "search_button")
    )
)

/**
 * Matches the search toolbar view constructor in newer app targets,
 * and the search fragments that build the toolbar in older app targets.
 */
@SkipTest
internal object SearchVoiceButtonsFingerprint : Fingerprint(
    filters = listOf(
        resourceLiteral(ResourceType.ID, "voice_search"),
        opcode(Opcode.MOVE_RESULT_OBJECT, location = MatchAfterWithin(3)),
        resourceLiteral(ResourceType.ID, "sound_search"),
        opcode(Opcode.MOVE_RESULT_OBJECT, location = MatchAfterWithin(3))
    )
)

internal val searchVoiceButtonMethods = findMethodListDirect {
    SearchVoiceButtonsFingerprint.matchAll().map { it.method }
}

/**
 * Matches the constructor of the player page presenter, which finds the Ask Music buttons
 * of the player and of the miniplayer. 9.38+
 */
@RequireAppVersion(minVersion = "9.38.00")
internal object PlayerAskMusicButtonFingerprint : Fingerprint(
    name = "<init>",
    returnType = "V",
    filters = listOf(
        resourceLiteral(ResourceType.ID, "ask_music_global_entry_button")
    )
)

/**
 * Matches the method that shows the Ask Music buttons for a button renderer,
 * or hides the buttons and the space next to them if there is no renderer.
 */
@RequireAppVersion(minVersion = "9.38.00")
internal object PlayerAskMusicButtonBindFingerprint : Fingerprint(
    classFingerprint = PlayerAskMusicButtonFingerprint,
    returnType = "V",
    parameters = listOf("L"),
    filters = listOf(
        methodCall(smali = "Landroid/widget/Space;->setVisibility(I)V")
    )
)

/**
 * Matches the method that binds the Ask Music button renderer to the buttons of the player.
 * The first filter is the call that gets the renderer, which the fullscreen player uses too.
 */
@RequireAppVersion(minVersion = "9.38.00")
internal object PlayerAskMusicButtonRendererFingerprint : Fingerprint(
    filters = listOf(
        methodCall(
            returnType = { PlayerAskMusicButtonBindFingerprint().paramTypes.first().descriptor },
            opcode = Opcode.INVOKE_STATIC
        ),
        opcode(Opcode.MOVE_RESULT_OBJECT, MatchAfterImmediately()),
        methodCall(
            reference = { PlayerAskMusicButtonBindFingerprint() },
            location = MatchAfterWithin(5)
        )
    )
)

@get:RequireAppVersion(minVersion = "9.38.00")
internal val playerAskMusicButtonRendererMethod = findMethodDirect {
    PlayerAskMusicButtonRendererFingerprint.instructionMatches.first().instruction.methodRef!!
}

internal object TopBarMenuItemImageViewFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Landroid/view/View;",
    parameters = listOf(),
    filters = listOf(
        resourceLiteral(ResourceType.ID, "top_bar_menu_item_image_view"),
        opcode(Opcode.MOVE_RESULT_OBJECT),
        fieldAccess(
            opcode = Opcode.IGET_OBJECT,
            definingClass = "this",
            type = "Lj$/util/Optional;"
        )
    )
)

internal val topBarNotificationCountKey = findFieldDirect {
    TopBarMenuItemImageViewFingerprint.instructionMatches.last().instruction.fieldRef!!
}

// Ask Music and Samples buttons are told apart by the icon of the button renderer,
// the constructor parameter right before the notification count key.
internal val topBarButtonRenderer = findFieldDirect {
    val key = topBarNotificationCountKey()
    val owner = key.declaredClass
    val parameters = owner.methods.single { it.isConstructor }.paramTypes
    val optionalIndex = parameters.indexOfFirst { it.descriptor == key.type.descriptor }
    check(optionalIndex > 0) { "Unknown parameters of the top bar button" }
    val rendererType = parameters[optionalIndex - 1].descriptor
    owner.fields.single { it.type.descriptor == rendererType }
}

private object MusicActivityPeerFingerprint : Fingerprint(
    name = "<clinit>",
    filters = listOf(
        string("com/google/android/apps/youtube/music/activities/MusicActivityPeer")
    )
)

/**
 * Enables the back callback of the app if there is a page to go back to. Otherwise back closes the app.
 */
internal object UpdateBackCallbackFingerprint : Fingerprint(
    classFingerprint = MusicActivityPeerFingerprint,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf(),
    filters = listOf(
        methodCall(opcode = Opcode.INVOKE_VIRTUAL, parameters = listOf(), returnType = "Z"),
        fieldAccess(opcode = Opcode.IGET_OBJECT, definingClass = "this"),
        methodCall(
            opcode = Opcode.INVOKE_VIRTUAL,
            parameters = listOf("Z"),
            returnType = "V",
            location = MatchAfterImmediately()
        ),
        opcode(Opcode.RETURN_VOID, location = MatchAfterImmediately())
    )
)

/**
 * The back callback of the app, which opens the previous page and then updates itself.
 */
internal object BackCallbackFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf(),
    filters = listOf(
        methodCall(reference = { UpdateBackCallbackFingerprint() })
    ),
    superclass = {
        UpdateBackCallbackFingerprint.instructionMatches[2].instruction.methodRef!!.declaredClass!!.descriptor
    }
)

/**
 * Checks if a page is part of the library, and if it always opens in the Library tab, such as the Downloads page.
 * The other pages of the library do so only if the Library tab is open. 9.30+
 */
@RequireAppVersion(minVersion = "9.30.00")
internal object LibraryTabPageFingerprint : Fingerprint(
    returnType = "Z",
    parameters = listOf("Ljava/lang/String;"),
    filters = listOf(
        methodCall(name = "contains", parameters = listOf("Ljava/lang/Object;"), returnType = "Z"),
        opcode(Opcode.MOVE_RESULT, location = MatchAfterImmediately()),
        methodCall(name = "contains", parameters = listOf("Ljava/lang/Object;"), returnType = "Z"),
        string("FEmusic_library_landing")
    )
)

/**
 * Opens a page. Checks if the page is part of the library to find its tab, and again to find the navigation
 * button to select. All pages of the library open in the Library tab. Before 9.30
 */
@RequireAppVersion(maxVersion = "9.29.99")
internal object LibraryTabPageLegacyFingerprint : Fingerprint(
    returnType = "V",
    filters = listOf(
        string("FEmusic_moods_and_genres_category"),
        methodCall(name = "contains", parameters = listOf("Ljava/lang/Object;"), returnType = "Z"),
        opcode(Opcode.MOVE_RESULT, location = MatchAfterImmediately()),
        string("FEmusic_immersive_preview"),
        methodCall(name = "contains", parameters = listOf("Ljava/lang/Object;"), returnType = "Z"),
        opcode(Opcode.MOVE_RESULT, location = MatchAfterImmediately())
    )
)

@get:RequireAppVersion(maxVersion = "9.29.99")
internal val legacyLibraryPages = findFieldDirect {
    val match = LibraryTabPageLegacyFingerprint.match()
    listOf(1, 4).map { index ->
        val load = match.method.instructions[match.instructionMatches[index].index - 1]
        check(load.opcode == Opcode.SGET_OBJECT.opCode)
        load.fieldRef!!
    }.distinctBy { it.descriptor }.single()
}

/**
 * Opens a page. Opens the library if the page is the old liked page.
 */
internal object OpenPageFingerprint : Fingerprint(
    returnType = "V",
    filters = listOf(
        string("FEmusic_liked"),
        methodCall(smali = "Ljava/lang/String;->equals(Ljava/lang/Object;)Z"),
        opcode(Opcode.MOVE_RESULT, location = MatchAfterImmediately()),
        string("avatar_menu_activate_switch_account"),
        string("FEmusic_moods_and_genres_category")
    )
)

/**
 * Opens the tab of a tapped navigation button. If the tab is open it scrolls to the top, if it was open before
 * its last page is shown again, and otherwise the page of the button is opened.
 */
internal object OpenTabFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("Ljava/lang/String;", "L"),
    filters = listOf(
        // If the tab is open.
        methodCall(smali = "Ljava/lang/String;->equals(Ljava/lang/Object;)Z"),
        opcode(Opcode.MOVE_RESULT, location = MatchAfterImmediately()),
        // The last page of the tab.
        fieldAccess(opcode = Opcode.IPUT_OBJECT, definingClass = "this", type = "Ljava/lang/String;"),
        methodCall(opcode = Opcode.INVOKE_VIRTUAL, parameters = listOf("Ljava/lang/String;"), returnType = "L"),
        opcode(Opcode.MOVE_RESULT_OBJECT, location = MatchAfterImmediately()),
        // The tab has no last page, and the page of the button is opened.
        string("FEmusic_search"),
        string("hide_search_back_action")
    )
)

internal val activeTabId = findFieldDirect {
    OpenTabFingerprint.instructionMatches[2].instruction.fieldRef!!
}

internal val findTabPage = findMethodDirect {
    OpenTabFingerprint.instructionMatches[3].instruction.methodRef!!
}

/**
 * Sets the icon of every navigation button, the filled icon for the selected one. The app shows which button
 * is selected only with its icon, and the tab layout selects a tab only when it is tapped,
 * so no tab is selected after the app starts.
 */
internal object NavigationButtonIconsFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf("Ljava/lang/String;"),
    filters = listOf(
        methodCall(smali = "Ljava/lang/String;->equals(Ljava/lang/Object;)Z"),
        opcode(Opcode.MOVE_RESULT, location = MatchAfterImmediately()),
        resourceLiteral(ResourceType.ID, "icon"),
        methodCall(
            smali = "Landroid/view/View;->findViewById(I)Landroid/view/View;",
            location = MatchAfterWithin(5)
        ),
        checkCast("Landroid/widget/ImageView;", location = MatchAfterWithin(5)),
        methodCall(smali = "Ljava/util/EnumMap;->containsKey(Ljava/lang/Object;)Z"),
        methodCall(smali = "Landroid/widget/ImageView;->setImageResource(I)V")
    )
)

internal val setBackCallbackEnabled = findMethodDirect {
    UpdateBackCallbackFingerprint.instructionMatches[2].instruction.methodRef!!
}
