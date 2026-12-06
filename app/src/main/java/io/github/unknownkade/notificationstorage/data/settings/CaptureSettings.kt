package io.github.unknownkade.notificationstorage.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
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

/** The settings the capture path reads. More settings arrive with the MVP settings screen. */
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
)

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
            )
        }
        .stateIn(scope, SharingStarted.Eagerly, null)

    /** The current settings; suspends only until DataStore has been read once. */
    suspend fun current(): CaptureSettings = settings.filterNotNull().first()

    suspend fun setCaptureEnabled(enabled: Boolean) = dataStore.edit { it[CAPTURE_ENABLED] = enabled }

    suspend fun setIgnoreOngoing(ignore: Boolean) = dataStore.edit { it[IGNORE_ONGOING] = ignore }

    suspend fun setKeepAllUpdates(keep: Boolean) = dataStore.edit { it[KEEP_ALL_UPDATES] = keep }

    private companion object {
        val CAPTURE_ENABLED = booleanPreferencesKey("capture_enabled")
        val IGNORE_ONGOING = booleanPreferencesKey("ignore_ongoing")
        val KEEP_ALL_UPDATES = booleanPreferencesKey("keep_all_updates")
    }
}
