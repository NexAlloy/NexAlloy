package io.github.nexalloy.morphe.shared.misc.settings.preference

import app.morphe.extension.shared.settings.preference.SettingsGroupCategory
import app.morphe.extension.shared.settings.preference.TitledPreferenceCategory
import app.morphe.extension.shared.settings.preference.about.MorpheAboutPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceScreenPreference.Sorting
import java.io.Closeable

abstract class BasePreferenceScreen(
    // Layout of the screens of the root screen, which show an icon.
    private val rootScreenLayout: String,
    // Class of the titled sections of the root screen.
    private val groupTag: Class<out SettingsGroupCategory> = SettingsGroupCategory::class.java,
) : Closeable {
    private val root = mutableSetOf<Screen>()
    private val declaredScreens = mutableListOf<Screen>()
    private val declaredGroups = mutableListOf<Group>()

    override fun close() {
        if (root.isEmpty()) return

        // Declaration order, so a group shows its screens in the order the app declares them.
        val insertedScreens = declaredScreens.filter { it in root && it.parent == null }

        insertedScreens.filter { it.group == null }.forEach { screen ->
            commit(screen.transform())
        }

        declaredGroups.forEach { group ->
            val screens = insertedScreens.filter { it.group == group }
            if (screens.isNotEmpty() || group.preferences.isNotEmpty()) {
                commit(group.transform(screens))
            }
        }
    }

    /**
     * Finalize and insert root preference into resource patch
     */
    abstract fun commit(preference: BasePreference)

    /**
     * A screen of the root screen, shown with its icon in a group.
     * The icon names the drawables `morphe_settings_screen_<icon>` and `..._bold`.
     */
    protected fun rootScreen(
        key: String,
        icon: String,
        group: Group,
        titleKey: String = "${key}_title",
        sorting: Sorting = Sorting.BY_TITLE,
    ) = Screen(
        key = key,
        titleKey = titleKey,
        summaryKey = null,
        icon = "@drawable/morphe_settings_screen_$icon",
        iconBold = "@drawable/morphe_settings_screen_${icon}_bold",
        layout = rootScreenLayout,
        sorting = sorting,
        group = group,
    )

    /**
     * Adds the About dialog to the end of a group, shown with an icon like the screens of the root screen.
     * The extension removes it if the settings show the About button in the toolbar.
     */
    fun addAboutPreference(group: Group) {
        group.addPreferences(
            NonInteractivePreference(
                key = "morphe_about",
                titleKey = "morphe_about_screen_title",
                summaryKey = null,
                icon = "@drawable/morphe_settings_screen_about",
                iconBold = "@drawable/morphe_settings_screen_about_bold",
                layout = rootScreenLayout,
                tag = MorpheAboutPreference::class.java,
                selectable = true
            )
        )
    }

    /**
     * A screen or a category of a screen, that preferences can be added to.
     */
    interface PreferenceContainer {
        fun addPreferences(vararg preferences: BasePreference)
    }

    /**
     * A titled section of the root screen.
     */
    open inner class Group(
        val key: String,
        val titleKey: String = "${key}_title",
    ) : PreferenceContainer {
        /**
         * Preferences that are not screens, shown after the screens of the group.
         */
        val preferences = mutableListOf<BasePreference>()

        init {
            declaredGroups += this
        }

        override fun addPreferences(vararg preferences: BasePreference) {
            this.preferences.addAll(preferences)
        }

        fun transform(screens: List<Screen>) = PreferenceCategory(
            key = key,
            titleKey = titleKey,
            sorting = Sorting.UNSORTED,
            tag = groupTag,
            preferences = (screens.map { it.transform() } + preferences).toCollection(linkedSetOf()),
        )
    }

    open inner class Screen(
        key: String? = null,
        titleKey: String = "${key}_title",
        private val summaryKey: String? = "${key}_summary",
        icon: String? = null,
        iconBold: String? = null,
        layout: String? = null,
        preferences: MutableSet<BasePreference> = mutableSetOf(),
        private val sorting: Sorting = Sorting.BY_TITLE,
        val group: Group? = null,
        val parent: Screen? = null,
    ) : BasePreferenceCollection(key, titleKey, icon, iconBold, layout, preferences), PreferenceContainer {
        private val declaredCategories = mutableListOf<Category>()

        init {
            declaredScreens += this
        }

        override fun transform(): PreferenceScreenPreference {
            val nestedScreens = declaredScreens.filter { it.parent == this && it in root }

            return PreferenceScreenPreference(
                key,
                titleKey,
                summaryKey,
                icon,
                iconBold,
                layout,
                sorting,
                // Screens and preferences are sorted at runtime by extension code,
                // so title sorting uses the localized language in use.
                // Categories are shown in the order they are declared, if anything was added to them.
                preferences = buildSet {
                    addAll(this@Screen.preferences)
                    this@Screen.declaredCategories.filter {
                        it.preferences.isNotEmpty() }.mapTo(this) { it.transform() }
                    nestedScreens.mapTo(this) { it.transform() }
                },
            )
        }

        private fun ensureScreenInserted() {
            // A nested screen is only shown if its parent screen is.
            parent?.ensureScreenInserted()
            // Add to screens if not yet done
            root.add(this)
        }

        override fun addPreferences(vararg preferences: BasePreference) {
            ensureScreenInserted()
            this.preferences.addAll(preferences)
        }

        /**
         * @param categorySorting Sorting of the category, or null to sort like the screen.
         */
        open inner class Category(
            key: String? = null,
            titleKey: String = "${key}_title",
            icon: String? = null,
            iconBold: String? = null,
            layout: String? = null,
            preferences: MutableSet<BasePreference> = mutableSetOf(),
            private val categorySorting: Sorting? = null,
        ) : BasePreferenceCollection(key, titleKey, icon, iconBold, layout, preferences), PreferenceContainer {
            init {
                declaredCategories += this
            }

            override fun transform(): PreferenceCategory {
                return PreferenceCategory(
                    key = key,
                    titleKey = titleKey,
                    icon = icon,
                    iconBold = iconBold,
                    layout = layout,
                    sorting = categorySorting ?: sorting,
                    tag = TitledPreferenceCategory::class.java,
                    preferences = preferences,
                )
            }

            override fun addPreferences(vararg preferences: BasePreference) {
                ensureScreenInserted()
                this.preferences.addAll(preferences)
            }
        }
    }

    abstract class BasePreferenceCollection(
        val key: String? = null,
        val titleKey: String = "${key}_title",
        val icon: String? = null,
        val iconBold: String? = null,
        val layout: String? = null,
        val preferences: MutableSet<BasePreference> = mutableSetOf(),
    ) {
        abstract fun transform(): BasePreference
    }
}
