@file:Suppress("DEPRECATION", "DiscouragedApi")

package io.github.nexalloy.morphe.shared.misc.settings.preference

import android.content.Context
import android.preference.ListPreference
import android.preference.Preference
import android.preference.PreferenceManager
import app.morphe.extension.shared.ResourceUtils
import app.morphe.extension.shared.settings.preference.CustomDialogListPreference

class ListPreference(
    key: String? = null,
    titleKey: String = "${key}_title",
    summaryKey: String? = null,
    icon: String? = null,
    iconBold: String? = null,
    layout: String? = null,
    tag: Class<out ListPreference> = CustomDialogListPreference::class.java,
    val entriesKey: String? = "${key}_entries",
    val entryValuesKey: String? = "${key}_entry_values"
) : BasePreference(key, titleKey, summaryKey, icon, iconBold, layout, tag) {

    override fun build(ctx: Context, prefMgr: PreferenceManager): Preference {
        return super.build(ctx, prefMgr).apply {
            val listPreference = this as ListPreference
            entriesKey?.let {
                listPreference.entries = ResourceUtils.getStringArray(entriesKey)
            }
            entryValuesKey?.let {
                listPreference.entryValues = ResourceUtils.getStringArray(entryValuesKey)
            }
        }
    }
}

/**
 * If a Settings button is shown, and what a tap on it opens.
 */
internal fun settingsButtonPreference(key: String) = ListPreference(
    key = key,
    titleKey = "morphe_show_settings_button_title",
    entriesKey = "morphe_settings_button_entries",
    entryValuesKey = "morphe_settings_button_entry_values"
)
