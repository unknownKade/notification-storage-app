package io.github.unknownkade.notificationstorage.ui.history

import io.github.unknownkade.notificationstorage.data.db.NotificationEntity

/** An app that has at least one saved notification, for the filter chips. */
data class AppOption(val packageName: String, val label: String)

/** Which part of the history the list shows: everything, starred entries, or one folder. */
sealed interface HistoryCollection {
    data object All : HistoryCollection
    data object Starred : HistoryCollection
    data class Folder(val id: Long) : HistoryCollection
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
