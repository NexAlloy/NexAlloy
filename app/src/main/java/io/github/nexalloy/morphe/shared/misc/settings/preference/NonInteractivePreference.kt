@file:Suppress("DEPRECATION", "DiscouragedApi")

package io.github.nexalloy.morphe.shared.misc.settings.preference

import android.content.Context
import android.preference.Preference
import android.preference.PreferenceManager
import app.morphe.extension.shared.settings.preference.BulletPointPreference
import app.morphe.extension.shared.settings.preference.SeekBarPreference


/**
 * A non-interactive preference.
 *
 * Typically used to present static text, but also used for custom extension code that responds to taps.
 *
 * @param key The preference key.
 * @param summaryKey The preference summary key.
 * @param icon The preference icon resource name.
 * @param layout Layout declaration.
 * @param tag The tag or full class name of the preference.
 * @param selectable If the preference is selectable and responds to tap events.
 */
@Suppress("MemberVisibilityCanBePrivate")
class NonInteractivePreference(
    key: String,
    titleKey: String? = "${key}_title",
    summaryKey: String? = "${key}_summary",
    icon: String? = null,
    iconBold: String? = null,
    layout: String? = null,
    tag: Class<out Preference> = Preference::class.java,
    val selectable: Boolean = false,
    val dependency: String? = null,
) : BasePreference(key, titleKey, summaryKey, icon, iconBold, layout, tag) {

    override fun build(ctx: Context, prefMgr: PreferenceManager): Preference {
        return super.build(ctx, prefMgr).apply {
            isSelectable = selectable
            this@NonInteractivePreference.dependency?.let { dependency = it }
        }
    }
}

/**
 * A number that is changed with a slider.
 */
internal fun seekBarPreference(
    key: String,
    titleKey: String = "${key}_title",
    summaryKey: String? = "${key}_summary",
    selectable: Boolean = false,
    dependency: String? = null
) = NonInteractivePreference(
    key = key,
    titleKey = titleKey,
    summaryKey = summaryKey,
    tag = SeekBarPreference::class.java,
    selectable = selectable,
    dependency = dependency
)

/**
 * Text that is shown as a list with bullet points.
 */
internal fun bulletPointPreference(key: String) = NonInteractivePreference(
    key = key,
    titleKey = null,
    tag = BulletPointPreference::class.java
)
