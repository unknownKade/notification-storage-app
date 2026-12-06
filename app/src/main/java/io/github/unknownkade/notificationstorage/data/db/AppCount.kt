package io.github.unknownkade.notificationstorage.data.db

/** How many notifications are stored for one app. */
data class AppCount(
    val packageName: String,
    val appLabel: String,
    val notificationCount: Int,
)
