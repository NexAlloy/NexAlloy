package io.github.nexalloy.morphe.youtube.misc.litho.filter

import app.morphe.extension.shared.patches.components.LithoFilterPatch
import io.github.nexalloy.morphe.shared.misc.litho.context.conversionContextPatch
import io.github.nexalloy.morphe.shared.misc.litho.filter.ElementItemConstructorFingerprint
import io.github.nexalloy.morphe.shared.misc.litho.filter.sharedLithoFilterPatch
import io.github.nexalloy.morphe.youtube.misc.fix.imagegradient.fixImageGradientEdgesPatch
import io.github.nexalloy.morphe.youtube.misc.fix.litholayout.fixLithoLayoutLoopPatch
import io.github.nexalloy.morphe.youtube.misc.litho.rendernext.renderNextHookPatch
import io.github.nexalloy.morphe.youtube.misc.playservice.VersionCheck
import io.github.nexalloy.morphe.youtube.misc.playservice.is_20_30_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_06_or_greater
import io.github.nexalloy.morphe.youtube.misc.playservice.is_21_15_or_greater
import io.github.nexalloy.morphe.youtube.misc.verticalscroll.fixVerticalScrollPatch
import org.apache.commons.collections4.map.AbstractReferenceMap.ReferenceStrength.HARD
import org.apache.commons.collections4.map.AbstractReferenceMap.ReferenceStrength.WEAK
import org.apache.commons.collections4.map.ReferenceIdentityMap
import java.util.Collections

val LithoFilter = sharedLithoFilterPatch(
    // Flag was removed in 21.15+.
    overrideUpbFeatureFlag = { !is_21_15_or_greater },
    removeFilteredListItems = true,
    hasReorderedListSections = { is_21_06_or_greater },
) {
    dependsOn(
        fixVerticalScrollPatch,
        VersionCheck,
        conversionContextPatch,
        fixImageGradientEdgesPatch,
        fixLithoLayoutLoopPatch,
        renderNextHookPatch,
        renderNextFilterPatch,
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
