package io.github.unknownkade.notificationstorage.data

import android.util.Log
import io.github.unknownkade.notificationstorage.capture.IconStore
import io.github.unknownkade.notificationstorage.data.db.NotificationDao
import io.github.unknownkade.notificationstorage.data.db.NotificationEntity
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

/** Deletes stored notifications and their icon files: per app, all, or by auto-delete age. */
@Singleton
class HistoryCleaner @Inject constructor(
    private val dao: NotificationDao,
    private val iconStore: IconStore,
    private val settings: CaptureSettingsRepository,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val mutex = Mutex()

    @Volatile private var lastRetentionRun = 0L

    suspend fun deleteApp(packageName: String): Int = locked {
        val icons = dao.iconPathsForPackage(packageName)
        dao.deleteForPackage(packageName).also { icons.forEach(iconStore::delete) }
    }

    suspend fun deleteAll(): Int = locked {
        val icons = dao.allIconPaths()
        dao.deleteAll().also { icons.forEach(iconStore::delete) }
    }

    /**
     * Removes one entry but keeps its icon file, so [restore] can bring it back. Call
     * [discardIcon] once the removal is final.
     */
    suspend fun deleteEntry(id: Long): Boolean = locked { dao.deleteById(id) > 0 }

    /** Puts back an entry removed by [deleteEntry], with the same id. */
    suspend fun restore(entry: NotificationEntity) = locked { dao.insert(entry) }

    fun discardIcon(path: String?) = iconStore.delete(path)

    /** Applies the auto-delete setting now. */
    suspend fun applyRetention(now: Long = System.currentTimeMillis()): Int {
        lastRetentionRun = now
        val cutoff = Retention.cutoff(settings.current().retentionDays, now) ?: return 0
        return locked {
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
                if (deleted > 0) Log.i(TAG, "Auto-deleted $deleted old notifications")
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
    }
}
