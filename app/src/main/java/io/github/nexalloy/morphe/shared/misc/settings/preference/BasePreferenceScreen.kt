package io.github.nexalloy.morphe.shared.misc.settings.preference

import app.morphe.extension.shared.ResourceUtils
import app.morphe.extension.shared.settings.preference.SettingsGroupCategory
import app.morphe.extension.shared.settings.preference.TitledPreferenceCategory
import app.morphe.extension.shared.settings.preference.about.MorpheAboutPreference
import io.github.nexalloy.morphe.shared.misc.settings.preference.PreferenceScreenPreference.Sorting
import java.io.Closeable

// Info icons of the app, found in both YouTube and YouTube Music.
private const val APP_INFO_ICON = "@drawable/yt_outline_info_circle_vd_theme_24"
private const val APP_INFO_ICON_BOLD = "@drawable/yt_outline_experimental_info_circle_vd_theme_24"

abstract class BasePreferenceScreen(
    // Layout of the screens of the root screen, which show an icon.
    private val rootScreenLayout: String,
    // Layout of the titles of the sections, or null for the platform category layout.
    private val groupLayout: String? = null,
    // If the app has the bold drawables that screens name as their bold app icon.
    // Called once the app version is known.
    private val hasAppBoldIcons: () -> Boolean = { true },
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
     * [appIcon] and [appIconBold] show drawables of the app when available.
     */
    protected fun rootScreen(
        key: String,
        icon: String,
        group: Group,
        titleKey: String = "${key}_title",
        sorting: Sorting = Sorting.BY_TITLE,
        appIcon: String? = null,
        appIconBold: String? = null,
    ): Screen {
        val normalIcon = "@drawable/morphe_settings_screen_$icon"
        val boldIcon = "@drawable/morphe_settings_screen_${icon}_bold"
        return object : Screen(
            key = key,
            titleKey = titleKey,
            summaryKey = null,
            layout = rootScreenLayout,
            sorting = sorting,
            group = group,
        ) {
            override val icon: String
                get() = iconFromApp(appIcon, normalIcon)

            override val iconBold: String
                get() = if (hasAppBoldIcons()) iconFromApp(appIconBold, boldIcon) else icon
        }
    }

    private fun iconFromApp(appIcon: String?, fallback: String): String =
        appIcon?.takeIf { ResourceUtils.getDrawableIdentifier(it) != 0 } ?: fallback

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
                icon = iconFromApp(APP_INFO_ICON, "@drawable/morphe_settings_screen_about"),
                iconBold = if (hasAppBoldIcons()) {
                    iconFromApp(APP_INFO_ICON_BOLD, "@drawable/morphe_settings_screen_about_bold")
                } else {
                    iconFromApp(APP_INFO_ICON, "@drawable/morphe_settings_screen_about")
                },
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
            layout = groupLayout?.takeIf { ResourceUtils.getLayoutIdentifier(it) != 0 },
            sorting = Sorting.UNSORTED,
            tag = SettingsGroupCategory::class.java,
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
        parent: Screen? = null,
        // Category of another screen that shows this screen, in place of a parent.
        val parentCategory: Category? = null,
    ) : BasePreferenceCollection(key, titleKey, icon, iconBold, layout, preferences), PreferenceContainer {
        val parent: Screen? = parentCategory?.screen ?: parent
        private val declaredCategories = mutableListOf<Category>()

        init {
            declaredScreens += this
        }

        private fun nestedScreens(category: Category?) = declaredScreens.filter {
            it.parent == this && it.parentCategory == category && it in root
        }

        override fun transform(): PreferenceScreenPreference {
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
                    declaredCategories.map { it.transform() }.filterTo(this) { it.preferences.isNotEmpty() }
                    nestedScreens(null).mapTo(this) { it.transform() }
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
            val screen get() = this@Screen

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
                    preferences = buildSet {
                        nestedScreens(this@Category).mapTo(this) { it.transform() }
                        addAll(this@Category.preferences)
                    },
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
        open val icon: String? = null,
        open val iconBold: String? = null,
        val layout: String? = null,
        val preferences: MutableSet<BasePreference> = mutableSetOf(),
    ) {
        abstract fun transform(): BasePreference
    }
}
