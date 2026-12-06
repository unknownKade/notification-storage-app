package io.github.unknownkade.notificationstorage

import io.github.unknownkade.notificationstorage.data.db.NotificationEntity

fun testEntry(
    id: Long = 1,
    packageName: String = "com.example.chat",
    appLabel: String = "Chat",
    title: String? = "Title",
    text: String? = "Text",
    bigText: String? = null,
    subText: String? = null,
) = NotificationEntity(
    id = id,
    sbnKey = "0|$packageName|$id|null|10001",
    packageName = packageName,
    appLabel = appLabel,
    title = title,
    text = text,
    bigText = bigText,
    subText = subText,
    messagesJson = null,
    postTime = 1_000L * id,
    channelId = null,
    category = null,
    rawExtrasJson = "{}",
    iconPath = null,
    contentHash = "hash$id",
)
