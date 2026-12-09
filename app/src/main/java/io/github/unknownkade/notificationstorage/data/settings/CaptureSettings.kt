package io.github.unknownkade.notificationstorage.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import io.github.unknownkade.notificationstorage.data.apps.AppCategory
import io.github.unknownkade.notificationstorage.di.ApplicationScope
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** The app's settings (spec section 5), kept in DataStore. */
data class CaptureSettings(
    /** Master switch: pauses capture without revoking notification access. */
    val captureEnabled: Boolean = true,
    /**
     * Skip ongoing and foreground-service notifications ("X is running", timers, and so on).
     * Media, progress, battery, system status and group summaries are skipped regardless.
     */
    val ignoreOngoing: Boolean = true,
    /** Keep every update of a notification instead of only its latest version. */
    val keepAllUpdates: Boolean = false,
    /** App types whose notifications are saved. Each app can override its type. */
    val trackedCategories: Set<AppCategory> = AppCategory.defaultTracked,
    /** Auto-delete entries older than this many days (favorites excepted); 0 keeps everything. */
    val retentionDays: Int = 0,
    /** Show only the app and time in the history list until a row is tapped. */
    val hideContent: Boolean = false,
    /** Days deleted entries stay in the cache before they're removed for good. */
    val cacheDays: Int = DEFAULT_CACHE_DAYS,
    /** Light, dark, or following the system. */
    val themeMode: ThemeMode = ThemeMode.AUTO,
    /** The color palette, used in both light and dark. */
    val palette: ColorPalette = ColorPalette.CLASSIC,
    /** History cards show one line until grown. */
    val conciseCards: Boolean = true,
    /** Every stack of same-app notifications starts unfolded. */
    val unfoldAll: Boolean = false,
    /**
     * Remove saved notifications from the system notification shade a few seconds after they're
     * saved. Off by default.
     */
    val clearFromShade: Boolean = false,
    /** App types whose saved notifications are cleared from the shade. Each app can override its type. */
    val clearCategories: Set<AppCategory> = AppCategory.entries.toSet(),
    /** Deleting an entry from the history also removes it from the notification shade, if it's still there. */
    val deleteClearsShade: Boolean = false,
    /** Shows the details icon on cards and the Cache settings. */
    val developerMode: Boolean = false,
) {
    /**
     * Days deleted entries are kept: the Cache setting in developer mode, otherwise always
     * [DEFAULT_CACHE_DAYS].
     */
    val effectiveCacheDays: Int get() = if (developerMode) cacheDays else DEFAULT_CACHE_DAYS
}

/** The color palettes offered in Settings; each has light and dark versions. */
enum class ColorPalette(val label: String) {
    CLASSIC("Classic"),
    DUSK("Dusk"),
    LAGOON("Lagoon"),
    EMBER("Ember"),
}

/** The app's color theme. */
enum class ThemeMode(val label: String) {
    AUTO("Auto"),
    LIGHT("Light"),
    DARK("Dark"),
}

/** How long deleted entries stay in the cache, in days. */
val CACHE_OPTIONS = listOf(7, 30, 90)

const val DEFAULT_CACHE_DAYS = 90

/** The auto-delete choices offered, in days; 0 means never. */
val RETENTION_OPTIONS = listOf(0, 7, 30, 90)

@Singleton
class CaptureSettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    @ApplicationScope scope: CoroutineScope,
) {
    /** Cached so the listener service reads settings from memory. Null until first loaded. */
    val settings: StateFlow<CaptureSettings?> = dataStore.data
        .map { prefs ->
            CaptureSettings(
                captureEnabled = prefs[CAPTURE_ENABLED] ?: true,
                ignoreOngoing = prefs[IGNORE_ONGOING] ?: true,
                keepAllUpdates = prefs[KEEP_ALL_UPDATES] ?: false,
                trackedCategories = AppCategory.tracked(prefs[TOGGLED_CATEGORIES].orEmpty()),
                retentionDays = prefs[RETENTION_DAYS] ?: 0,
                hideContent = prefs[HIDE_CONTENT] ?: false,
                cacheDays = prefs[CACHE_DAYS] ?: DEFAULT_CACHE_DAYS,
                themeMode = prefs[THEME_MODE]
                    ?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } }
                    ?: ThemeMode.AUTO,
                palette = prefs[PALETTE]
                    ?.let { name -> ColorPalette.entries.firstOrNull { it.name == name } }
                    ?: ColorPalette.CLASSIC,
                conciseCards = prefs[CONCISE_CARDS] ?: true,
                unfoldAll = prefs[UNFOLD_ALL] ?: false,
                clearFromShade = prefs[CLEAR_FROM_SHADE] ?: false,
                clearCategories = AppCategory.entries.filter {
                    it.name !in prefs[NO_CLEAR_CATEGORIES].orEmpty()
                }.toSet(),
                deleteClearsShade = prefs[DELETE_CLEARS_SHADE] ?: false,
                developerMode = prefs[DEVELOPER_MODE] ?: false,
            )
        }
        .stateIn(scope, SharingStarted.Eagerly, null)

    /** The current settings; suspends only until DataStore has been read once. */
    suspend fun current(): CaptureSettings = settings.filterNotNull().first()

    suspend fun setCaptureEnabled(enabled: Boolean) = dataStore.edit { it[CAPTURE_ENABLED] = enabled }

    suspend fun setIgnoreOngoing(ignore: Boolean) = dataStore.edit { it[IGNORE_ONGOING] = ignore }

    suspend fun setKeepAllUpdates(keep: Boolean) = dataStore.edit { it[KEEP_ALL_UPDATES] = keep }

    suspend fun setRetentionDays(days: Int) = dataStore.edit { it[RETENTION_DAYS] = days }

    suspend fun setHideContent(hide: Boolean) = dataStore.edit { it[HIDE_CONTENT] = hide }

    suspend fun setCacheDays(days: Int) = dataStore.edit { it[CACHE_DAYS] = days }

    suspend fun setThemeMode(mode: ThemeMode) = dataStore.edit { it[THEME_MODE] = mode.name }

    suspend fun setPalette(palette: ColorPalette) = dataStore.edit { it[PALETTE] = palette.name }

    suspend fun setConciseCards(concise: Boolean) = dataStore.edit { it[CONCISE_CARDS] = concise }

    suspend fun setUnfoldAll(unfold: Boolean) = dataStore.edit { it[UNFOLD_ALL] = unfold }

    suspend fun setClearFromShade(clear: Boolean) = dataStore.edit { it[CLEAR_FROM_SHADE] = clear }

    suspend fun setDeleteClearsShade(clear: Boolean) = dataStore.edit { it[DELETE_CLEARS_SHADE] = clear }

    /** Stores the types left out, so a type added later starts out cleared like the rest. */
    suspend fun setCategoryCleared(category: AppCategory, clear: Boolean) = dataStore.edit { prefs ->
        val excluded = prefs[NO_CLEAR_CATEGORIES].orEmpty().toMutableSet()
        if (clear) excluded.remove(category.name) else excluded.add(category.name)
        prefs[NO_CLEAR_CATEGORIES] = excluded
    }

    suspend fun setDeveloperMode(on: Boolean) = dataStore.edit { it[DEVELOPER_MODE] = on }

    /** Stores only types switched away from their default; see [AppCategory.tracked]. */
    suspend fun setCategoryTracked(category: AppCategory, tracked: Boolean) = dataStore.edit { prefs ->
        val toggled = prefs[TOGGLED_CATEGORIES].orEmpty().toMutableSet()
        if (tracked == category.trackedByDefault) toggled.remove(category.name) else toggled.add(category.name)
        prefs[TOGGLED_CATEGORIES] = toggled
    }

    private companion object {
        val CAPTURE_ENABLED = booleanPreferencesKey("capture_enabled")
        val IGNORE_ONGOING = booleanPreferencesKey("ignore_ongoing")
        val KEEP_ALL_UPDATES = booleanPreferencesKey("keep_all_updates")
        val TOGGLED_CATEGORIES = stringSetPreferencesKey("toggled_categories")
        val RETENTION_DAYS = intPreferencesKey("retention_days")
        val HIDE_CONTENT = booleanPreferencesKey("hide_content")
        val CACHE_DAYS = intPreferencesKey("cache_days")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val PALETTE = stringPreferencesKey("color_palette")
        val CONCISE_CARDS = booleanPreferencesKey("concise_cards")
        val UNFOLD_ALL = booleanPreferencesKey("unfold_all")
        val CLEAR_FROM_SHADE = booleanPreferencesKey("clear_from_shade")
        val NO_CLEAR_CATEGORIES = stringSetPreferencesKey("no_clear_categories")
        val DELETE_CLEARS_SHADE = booleanPreferencesKey("delete_clears_shade")
        val DEVELOPER_MODE = booleanPreferencesKey("developer_mode")
    }
}
