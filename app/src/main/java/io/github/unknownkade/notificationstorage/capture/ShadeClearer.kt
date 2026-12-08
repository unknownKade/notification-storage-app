package io.github.unknownkade.notificationstorage.capture

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import io.github.unknownkade.notificationstorage.di.ApplicationScope
import java.lang.ref.WeakReference
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The facts about a showing notification that decide whether it may be cleared. Plain values, so tests can build them. */
data class ClearSignals(
    val category: String?,
    val isOngoing: Boolean,
    val isForegroundService: Boolean,
    val isNoClear: Boolean,
    val isBubble: Boolean,
) {
    companion object {
        fun from(sbn: StatusBarNotification): ClearSignals {
            val notification = sbn.notification
            val flags = notification.flags
            return ClearSignals(
                category = notification.category,
                isOngoing = flags and Notification.FLAG_ONGOING_EVENT != 0,
                isForegroundService = flags and Notification.FLAG_FOREGROUND_SERVICE != 0,
                isNoClear = flags and Notification.FLAG_NO_CLEAR != 0,
                isBubble = flags and Notification.FLAG_BUBBLE != 0,
            )
        }
    }
}

/** Which saved notifications must stay in the shade even when clearing is on. */
object ClearRules {
    /** Calls and alarms need the user to act on them; removing them could cost a missed call or alarm. */
    private val KEEP_CATEGORIES = setOf(
        Notification.CATEGORY_CALL,
        Notification.CATEGORY_MISSED_CALL,
        Notification.CATEGORY_ALARM,
    )

    /**
     * Whether a notification may be removed. Ongoing, foreground-service and non-dismissible ones
     * can't be swiped away by the user either; removing a bubble's notification closes the bubble.
     */
    fun canClear(signals: ClearSignals): Boolean = with(signals) {
        !isOngoing && !isForegroundService && !isNoClear && !isBubble && category !in KEEP_CATEGORIES
    }

    /** How many times one notification is cleared before we stop: an app that posts it again on every removal would loop. */
    const val MAX_CLEARS = 3

    /** The window [MAX_CLEARS] counts over. */
    const val LOOP_WINDOW_MS = 10 * 60 * 1000L

    /** True when [clearTimes] (millis, any order) already hold [MAX_CLEARS] clears inside the window ending at [now]. */
    fun isLooping(clearTimes: List<Long>, now: Long): Boolean =
        clearTimes.count { now - it < LOOP_WINDOW_MS } >= MAX_CLEARS
}

/**
 * Removes saved notifications from the system notification shade with
 * [NotificationListenerService.cancelNotification], for the "Clear from notification shade"
 * setting. The recorder calls [clearLater] only for notifications it stored (or had stored).
 *
 * Tap-to-open keeps working: [io.github.unknownkade.notificationstorage.open.LivePendingIntentCache]
 * keeps a notification's PendingIntent after it's removed, so the app keeps it valid until the
 * source app cancels it or our process dies.
 *
 * Removing a notification this way is the same as the user swiping it away: Android sends the
 * app its deleteIntent, and some messaging apps then treat those messages as seen.
 */
@Singleton
class ShadeClearer @Inject constructor(
    @ApplicationScope private val scope: CoroutineScope,
) {
    @Volatile private var service: WeakReference<NotificationListenerService>? = null

    /** Keys we cleared, with when, for the loop guard and for spotting emptied groups. */
    private val clearedAt = HashMap<String, MutableList<Long>>()

    private val serial = Dispatchers.Default.limitedParallelism(1)

    fun attach(listener: NotificationListenerService) {
        service = WeakReference(listener)
    }

    fun detach(listener: NotificationListenerService) {
        if (service?.get() === listener) service = null
    }

    /** The notifications showing now, or none while the listener isn't connected. */
    fun active(): Array<StatusBarNotification> = try {
        service?.get()?.activeNotifications ?: emptyArray()
    } catch (e: SecurityException) {
        emptyArray()
    }

    /**
     * Clears [sbn] after [delayMs], so its heads-up and sound play out first. Nothing happens if
     * by then the user dismissed it or the app replaced it (the new version decides for itself).
     */
    fun clearLater(sbn: StatusBarNotification, delayMs: Long = CLEAR_DELAY_MS) {
        scope.launch(serial) {
            delay(delayMs)
            try {
                clearNow(sbn)
            } catch (e: Exception) {
                Log.w(TAG, "Couldn't clear ${sbn.key}", e)
            }
        }
    }

    /**
     * Removes the notification with [sbnKey] from the shade right away, because the user deleted
     * it from the history. Calls, alarms, bubbles and ongoing notifications stay.
     */
    fun clearDeleted(sbnKey: String) {
        scope.launch(serial) {
            try {
                val listener = service?.get() ?: return@launch
                val showing = listener.getActiveNotifications(arrayOf(sbnKey))?.firstOrNull() ?: return@launch
                if (!ClearRules.canClear(ClearSignals.from(showing))) return@launch
                val now = System.currentTimeMillis()
                clearedAt.getOrPut(sbnKey) { mutableListOf() } += now
                listener.cancelNotification(sbnKey)
                clearEmptiedSummary(listener, showing, now)
            } catch (e: Exception) {
                Log.w(TAG, "Couldn't clear $sbnKey", e)
            }
        }
    }

    private fun clearNow(sbn: StatusBarNotification) {
        val listener = service?.get() ?: return
        val showing = listener.getActiveNotifications(arrayOf(sbn.key))?.firstOrNull() ?: return
        if (showing.postTime != sbn.postTime) return
        if (!ClearRules.canClear(ClearSignals.from(showing))) return

        val now = System.currentTimeMillis()
        val times = clearedAt.getOrPut(sbn.key) { mutableListOf() }
        times.removeAll { now - it >= ClearRules.LOOP_WINDOW_MS }
        if (ClearRules.isLooping(times, now)) {
            if (Log.isLoggable(TAG, Log.DEBUG)) Log.d(TAG, "Leaving ${sbn.key}: the app keeps posting it again")
            return
        }
        times += now
        listener.cancelNotification(sbn.key)
        clearEmptiedSummary(listener, showing, now)
        clearedAt.entries.removeAll { (_, list) -> list.none { now - it < ClearRules.LOOP_WINDOW_MS } }
    }

    /**
     * Summaries aren't saved, so their app's "3 new messages" line would be left behind once every
     * notification under it is cleared. Clear it too when no other child is showing.
     */
    private fun clearEmptiedSummary(listener: NotificationListenerService, child: StatusBarNotification, now: Long) {
        if (child.notification.group == null) return
        val group = listener.activeNotifications.orEmpty().filter {
            it.packageName == child.packageName && it.groupKey == child.groupKey && it.key != child.key
        }
        val summary = group.firstOrNull { it.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0 } ?: return
        // Children we just cleared can still be listed for a moment.
        val othersShowing = group.any {
            it.key != summary.key && clearedAt[it.key]?.any { t -> now - t < RECENT_MS } != true
        }
        if (othersShowing || !ClearRules.canClear(ClearSignals.from(summary))) return
        listener.cancelNotification(summary.key)
    }

    private companion object {
        const val TAG = "ShadeClearer"

        /** Long enough for a heads-up (about 5 s) and a notification sound to finish. */
        const val CLEAR_DELAY_MS = 6_000L

        const val RECENT_MS = 60_000L
    }
}
