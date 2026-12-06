package io.github.unknownkade.notificationstorage.capture

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Whether the system has the listener service bound right now. */
object ListenerConnectionState {
    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    internal fun set(connected: Boolean) {
        _connected.value = connected
    }
}
