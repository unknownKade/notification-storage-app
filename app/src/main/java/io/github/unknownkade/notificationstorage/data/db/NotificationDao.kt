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
}
