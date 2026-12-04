package io.github.nexalloy.morphe.newx.misc.customsharingdomain

import io.github.nexalloy.Patch
import io.github.nexalloy.patch

internal const val REMOVE_SHARE_TRACKING = "newx.links.remove_share_tracking_query"

internal val ClearTrackingParams: Patch = patch(
    name = "NewX: Remove share tracking parameters",
    description = "Adds a Links setting to remove the a= and s= attribution parameters from shared X URLs.",
) {
    dependsOn(RewriteSharedUrls)
}
