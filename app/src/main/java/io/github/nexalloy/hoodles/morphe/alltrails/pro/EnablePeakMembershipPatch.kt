package io.github.nexalloy.hoodles.morphe.alltrails.pro

import de.robv.android.xposed.XC_MethodReplacement
import io.github.nexalloy.hookMethod
import io.github.nexalloy.patch
import java.lang.reflect.Method

val EnablePeakMembership = patch(
    name = "Enable Peak membership",
    description = "Enables app features locked behind the subscription paywall.",
) {
    val snapshot = LegacySubscriptionSnapshotFingerprint.memberOrNull as Method?
    if (snapshot != null) {
        val snapshotConstructor = snapshot.returnType
            .getDeclaredConstructor(Boolean::class.javaPrimitiveType, String::class.java)
            .apply { isAccessible = true }
        snapshot.hookMethod {
            before { it.result = snapshotConstructor.newInstance(true, "peak") }
        }
        SerializedSubscriptionTierFingerprint.hookMethod(XC_MethodReplacement.returnConstant(true))
    } else {
        IsProFingerprint.hookMethod(XC_MethodReplacement.returnConstant(true))
        GetSubscriptionTierFingerprint.hookMethod(XC_MethodReplacement.returnConstant("peak"))
    }

    SubscriptionTierFactoryFingerprint.hookMethod {
        before {
            it.args[0] = "peak"
            it.args[1] = false
        }
    }
}
