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

/** The order of the history list: by time or by app name, either way round. */
enum class SortOrder(val label: String, val byName: Boolean) {
    NEWEST("Newest", byName = false),
    OLDEST("Oldest", byName = false),
    NAME_AZ("A–Z", byName = true),
    NAME_ZA("Z–A", byName = true),
    ;

    /** The same key the other way round. */
    fun reversed(): SortOrder = when (this) {
        NEWEST -> OLDEST
        OLDEST -> NEWEST
        NAME_AZ -> NAME_ZA
        NAME_ZA -> NAME_AZ
    }

    /** The default direction of time ([byName] false) or name ([byName] true). */
    companion object {
        fun of(byName: Boolean): SortOrder = if (byName) NAME_AZ else NEWEST
    }
}

/** Sort and filter choices for the history list, on top of search and collection. */
data class ListOptions(
    val sort: SortOrder = SortOrder.NEWEST,
    val unreadOnly: Boolean = false,
) {
    /** True when anything narrows the list; sorting alone doesn't. */
    val filtering: Boolean get() = unreadOnly

    /** True when anything differs from the defaults, for the dot on the filter button. */
    val changed: Boolean get() = this != ListOptions()
}

/** Applies [options] to [entries], which come newest first: drops read entries when asked, then sorts. */
fun applyListOptions(entries: List<NotificationEntity>, options: ListOptions): List<NotificationEntity> {
    val kept = if (options.unreadOnly) entries.filter { !it.isRead } else entries
    val byName = compareBy<NotificationEntity, String>(String.CASE_INSENSITIVE_ORDER) { it.appLabel.ifBlank { it.packageName } }
    return when (options.sort) {
        SortOrder.NEWEST -> kept
        SortOrder.OLDEST -> kept.sortedWith(compareBy<NotificationEntity> { it.postTime }.thenBy { it.id })
        SortOrder.NAME_AZ -> kept.sortedWith(byName.thenByDescending { it.postTime }.thenByDescending { it.id })
        SortOrder.NAME_ZA -> kept.sortedWith(byName.reversed().thenByDescending { it.postTime }.thenByDescending { it.id })
    }
}

/**
 * Same-app notifications in a row, newest first. The first entry is the card on top; the
 * rest stack behind it. A single entry is a stack of one.
 */
data class EntryStack(val entries: List<NotificationEntity>) {
    val head: NotificationEntity get() = entries.first()
    val members: List<NotificationEntity> get() = entries.drop(1)

    /**
     * Stays the same while new notifications land on top of the stack, so whether it's
     * folded survives them.
     */
    val key: Long get() = entries.last().id
}

/**
 * Groups runs of entries from the same app into stacks when [stack] is true; otherwise each
 * entry is a stack of one. Order is kept.
 */
fun stackEntries(entries: List<NotificationEntity>, stack: Boolean): List<EntryStack> {
    if (!stack) return entries.map { EntryStack(listOf(it)) }
    val stacks = ArrayList<EntryStack>()
    var run = ArrayList<NotificationEntity>()
    entries.forEach { entry ->
        if (run.isNotEmpty() && run.last().packageName != entry.packageName) {
            stacks += EntryStack(run)
            run = ArrayList()
        }
        run += entry
    }
    if (run.isNotEmpty()) stacks += EntryStack(run)
    return stacks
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
