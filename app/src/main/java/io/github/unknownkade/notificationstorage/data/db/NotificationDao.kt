package io.github.unknownkade.notificationstorage.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** What the cache of deleted entries holds. */
data class CacheStats(val count: Int = 0, val textBytes: Long = 0)

@Dao
interface NotificationDao {

    /** Every entry in the history (deleted ones excepted), newest first. */
    @Query("SELECT * FROM notifications WHERE deletedAt IS NULL ORDER BY postTime DESC, id DESC")
    fun observeAll(): Flow<List<NotificationEntity>>

    @Query("SELECT * FROM notifications WHERE id = :id")
    fun observeById(id: Long): Flow<NotificationEntity?>

    @Query("SELECT COUNT(*) FROM notifications WHERE deletedAt IS NULL")
    fun observeCount(): Flow<Int>

    /** How many deleted entries the cache holds, and roughly how many bytes of text they keep. */
    @Query(
        "SELECT COUNT(*) AS count, COALESCE(SUM(" +
            "COALESCE(LENGTH(title), 0) + COALESCE(LENGTH(text), 0) + COALESCE(LENGTH(bigText), 0) + " +
            "COALESCE(LENGTH(subText), 0) + COALESCE(LENGTH(messagesJson), 0) + LENGTH(rawExtrasJson)" +
            "), 0) AS textBytes FROM notifications WHERE deletedAt IS NOT NULL",
    )
    fun observeCacheStats(): Flow<CacheStats>

    /** Stored notifications per app, labelled with the app name of its latest entry. */
    @Query(
        "SELECT packageName, " +
            "(SELECT n2.appLabel FROM notifications n2 WHERE n2.packageName = n.packageName " +
            "ORDER BY n2.postTime DESC LIMIT 1) AS appLabel, " +
            "COUNT(*) AS notificationCount FROM notifications n WHERE deletedAt IS NULL GROUP BY packageName",
    )
    fun observeAppCounts(): Flow<List<AppCount>>

    /**
     * The most recently stored row for a notification key, used for dedupe. Deleted rows count:
     * a repost with the same content stays deleted, a changed one comes back to the history.
     */
    @Query("SELECT * FROM notifications WHERE sbnKey = :sbnKey ORDER BY id DESC LIMIT 1")
    suspend fun latestForKey(sbnKey: String): NotificationEntity?

    @Insert
    suspend fun insert(entity: NotificationEntity): Long

    @Update
    suspend fun update(entity: NotificationEntity)

    @Query("UPDATE notifications SET lastOpenStrategy = :strategy WHERE id = :id")
    suspend fun updateOpenStrategy(id: Long, strategy: OpenStrategy?)

    @Query("UPDATE notifications SET isRead = :isRead WHERE id = :id")
    suspend fun setRead(id: Long, isRead: Boolean)

    @Query("UPDATE notifications SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("UPDATE notifications SET folderId = :folderId WHERE id = :id")
    suspend fun setFolder(id: Long, folderId: Long?)

    /** Takes every entry out of a folder that is being deleted. */
    @Query("UPDATE notifications SET folderId = NULL WHERE folderId = :folderId")
    suspend fun clearFolder(folderId: Long)

    /** Soft delete: moves the entry to the cache, or back to the history when [deletedAt] is null. */
    @Query("UPDATE notifications SET deletedAt = :deletedAt WHERE id = :id")
    suspend fun setDeletedAt(id: Long, deletedAt: Long?): Int

    /** Icons of the entries [purgeDeletedBefore] removes. */
    @Query("SELECT iconPath FROM notifications WHERE deletedAt IS NOT NULL AND deletedAt < :cutoff AND iconPath IS NOT NULL")
    suspend fun iconPathsDeletedBefore(cutoff: Long): List<String>

    /** Empties the cache of entries deleted before [cutoff], for good. */
    @Query("DELETE FROM notifications WHERE deletedAt IS NOT NULL AND deletedAt < :cutoff")
    suspend fun purgeDeletedBefore(cutoff: Long): Int

    /**
     * Soft delete for every stored entry of these apps: they move to the cache, where they can
     * be restored until the cache is emptied.
     */
    @Query("UPDATE notifications SET deletedAt = :deletedAt WHERE packageName IN (:packageNames) AND deletedAt IS NULL")
    suspend fun softDeleteForPackages(packageNames: List<String>, deletedAt: Long): Int

    @Query("SELECT iconPath FROM notifications WHERE iconPath IS NOT NULL")
    suspend fun allIconPaths(): List<String>

    @Query("DELETE FROM notifications")
    suspend fun deleteAll(): Int

    /** Icons of the entries [deleteOlderThan] removes. */
    @Query("SELECT iconPath FROM notifications WHERE postTime < :cutoff AND isFavorite = 0 AND iconPath IS NOT NULL")
    suspend fun iconPathsOlderThan(cutoff: Long): List<String>

    /** Auto-delete: removes entries posted before [cutoff], except favorites. */
    @Query("DELETE FROM notifications WHERE postTime < :cutoff AND isFavorite = 0")
    suspend fun deleteOlderThan(cutoff: Long): Int
}
