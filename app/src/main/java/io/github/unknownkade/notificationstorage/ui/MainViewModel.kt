package io.github.unknownkade.notificationstorage.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.unknownkade.notificationstorage.capture.ListenerConnectionState
import io.github.unknownkade.notificationstorage.data.db.NotificationDao
import io.github.unknownkade.notificationstorage.ui.onboarding.NotificationAccess
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class MainViewModel @Inject constructor(
    application: Application,
    notificationDao: NotificationDao,
) : AndroidViewModel(application) {

    private val _accessGranted = MutableStateFlow(NotificationAccess.isGranted(application))

    /** Re-checked whenever the app comes back to the foreground, such as on return from Settings. */
    val accessGranted: StateFlow<Boolean> = _accessGranted.asStateFlow()

    val listenerConnected: StateFlow<Boolean> = ListenerConnectionState.connected

    val savedCount: StateFlow<Int> = notificationDao.observeCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    fun refreshAccess() {
        _accessGranted.value = NotificationAccess.isGranted(getApplication())
    }
}
