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

val ALL_MIGRATIONS = arrayOf(MIGRATION_1_2)
