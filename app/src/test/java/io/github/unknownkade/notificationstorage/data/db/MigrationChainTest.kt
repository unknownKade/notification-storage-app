package io.github.unknownkade.notificationstorage.data.db

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The database has no destructive fallback, so every schema version must be reachable from
 * version 1 through ALL_MIGRATIONS. If this fails after bumping AppDatabase.VERSION, add the
 * missing Migration instead of letting Room wipe stored notifications.
 */
class MigrationChainTest {

    @Test
    fun migrationsLeadFromFirstVersionToCurrentWithoutGaps() {
        var version = 1
        for (migration in ALL_MIGRATIONS.sortedBy { it.startVersion }) {
            assertEquals("Migration out of sequence", version, migration.startVersion)
            assertEquals("Migrations must step one version at a time", version + 1, migration.endVersion)
            version = migration.endVersion
        }
        assertEquals("No migration reaches AppDatabase.VERSION", AppDatabase.VERSION, version)
    }
}
