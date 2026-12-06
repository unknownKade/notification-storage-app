package io.github.unknownkade.notificationstorage.ui.history

import io.github.unknownkade.notificationstorage.data.db.NotificationEntity

/** An app that has at least one saved notification, for the filter chips. */
data class AppOption(val packageName: String, val label: String)

/** Distinct apps in [entries], sorted by label. */
fun appOptions(entries: List<NotificationEntity>): List<AppOption> =
    entries
        .distinctBy { it.packageName }
        .map { AppOption(it.packageName, it.appLabel.ifBlank { it.packageName }) }
        .sortedBy { it.label.lowercase() }

/**
 * Keeps the entries from [packageName] (all apps when null) that contain every word of [query]
 * in their app name, title, text, big text or sub text, case ignored. Order is kept.
 */
fun filterEntries(
    entries: List<NotificationEntity>,
    query: String,
    packageName: String?,
): List<NotificationEntity> {
    val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return entries.filter { entry ->
        (packageName == null || entry.packageName == packageName) &&
            (words.isEmpty() || searchableText(entry).let { text -> words.all { it in text } })
    }
}

private fun searchableText(entry: NotificationEntity): String =
    listOfNotNull(entry.appLabel, entry.title, entry.text, entry.bigText, entry.subText)
        .joinToString("\n")
        .lowercase()
