package io.github.unknownkade.notificationstorage.capture

import android.service.notification.StatusBarNotification

/**
 * Lets features observe the listener service without editing it, such as the live
 * PendingIntent cache. Contribute an implementation with `@Binds @IntoSet` in a Hilt module.
 *
 * Every callback runs synchronously on the service's main thread, before capture is queued,
 * so implementations must be quick and must not do I/O.
 */
interface NotificationListenerHook {
    /** The listener (re)connected. [active] holds the notifications currently showing. */
    fun onListenerConnected(active: Array<StatusBarNotification>) {}

    fun onNotificationPosted(sbn: StatusBarNotification) {}

    fun onNotificationRemoved(sbn: StatusBarNotification) {}
}
