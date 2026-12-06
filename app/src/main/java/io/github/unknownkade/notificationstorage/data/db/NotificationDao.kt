package io.github.unknownkade.notificationstorage.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface NotificationDao {

    /** Every entry, newest first. */
    @Query("SELECT * FROM notifications ORDER BY postTime DESC, id DESC")
    fun observeAll(): Flow<List<NotificationEntity>>

    @Query("SELECT * FROM notifications WHERE id = :id")
    fun observeById(id: Long): Flow<NotificationEntity?>

    @Query("SELECT COUNT(*) FROM notifications")
    fun observeCount(): Flow<Int>

    /** Stored notifications per app, labelled with the app name of its latest entry. */
    @Query(
        "SELECT packageName, " +
            "(SELECT n2.appLabel FROM notifications n2 WHERE n2.packageName = n.packageName " +
            "ORDER BY n2.postTime DESC LIMIT 1) AS appLabel, " +
            "COUNT(*) AS notificationCount FROM notifications n GROUP BY packageName",
    )
    fun observeAppCounts(): Flow<List<AppCount>>

    /** The most recently stored row for a notification key, used for dedupe. */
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

    @Query("DELETE FROM notifications WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("SELECT iconPath FROM notifications WHERE packageName = :packageName AND iconPath IS NOT NULL")
    suspend fun iconPathsForPackage(packageName: String): List<String>

    @Query("DELETE FROM notifications WHERE packageName = :packageName")
    suspend fun deleteForPackage(packageName: String): Int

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
