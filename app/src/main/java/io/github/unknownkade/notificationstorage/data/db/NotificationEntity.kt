package io.github.unknownkade.notificationstorage.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One captured notification. Columns follow the spec's data model (section 4).
 *
 * The same [sbnKey] can appear in several rows when the "keep every update" setting is on;
 * by default the latest version replaces the earlier one.
 */
@Entity(
    tableName = "notifications",
    indices = [
        Index("sbnKey"),
        Index("packageName"),
        Index("postTime"),
        Index("folderId"),
        Index("deletedAt"),
    ],
)
data class NotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sbnKey: String,
    val packageName: String,
    val appLabel: String,
    val title: String?,
    val text: String?,
    val bigText: String?,
    val subText: String?,
    /** JSON array of MessagingStyle messages: `[{"sender":..,"text":..,"timestamp":..}]`, or null. */
    val messagesJson: String?,
    /** `StatusBarNotification.postTime`, epoch millis. */
    val postTime: Long,
    val channelId: String?,
    val category: String?,
    /** Every key and value of `Notification.extras`, serialized by [io.github.unknownkade.notificationstorage.capture.ExtrasJson]. */
    val rawExtrasJson: String,
    /** Absolute path of the saved icon or large image, or null. */
    val iconPath: String?,
    val contentHash: String,
    @ColumnInfo(defaultValue = "0") val isRead: Boolean = false,
    @ColumnInfo(defaultValue = "0") val isFavorite: Boolean = false,
    val extractedUrl: String? = null,
    /** The tap-to-open strategy that last worked for this entry, or null if never opened. */
    val lastOpenStrategy: OpenStrategy? = null,
    /** The [FolderEntity] the user moved this entry to, or null for none. */
    val folderId: Long? = null,
    /**
     * When the user deleted this entry, epoch millis, or null if it's in the history. Deleted
     * entries stay in the cache, out of the list, until the cache retention passes or the user
     * empties the cache.
     */
    val deletedAt: Long? = null,
)

/** Steps of the tap-to-open chain (spec section 3), in the order they are tried. */
enum class OpenStrategy {
    /** The live PendingIntent held in memory. Badge: "Exact". */
    LIVE_PENDING_INTENT,

    /** A per-app adapter rebuilt the deep link. */
    ADAPTER,

    /** A URL extracted from the text or extras. Badge: "Link". */
    URL,

    /** Launched the app with its launcher intent. Badge: "Opens app". */
    LAUNCH_APP,
}
