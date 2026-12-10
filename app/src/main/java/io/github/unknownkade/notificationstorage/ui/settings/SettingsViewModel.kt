package io.github.unknownkade.notificationstorage.ui.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.unknownkade.notificationstorage.capture.NotificationRecorder
import io.github.unknownkade.notificationstorage.data.HistoryCleaner
import io.github.unknownkade.notificationstorage.data.StorageBreakdown
import io.github.unknownkade.notificationstorage.data.StorageUsage
import io.github.unknownkade.notificationstorage.data.db.CacheStats
import io.github.unknownkade.notificationstorage.data.db.NotificationDao
import io.github.unknownkade.notificationstorage.data.settings.CaptureSettings
import io.github.unknownkade.notificationstorage.data.settings.CaptureSettingsRepository
import io.github.unknownkade.notificationstorage.data.settings.ColorPalette
import io.github.unknownkade.notificationstorage.data.settings.ThemeMode
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    application: Application,
    private val repository: CaptureSettingsRepository,
    private val cleaner: HistoryCleaner,
    private val storageUsage: StorageUsage,
    private val recorder: NotificationRecorder,
    dao: NotificationDao,
) : AndroidViewModel(application) {

    /** Null until DataStore has been read. */
    val settings: StateFlow<CaptureSettings?> = repository.settings

    val storedCount: StateFlow<Int> =
        dao.observeCount().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    /** Deleted entries waiting in the cache. */
    val cacheStats: StateFlow<CacheStats> =
        dao.observeCacheStats().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CacheStats())

    private val storageRefresh = MutableStateFlow(0)

    /** How much space the app uses, measured again whenever the history or cache changes. Null until measured. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val storage: StateFlow<StorageBreakdown?> =
        combine(dao.observeCount(), dao.observeCacheStats(), storageRefresh) { _, cache, _ -> cache }
            .mapLatest { cache -> storageUsage.measure(cache.textBytes) }
            .flowOn(Dispatchers.IO)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _batteryExempt = MutableStateFlow(BatteryOptimization.isExempt(application))
    val batteryExempt: StateFlow<Boolean> = _batteryExempt.asStateFlow()

    /** Re-checked when the app returns to the foreground, such as from Settings. */
    fun refreshStatus() {
        _batteryExempt.value = BatteryOptimization.isExempt(getApplication())
        storageRefresh.value++
    }

    fun setCaptureEnabled(enabled: Boolean) = update { repository.setCaptureEnabled(enabled) }

    fun setIgnoreOngoing(ignore: Boolean) = update { repository.setIgnoreOngoing(ignore) }

    fun setKeepAllUpdates(keep: Boolean) = update { repository.setKeepAllUpdates(keep) }

    /** Turning it on also clears the saved notifications showing now. */
    fun setClearFromShade(clear: Boolean) = update {
        repository.setClearFromShade(clear)
        if (clear) recorder.recheckShade()
    }

    fun setDeleteClearsShade(clear: Boolean) = update { repository.setDeleteClearsShade(clear) }

    fun setHideContent(hide: Boolean) = update { repository.setHideContent(hide) }

    fun setRetentionDays(days: Int) = update {
        repository.setRetentionDays(days)
        cleaner.applyRetention()
    }

    fun setCacheDays(days: Int) = update {
        repository.setCacheDays(days)
        cleaner.applyRetention()
    }

    fun setThemeMode(mode: ThemeMode) = update { repository.setThemeMode(mode) }

    fun setPalette(palette: ColorPalette) = update { repository.setPalette(palette) }

    fun setConciseCards(concise: Boolean) = update { repository.setConciseCards(concise) }

    fun setUnfoldAll(unfold: Boolean) = update { repository.setUnfoldAll(unfold) }

    /** Turning it off goes back to the default cache time, so purge with that. */
    fun setDeveloperMode(on: Boolean) = update {
        repository.setDeveloperMode(on)
        cleaner.applyRetention()
    }

    fun emptyCache() = update {
        cleaner.emptyCache()
        storageRefresh.value++
    }

    fun deleteAll() = update { cleaner.deleteAll() }

    private fun update(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
