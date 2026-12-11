package io.github.nexalloy.hoodles.morphe.alltrails.pro

import de.robv.android.xposed.XC_MethodReplacement
import io.github.nexalloy.patch
import io.github.nexalloy.scopedHook

private const val PEAK = "peak"

val EnablePeakMembership = patch(
    name = "Enable Peak membership",
    description = "Enables app features locked behind the subscription paywall.",
) {
    ::proFingerprint.hookMethod(XC_MethodReplacement.returnConstant(true))
    ::getSubscriptionTierFingerprint.hookMethod(XC_MethodReplacement.returnConstant(PEAK))

    SubscriptionTierDomainFingerprint.hookMethod(scopedHook(::subscriptionTierMapperFingerprint.method) {
        before {
            it.args[0] = PEAK
            it.args[1] = true
        }
    })
}
