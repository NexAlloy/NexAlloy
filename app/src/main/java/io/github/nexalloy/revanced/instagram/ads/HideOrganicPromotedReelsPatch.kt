package io.github.nexalloy.revanced.instagram.ads

import io.github.nexalloy.patch
import io.github.nexalloy.revanced.instagram.pando

val HidePaidPartnershipReels = patch(
    name = "Hide paid partnership Reels",
    description = "Hides reels labeled Paid partnership in the Reels tab. These are the creator's own (organic) " +
        "reels, not ads. Reels you open yourself still show.",
    use = false,
) {
    val paid = ::mediaPaidPartnershipGetterFingerprint.method
    dependsOn(ReelsPageFilterHook)
    addReelsRule("paid partnership") { media -> paid.pando(media, "is_paid_partnership") == true }
}

private val BOOST_RAN = setOf("boosted", "finished")

val HideBoostedReels = patch(
    name = "Hide boosted Reels",
    description = "Hides reels their creator paid to boost in the Reels tab. These are the creator's own (organic) " +
        "reels, not ads. Reels you open yourself still show.",
    use = false,
) {
    val boosted = ::mediaBoostedStatusGetterFingerprint.method
    dependsOn(ReelsPageFilterHook)
    addReelsRule("boosted") { media -> (boosted.pando(media, "boosted_status") as? String)?.lowercase() in BOOST_RAN }
}
