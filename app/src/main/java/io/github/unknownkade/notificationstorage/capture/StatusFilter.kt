package io.github.unknownkade.notificationstorage.capture

import android.app.Notification
import android.service.notification.StatusBarNotification

/** Why a notification was left out of the history. */
enum class SkipReason {
    /** Ongoing or foreground-service notification: players, navigation, timers, "X is running". */
    Ongoing,

    /** Live-status categories that stay up while something happens (navigation, stopwatch...). */
    LiveStatus,

    /** Media player controls, including paused players that are no longer ongoing. */
    Media,

    /** Progress bars: downloads, uploads, installs, backups. */
    Progress,

    /** Battery and charging notices, from any app. */
    Battery,

    /** Android's own status notices: USB, USB debugging, apps running in the background. */
    SystemStatus,

    /** Group summaries ("3 new messages") that repeat the notifications under them. */
    GroupSummary,
}

/** The facts about a posted notification that [StatusFilter] looks at. Plain values, so tests can build them. */
data class StatusSignals(
    val packageName: String,
    val channelId: String?,
    val category: String?,
    val isOngoing: Boolean,
    val isForegroundService: Boolean,
    val isGroupSummary: Boolean,
    val hasProgressBar: Boolean,
    val isMediaStyle: Boolean,
) {
    companion object {
        private const val PROGRESS_STYLE = "android.app.Notification\$ProgressStyle"
        private const val MEDIA_STYLE_SUFFIX = "MediaStyle"

        fun from(sbn: StatusBarNotification): StatusSignals {
            val notification = sbn.notification
            val extras = notification.extras
            val flags = notification.flags
            val template = extras.getString(Notification.EXTRA_TEMPLATE)
            return StatusSignals(
                packageName = sbn.packageName,
                channelId = notification.channelId,
                category = notification.category,
                isOngoing = flags and Notification.FLAG_ONGOING_EVENT != 0,
                isForegroundService = flags and Notification.FLAG_FOREGROUND_SERVICE != 0,
                isGroupSummary = flags and Notification.FLAG_GROUP_SUMMARY != 0,
                hasProgressBar = template == PROGRESS_STYLE ||
                    extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0) > 0 ||
                    extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false),
                isMediaStyle = template?.endsWith(MEDIA_STYLE_SUFFIX) == true ||
                    extras.containsKey(Notification.EXTRA_MEDIA_SESSION),
            )
        }
    }
}

/**
 * Leaves status notifications out of the history: they describe what the phone or an app is
 * doing right now, not something someone sent, and many update every second.
 */
object StatusFilter {

    /** Android itself (system_server) and System UI. */
    private val SYSTEM_PACKAGES = setOf("android", "com.android.systemui")

    /**
     * Channels of [SYSTEM_PACKAGES] that only carry status. Ids from AOSP
     * `SystemNotificationChannels` (android) and SystemUI's `NotificationChannels`.
     */
    private val SYSTEM_STATUS_CHANNELS = setOf(
        "USB",
        "FOREGROUND_SERVICE",
        "DEVELOPER",
        "DEVELOPER_IMPORTANT",
        "ABUSIVE_BACKGROUND_APPS",
        "HEAVY_WEIGHT_APP",
        "screen_record",
    )

    /** SystemUI's battery channel ("BAT"): low battery, battery saver. */
    private const val SYSTEMUI_BATTERY_CHANNEL = "BAT"

    /** A channel id with one of these in it is about the battery, in any app. */
    private val BATTERY_CHANNEL_WORDS = listOf("battery", "charg", "power_save", "powersave")

    private val LIVE_STATUS_CATEGORIES = setOf(
        Notification.CATEGORY_NAVIGATION,
        Notification.CATEGORY_STOPWATCH,
        Notification.CATEGORY_LOCATION_SHARING,
        Notification.CATEGORY_WORKOUT,
        Notification.CATEGORY_SERVICE,
    )

    /**
     * The reason to skip this notification, or null to store it.
     *
     * @param ignoreOngoing the global or per-app "ignore ongoing" setting. Only the ongoing and
     *   foreground-service check follows it; the other kinds are always skipped.
     */
    fun skipReason(signals: StatusSignals, ignoreOngoing: Boolean): SkipReason? = with(signals) {
        val channel = channelId.orEmpty()
        val system = packageName in SYSTEM_PACKAGES
        when {
            isGroupSummary -> SkipReason.GroupSummary
            system && channel in SYSTEM_STATUS_CHANNELS -> SkipReason.SystemStatus
            isBatteryChannel(channel, system, packageName) -> SkipReason.Battery
            isMediaStyle || category == Notification.CATEGORY_TRANSPORT -> SkipReason.Media
            hasProgressBar || category == Notification.CATEGORY_PROGRESS -> SkipReason.Progress
            category in LIVE_STATUS_CATEGORIES -> SkipReason.LiveStatus
            ignoreOngoing && (isOngoing || isForegroundService) -> SkipReason.Ongoing
            else -> null
        }
    }

    private fun isBatteryChannel(channel: String, system: Boolean, packageName: String): Boolean {
        if (packageName == "com.android.systemui" && channel == SYSTEMUI_BATTERY_CHANNEL) return true
        if (channel.isEmpty()) return false
        val lower = channel.lowercase()
        // System packages also name battery channels things like "low_power".
        if (system && "power" in lower) return true
        return BATTERY_CHANNEL_WORDS.any { it in lower }
    }
}
