package io.github.unknownkade.notificationstorage.capture

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Receives every notification posted on the device once the user grants notification access.
 * Hooks run first, then the notification is queued for capture.
 */
@AndroidEntryPoint
class NotificationCaptureService : NotificationListenerService() {

    @Inject lateinit var recorder: NotificationRecorder

    @Inject lateinit var shadeClearer: ShadeClearer

    @Inject lateinit var hooks: Set<@JvmSuppressWildcards NotificationListenerHook>

    override fun onListenerConnected() {
        ListenerConnectionState.set(true)
        shadeClearer.attach(this)
        val active = try {
            activeNotifications ?: emptyArray()
        } catch (e: SecurityException) {
            Log.w(TAG, "Couldn't read active notifications", e)
            emptyArray()
        }
        runHooks { it.onListenerConnected(active) }
        // Pick up anything posted while we weren't connected. Dedupe drops what we already have.
        active.forEach(recorder::enqueue)
    }

    override fun onListenerDisconnected() {
        ListenerConnectionState.set(false)
        shadeClearer.detach(this)
    }

    override fun onDestroy() {
        shadeClearer.detach(this)
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        runHooks { it.onNotificationPosted(sbn) }
        recorder.enqueue(sbn)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        runHooks { it.onNotificationRemoved(sbn) }
    }

    /** A failing hook must never stop capture. */
    private inline fun runHooks(block: (NotificationListenerHook) -> Unit) {
        for (hook in hooks) {
            try {
                block(hook)
            } catch (e: Exception) {
                Log.e(TAG, "Hook ${hook.javaClass.name} failed", e)
            }
        }
    }

    private companion object {
        const val TAG = "NotificationCapture"
    }
}
