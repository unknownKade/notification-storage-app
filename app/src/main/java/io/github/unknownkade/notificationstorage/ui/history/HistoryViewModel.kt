package io.github.unknownkade.notificationstorage.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.unknownkade.notificationstorage.data.db.NotificationDao
import io.github.unknownkade.notificationstorage.data.db.NotificationEntity
import io.github.unknownkade.notificationstorage.open.NotificationOpener
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HistoryState(
    val entries: List<NotificationEntity> = emptyList(),
    val apps: List<AppOption> = emptyList(),
    val totalCount: Int = 0,
    val loading: Boolean = true,
)

@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val dao: NotificationDao,
    private val opener: NotificationOpener,
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _selectedPackage = MutableStateFlow<String?>(null)
    val selectedPackage: StateFlow<String?> = _selectedPackage.asStateFlow()

    private val _openFailures = MutableSharedFlow<NotificationEntity>(extraBufferCapacity = 1)

    /** Entries for which no step of the open chain worked, for a message on screen. */
    val openFailures: SharedFlow<NotificationEntity> = _openFailures.asSharedFlow()

    val state: StateFlow<HistoryState> =
        combine(dao.observeAll(), _query, _selectedPackage) { all, query, pkg ->
            HistoryState(
                entries = filterEntries(all, query, pkg),
                apps = appOptions(all),
                totalCount = all.size,
                loading = false,
            )
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryState())

    fun setQuery(query: String) {
        _query.value = query
    }

    fun selectPackage(packageName: String?) {
        _selectedPackage.value = packageName
    }

    /** Runs the tap-to-open chain. Call it from a tap, while our activity is on screen. */
    fun open(entry: NotificationEntity) {
        viewModelScope.launch {
            if (opener.open(entry) == null) _openFailures.tryEmit(entry)
        }
    }

    fun observeEntry(id: Long): Flow<NotificationEntity?> = dao.observeById(id)

    fun hasLiveIntent(entry: NotificationEntity): Boolean = opener.hasLiveIntent(entry)
}
