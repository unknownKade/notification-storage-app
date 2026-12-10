package io.github.unknownkade.notificationstorage.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [NotificationEntity::class, AppRuleEntity::class, FolderEntity::class],
    version = AppDatabase.VERSION,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun notificationDao(): NotificationDao
    abstract fun appRuleDao(): AppRuleDao
    abstract fun folderDao(): FolderDao

    companion object {
        /**
         * Bump this for every schema change and add a matching Migration to ALL_MIGRATIONS.
         * There is deliberately no destructive fallback: a missing migration crashes on open
         * instead of silently deleting the user's history. MigrationChainTest guards this.
         */
        const val VERSION = 3
        const val FILE_NAME = "notifications.db"
    }
}
