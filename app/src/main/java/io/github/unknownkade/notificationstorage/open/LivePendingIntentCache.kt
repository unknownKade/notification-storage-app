package io.github.unknownkade.notificationstorage.open

import android.app.PendingIntent
import android.service.notification.StatusBarNotification
import io.github.unknownkade.notificationstorage.capture.NotificationListenerHook
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Step 1 of the tap-to-open chain (spec section 3.1): the `contentIntent` of every notification
 * we've seen since the process started, keyed by `sbn.key`.
 *
 * Entries are kept when a notification is dismissed, because its PendingIntent stays valid until
 * the source app cancels it, the device reboots, or our process dies. A stale entry is detected
 * only when sending it throws [PendingIntent.CanceledException]; the opener then drops it.
 *
 * Known risk: an app that reuses one PendingIntent with `FLAG_UPDATE_CURRENT` makes an old
 * entry open newer content. That can't be detected from outside.
 */
@Singleton
class LivePendingIntentCache @Inject constructor() : NotificationListenerHook {

    private val intents = ConcurrentHashMap<String, PendingIntent>()

    fun get(sbnKey: String): PendingIntent? = intents[sbnKey]

    fun contains(sbnKey: String): Boolean = intents.containsKey(sbnKey)

    fun remove(sbnKey: String) {
        intents.remove(sbnKey)
    }

    override fun onListenerConnected(active: Array<StatusBarNotification>) {
        active.forEach(::put)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        put(sbn)
    }

    // onNotificationRemoved is deliberately not overridden: see the class comment.

    private fun put(sbn: StatusBarNotification) {
        val intent = sbn.notification?.contentIntent
        if (intent != null) {
            intents[sbn.key] = intent
        } else {
            // An update without a tap action replaces whatever the earlier version opened.
            intents.remove(sbn.key)
        }
    }
}
