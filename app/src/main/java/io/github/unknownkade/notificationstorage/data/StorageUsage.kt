package io.github.unknownkade.notificationstorage.data

import android.app.usage.StorageStatsManager
import android.content.Context
import android.os.Process
import android.os.storage.StorageManager
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.unknownkade.notificationstorage.data.db.AppDatabase
import io.github.unknownkade.notificationstorage.data.db.NotificationDao
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** How much space the app takes up on the phone, in bytes. */
data class StorageBreakdown(
    /** Everything: the app itself, its data and its cache. */
    val total: Long,
    /** The notification database, including its write-ahead log. */
    val database: Long,
    /** Saved notification icons. */
    val icons: Long,
    /** Roughly what the deleted entries in the cache take up: their text and icons. */
    val cache: Long,
)

/** Measures [StorageBreakdown]. Call off the main thread. */
@Singleton
class StorageUsage @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: NotificationDao,
) {
    suspend fun measure(cacheTextBytes: Long): StorageBreakdown {
        val dbFile = context.getDatabasePath(AppDatabase.FILE_NAME)
        val database = listOf("", "-wal", "-shm", "-journal")
            .sumOf { File(dbFile.path + it).lengthOrZero() }
        val icons = sizeOf(File(context.filesDir, "icons"))
        val cachedIcons = dao.iconPathsDeletedBefore(Long.MAX_VALUE).sumOf { File(it).lengthOrZero() }
        return StorageBreakdown(
            total = systemTotal() ?: (sizeOf(context.dataDir) + apkSize()),
            database = database,
            icons = icons,
            cache = cacheTextBytes + cachedIcons,
        )
    }

    /** The same total Android shows in the app's storage settings, or null if unavailable. */
    private fun systemTotal(): Long? = try {
        val stats = context.getSystemService(StorageStatsManager::class.java)
            .queryStatsForUid(StorageManager.UUID_DEFAULT, Process.myUid())
        stats.appBytes + stats.dataBytes + stats.cacheBytes
    } catch (e: Exception) {
        Log.w(TAG, "Couldn't read storage stats", e)
        null
    }

    private fun apkSize(): Long = File(context.applicationInfo.sourceDir).lengthOrZero()

    private fun sizeOf(dir: File): Long =
        dir.walkTopDown().onFail { _, _ -> }.filter { it.isFile }.sumOf { it.lengthOrZero() }

    private fun File.lengthOrZero(): Long = if (isFile) length() else 0L

    private companion object {
        const val TAG = "StorageUsage"
    }
}

/** A byte count as people read it, such as "12.3 MB". */
fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val units = listOf("KB", "MB", "GB")
    var value = bytes / 1024.0
    var unit = 0
    while (value >= 1024 && unit < units.lastIndex) {
        value /= 1024
        unit++
    }
    return if (value >= 100) "%.0f %s".format(value, units[unit]) else "%.1f %s".format(value, units[unit])
}
