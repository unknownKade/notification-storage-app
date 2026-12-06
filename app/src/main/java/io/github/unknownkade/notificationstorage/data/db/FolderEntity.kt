package io.github.unknownkade.notificationstorage.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/** A folder the user made to sort saved notifications into. See [NotificationEntity.folderId]. */
@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long,
)
