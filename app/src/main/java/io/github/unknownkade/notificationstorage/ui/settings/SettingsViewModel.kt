package io.github.unknownkade.notificationstorage.ui.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.unknownkade.notificationstorage.data.HistoryCleaner
import io.github.unknownkade.notificationstorage.data.db.NotificationDao
import io.github.unknownkade.notificationstorage.data.settings.CaptureSettings
import io.github.unknownkade.notificationstorage.data.settings.CaptureSettingsRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    application: Application,
    private val repository: CaptureSettingsRepository,
    private val cleaner: HistoryCleaner,
    dao: NotificationDao,
) : AndroidViewModel(application) {

    /** Null until DataStore has been read. */
    val settings: StateFlow<CaptureSettings?> = repository.settings

    val storedCount: StateFlow<Int> =
        dao.observeCount().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private val _batteryExempt = MutableStateFlow(BatteryOptimization.isExempt(application))
    val batteryExempt: StateFlow<Boolean> = _batteryExempt.asStateFlow()

    /** Re-checked when the app returns to the foreground, such as from Settings. */
    fun refreshStatus() {
        _batteryExempt.value = BatteryOptimization.isExempt(getApplication())
    }

    fun setCaptureEnabled(enabled: Boolean) = update { repository.setCaptureEnabled(enabled) }

    fun setIgnoreOngoing(ignore: Boolean) = update { repository.setIgnoreOngoing(ignore) }

    fun setKeepAllUpdates(keep: Boolean) = update { repository.setKeepAllUpdates(keep) }

    fun setHideContent(hide: Boolean) = update { repository.setHideContent(hide) }

    fun setRetentionDays(days: Int) = update {
        repository.setRetentionDays(days)
        cleaner.applyRetention()
    }

    fun deleteAll() = update { cleaner.deleteAll() }

    private fun update(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
