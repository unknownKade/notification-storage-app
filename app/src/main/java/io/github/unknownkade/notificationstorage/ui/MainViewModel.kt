package io.github.unknownkade.notificationstorage.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.unknownkade.notificationstorage.capture.ListenerConnectionState
import io.github.unknownkade.notificationstorage.ui.onboarding.NotificationAccess
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@HiltViewModel
class MainViewModel @Inject constructor(
    application: Application,
) : AndroidViewModel(application) {

    private val _accessGranted = MutableStateFlow(NotificationAccess.isGranted(application))

    /** Re-checked whenever the app comes back to the foreground, such as on return from Settings. */
    val accessGranted: StateFlow<Boolean> = _accessGranted.asStateFlow()

    val listenerConnected: StateFlow<Boolean> = ListenerConnectionState.connected

    fun refreshAccess() {
        _accessGranted.value = NotificationAccess.isGranted(getApplication())
    }
}
