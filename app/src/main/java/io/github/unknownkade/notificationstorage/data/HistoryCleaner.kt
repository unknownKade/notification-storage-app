package io.github.unknownkade.notificationstorage.data

import android.util.Log
import io.github.unknownkade.notificationstorage.capture.IconStore
import io.github.unknownkade.notificationstorage.data.db.AppDatabase
import io.github.unknownkade.notificationstorage.data.db.NotificationDao
import io.github.unknownkade.notificationstorage.data.settings.CaptureSettingsRepository
import io.github.unknownkade.notificationstorage.di.ApplicationScope
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** When entries posted before now are due for auto-delete. */
object Retention {
    private const val DAY_MS = 24L * 60 * 60 * 1000

    /** Entries posted before the returned time are deleted, or null when [days] keeps everything. */
    fun cutoff(days: Int, now: Long): Long? = if (days <= 0) null else now - days * DAY_MS
}

/**
 * Deletes stored notifications and their icon files: per app or app type, all, or by
 * auto-delete age. Single entries and per-app or per-type deletes are soft deletes into the
 * cache, purged when the cache retention passes or the user empties the cache.
 */
@Singleton
class HistoryCleaner @Inject constructor(
    private val db: AppDatabase,
    private val dao: NotificationDao,
    private val iconStore: IconStore,
    private val settings: CaptureSettingsRepository,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val mutex = Mutex()

    @Volatile private var lastRetentionRun = 0L

    /**
     * Moves every stored entry of these apps (one app, or all apps of a type) to the cache.
     * They are purged with the rest of the cache.
     */
    suspend fun deleteApps(packageNames: Collection<String>, now: Long = System.currentTimeMillis()): Int {
        if (packageNames.isEmpty()) return 0
        return locked { packageNames.chunked(SQL_IN_CHUNK).sumOf { dao.softDeleteForPackages(it, now) } }
    }

    suspend fun deleteAll(): Int = locked {
        val icons = dao.allIconPaths()
        dao.deleteAll().also { icons.forEach(iconStore::delete) }
    }

    /** Moves one entry out of the history into the cache. [restore] brings it back. */
    suspend fun deleteEntry(id: Long, now: Long = System.currentTimeMillis()): Boolean =
        locked { dao.setDeletedAt(id, now) > 0 }

    /** Puts an entry from the cache back in the history. */
    suspend fun restore(id: Long) = locked { dao.setDeletedAt(id, null) }

    /**
     * Removes every deleted entry for good, with its icon, and compacts the database so the
     * space is given back.
     */
    suspend fun emptyCache(): Int {
        val purged = purgeCache(Long.MAX_VALUE)
        locked {
            val sqlite = db.openHelper.writableDatabase
            sqlite.execSQL("VACUUM")
            sqlite.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }
        }
        return purged
    }

    private suspend fun purgeCache(cutoff: Long): Int = locked {
        val icons = dao.iconPathsDeletedBefore(cutoff)
        dao.purgeDeletedBefore(cutoff).also { icons.forEach(iconStore::delete) }
    }

    /** Applies the auto-delete and cache settings now. */
    suspend fun applyRetention(now: Long = System.currentTimeMillis()): Int {
        lastRetentionRun = now
        val current = settings.current()
        val purged = Retention.cutoff(current.effectiveCacheDays, now)?.let { purgeCache(it) } ?: 0
        val cutoff = Retention.cutoff(current.retentionDays, now) ?: return purged
        return purged + locked {
            val icons = dao.iconPathsOlderThan(cutoff)
            dao.deleteOlderThan(cutoff).also { icons.forEach(iconStore::delete) }
        }
    }

    /**
     * Runs auto-delete in the background if it hasn't run in the last few hours. Called on app
     * start and after captures, so old entries go without a scheduled job.
     */
    fun applyRetentionIfDue() {
        if (System.currentTimeMillis() - lastRetentionRun < RETENTION_INTERVAL_MS) return
        scope.launch {
            try {
                val deleted = applyRetention()
                if (deleted > 0) Log.i(TAG, "Auto-deleted $deleted old or cached notifications")
            } catch (e: Exception) {
                Log.e(TAG, "Auto-delete failed", e)
            }
        }
    }

    private suspend fun <T> locked(block: suspend () -> T): T =
        withContext(Dispatchers.IO) { mutex.withLock { block() } }

    private companion object {
        const val TAG = "HistoryCleaner"
        const val RETENTION_INTERVAL_MS = 6L * 60 * 60 * 1000

        /** Stays under SQLite's limit on bound parameters. */
        const val SQL_IN_CHUNK = 500
    }
}
