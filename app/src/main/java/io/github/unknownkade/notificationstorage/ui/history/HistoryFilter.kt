package io.github.unknownkade.notificationstorage.ui.history

import io.github.unknownkade.notificationstorage.data.db.NotificationEntity
import java.util.Calendar
import java.util.TimeZone

/** An app that has at least one saved notification, for the filter chips. */
data class AppOption(val packageName: String, val label: String)

/** Which part of the history the list shows: everything, starred entries, or one folder. */
sealed interface HistoryCollection {
    data object All : HistoryCollection
    data object Starred : HistoryCollection
    data class Folder(val id: Long) : HistoryCollection
}

/** The order of the history list. */
enum class SortOrder(val label: String) {
    NEWEST("Newest first"),
    OLDEST("Oldest first"),
    APP("App name"),
}

/** How far back the history list goes. */
enum class DateRange(val label: String) {
    ALL("Any time"),
    TODAY("Today"),
    WEEK("Last 7 days"),
    MONTH("Last 30 days"),
}

/** Sort and filter choices for the history list, on top of search, app and collection. */
data class ListOptions(
    val sort: SortOrder = SortOrder.NEWEST,
    val dateRange: DateRange = DateRange.ALL,
    val unreadOnly: Boolean = false,
) {
    /** True when anything narrows the list; sorting alone doesn't. */
    val filtering: Boolean get() = dateRange != DateRange.ALL || unreadOnly
}

/** Entries posted at or after the returned time are in [range], or null for any time. */
fun DateRange.since(now: Long, timeZone: TimeZone = TimeZone.getDefault()): Long? = when (this) {
    DateRange.ALL -> null
    DateRange.TODAY -> Calendar.getInstance(timeZone).apply {
        timeInMillis = now
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    DateRange.WEEK -> now - 7 * DAY_MS
    DateRange.MONTH -> now - 30 * DAY_MS
}

private const val DAY_MS = 24L * 60 * 60 * 1000

/**
 * Applies [options] to [entries], which come newest first: drops entries outside the date
 * range or already read when asked, then sorts.
 */
fun applyListOptions(
    entries: List<NotificationEntity>,
    options: ListOptions,
    now: Long,
    timeZone: TimeZone = TimeZone.getDefault(),
): List<NotificationEntity> {
    val since = options.dateRange.since(now, timeZone)
    val kept = if (!options.filtering) {
        entries
    } else {
        entries.filter { (since == null || it.postTime >= since) && (!options.unreadOnly || !it.isRead) }
    }
    return when (options.sort) {
        SortOrder.NEWEST -> kept
        SortOrder.OLDEST -> kept.sortedWith(compareBy<NotificationEntity> { it.postTime }.thenBy { it.id })
        SortOrder.APP -> kept.sortedWith(
            compareBy<NotificationEntity, String>(String.CASE_INSENSITIVE_ORDER) { it.appLabel.ifBlank { it.packageName } }
                .thenByDescending { it.postTime }
                .thenByDescending { it.id },
        )
    }
}

/** Distinct apps in [entries], sorted by label. */
fun appOptions(entries: List<NotificationEntity>): List<AppOption> =
    entries
        .distinctBy { it.packageName }
        .map { AppOption(it.packageName, it.appLabel.ifBlank { it.packageName }) }
        .sortedBy { it.label.lowercase() }

/**
 * Keeps the entries in [collection] from [packageName] (all apps when null) that contain every
 * word of [query] in their app name, title, text, big text or sub text, case ignored. Order is kept.
 */
fun filterEntries(
    entries: List<NotificationEntity>,
    query: String,
    packageName: String?,
    collection: HistoryCollection = HistoryCollection.All,
): List<NotificationEntity> {
    val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return entries.filter { entry ->
        entry.isIn(collection) &&
            (packageName == null || entry.packageName == packageName) &&
            (words.isEmpty() || searchableText(entry).let { text -> words.all { it in text } })
    }
}

/**
 * The folder [collection] names if it still exists among [folderIds], otherwise [HistoryCollection.All],
 * so deleting the folder being viewed goes back to everything.
 */
fun validCollection(collection: HistoryCollection, folderIds: Set<Long>): HistoryCollection =
    if (collection is HistoryCollection.Folder && collection.id !in folderIds) HistoryCollection.All else collection

/** A folder name as typed, trimmed and cut to a sensible length, or null if blank. */
fun cleanFolderName(name: String): String? =
    name.trim().replace(Regex("\\s+"), " ").take(MAX_FOLDER_NAME).takeIf { it.isNotEmpty() }

private const val MAX_FOLDER_NAME = 40

private fun NotificationEntity.isIn(collection: HistoryCollection): Boolean = when (collection) {
    HistoryCollection.All -> true
    HistoryCollection.Starred -> isFavorite
    is HistoryCollection.Folder -> folderId == collection.id
}

private fun searchableText(entry: NotificationEntity): String =
    listOfNotNull(entry.appLabel, entry.title, entry.text, entry.bigText, entry.subText)
        .joinToString("\n")
        .lowercase()
