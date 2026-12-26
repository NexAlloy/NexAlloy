package io.github.nexalloy.morphe.youtube.misc.litho.filter

import app.morphe.extension.shared.patches.components.LithoFilterPatch
import io.github.nexalloy.morphe.shared.misc.litho.context.conversionContextPatch
import io.github.nexalloy.morphe.shared.misc.litho.filter.ElementItemConstructorFingerprint
import io.github.nexalloy.morphe.shared.misc.litho.filter.sharedLithoFilterPatch
import io.github.nexalloy.morphe.shared.misc.settings.preference.SwitchPreference
import io.github.nexalloy.morphe.youtube.layout.feedrefresh.keepPagesPatch
import io.github.nexalloy.morphe.youtube.misc.fix.backtoexitgesture.fixBackToExitGesturePatch
import io.github.nexalloy.morphe.youtube.misc.fix.descriptioncounts.fixDescriptionCountsPatch
import io.github.nexalloy.morphe.youtube.misc.fix.imagegradient.fixImageGradientEdgesPatch
import io.github.nexalloy.morphe.youtube.misc.fix.litholayout.fixLithoLayoutLoopPatch
import io.github.nexalloy.morphe.youtube.misc.litho.rendernext.renderNextHookPatch
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_20_30_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_06_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_15_or_greater
import io.github.nexalloy.morphe.youtube.misc.settings.PreferenceScreen
import io.github.nexalloy.morphe.youtube.misc.verticalscroll.fixVerticalScrollPatch
import java.util.Collections
import org.apache.commons.collections4.map.AbstractReferenceMap.ReferenceStrength.HARD
import org.apache.commons.collections4.map.AbstractReferenceMap.ReferenceStrength.WEAK
import org.apache.commons.collections4.map.ReferenceIdentityMap

val LithoFilter = sharedLithoFilterPatch(
    // Flag was removed in 21.15+.
    overrideUpbFeatureFlag = { !is_21_15_or_greater },
    removeFilteredListItems = true,
    hasReorderedListSections = { is_21_06_or_greater },
) {
    dependsOn(
        fixBackToExitGesturePatch,
        fixDescriptionCountsPatch,
        fixVerticalScrollPatch,
        VersionCheck,
        conversionContextPatch,
        fixImageGradientEdgesPatch,
        fixLithoLayoutLoopPatch,
        renderNextHookPatch,
        renderNextFilterPatch,
        keepPagesPatch,
    )

    PreferenceScreen.MISC.addPreferences(
        SwitchPreference("morphe_disable_litho_thread_limit", summary = true)
    )

    // A filtered item that could not be removed from its list must not add a second gap.
    if (is_20_30_or_greater) {
        // NexAlloy: emulate the per-item field by identity. YouTube compares items by content.
        LithoFilterPatch.registerFilteredListItems(
            ElementItemConstructorFingerprint.declaredClass,
            Collections.synchronizedSet(Collections.newSetFromMap(ReferenceIdentityMap(WEAK, HARD)))
        )
        DividerInfoLookupFingerprint.hookMethod {
            before { it.args[0] = LithoFilterPatch.getListItemSpacingItem(it.args[0]) }
        }
    }
}
