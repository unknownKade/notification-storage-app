package io.github.unknownkade.notificationstorage.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Version 2 replaces `app_rules.excluded` with the nullable `tracked` override. SQLite can't
 * drop a column in place on every version we support, so the small table is rebuilt.
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `app_rules_new` (`packageName` TEXT NOT NULL, " +
                "`tracked` INTEGER, `ignoreOngoing` INTEGER, `keywordRulesJson` TEXT, " +
                "PRIMARY KEY(`packageName`))",
        )
        db.execSQL(
            "INSERT INTO `app_rules_new` (`packageName`, `tracked`, `ignoreOngoing`, `keywordRulesJson`) " +
                "SELECT `packageName`, CASE WHEN `excluded` = 1 THEN 0 ELSE NULL END, " +
                "`ignoreOngoing`, `keywordRulesJson` FROM `app_rules`",
        )
        db.execSQL("DROP TABLE `app_rules`")
        db.execSQL("ALTER TABLE `app_rules_new` RENAME TO `app_rules`")
    }
}

/**
 * Version 3 adds user folders and `notifications.folderId`. Existing entries keep everything
 * and start in no folder.
 */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `folders` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)",
        )
        db.execSQL("ALTER TABLE `notifications` ADD COLUMN `folderId` INTEGER")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_notifications_folderId` ON `notifications` (`folderId`)")
    }
}

/**
 * Version 4 adds `notifications.deletedAt` for soft deletes. Existing entries stay in the
 * history (null).
 */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `notifications` ADD COLUMN `deletedAt` INTEGER")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_notifications_deletedAt` ON `notifications` (`deletedAt`)")
    }
}

/**
 * Version 5 adds `app_rules.clearFromShade`, each app's clear-from-shade override. Existing
 * apps follow their type (null).
 */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `app_rules` ADD COLUMN `clearFromShade` INTEGER")
    }
}

val ALL_MIGRATIONS = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
