@file:Suppress("DEPRECATION")

package io.github.nexalloy.morphe.shared.misc.settings.preference

import android.content.Context
import android.preference.Preference
import android.preference.PreferenceGroup
import android.preference.PreferenceManager
import app.morphe.extension.shared.settings.preference.NoTitlePreferenceCategory
import app.morphe.extension.shared.settings.preference.ScreenInfoCategory
import app.morphe.extension.shared.settings.preference.SwitchesDialogPreference
import app.morphe.extension.shared.settings.preference.TitledPreferenceCategory
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceScreenPreference.Sorting

open class PreferenceCategory(
    key: String? = null,
    titleKey: String? = if (key == null) null else "${key}_title",
    icon: String? = null,
    iconBold: String? = null,
    layout: String? = null,
    sorting: Sorting = Sorting.BY_TITLE,
    tag: Class<out PreferenceGroup> = TitledPreferenceCategory::class.java,
    val preferences: Set<BasePreference>,
    val dependency: String? = null,
) : BasePreference(sorting.appendSortType(key), titleKey, null, icon, iconBold, layout, tag) {
    lateinit var children: List<Preference>
    lateinit var preferenceGroup: PreferenceGroup
    override fun build(ctx: Context, prefMgr: PreferenceManager): Preference {
        return (super.build(ctx, prefMgr) as PreferenceGroup).apply {
            preferenceGroup = this
            children = preferences.map { it.build(ctx, prefMgr) }
        }
    }

    override fun onAttachedToHierarchy() {
        preferenceGroup.apply {
            this@PreferenceCategory.dependency?.let { dependency = it }
            children.forEach { addPreference(it) }
            preferences.forEach { it.onAttachedToHierarchy() }
        }
    }
}

internal fun noTitleUnsortedPreferenceCategory(
    vararg preferences: BasePreference
) = noTitleUnsortedPreferenceCategory(preferences.toSet())

internal fun noTitleUnsortedPreferenceCategory(
    preferences: Set<BasePreference>
) = PreferenceCategory(
    key = null,
    titleKey = null,
    sorting = Sorting.UNSORTED,
    tag = NoTitlePreferenceCategory::class.java,
    preferences = preferences
)


/**
 * Preferences shown in a dialog from the info button of the screen toolbar.
 * Must be a direct child of the screen.
 */
internal fun screenInfoPreferenceCategory(
    key: String,
    preferences: Set<BasePreference>
) = PreferenceCategory(
    key = key,
    titleKey = null,
    sorting = Sorting.UNSORTED,
    tag = ScreenInfoCategory::class.java,
    preferences = preferences
)

/**
 * Switches shown as one row that opens a dialog with them.
 */
internal fun switchesDialogPreference(
    key: String,
    titleKey: String = "${key}_title",
    preferences: Set<BasePreference>
) = PreferenceCategory(
    key = key,
    titleKey = titleKey,
    sorting = Sorting.UNSORTED,
    tag = SwitchesDialogPreference::class.java,
    preferences = preferences
)
