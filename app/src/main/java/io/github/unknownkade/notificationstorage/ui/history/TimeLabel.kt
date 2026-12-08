package io.github.unknownkade.notificationstorage.ui.history

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/**
 * A short time for a card, as in the design: "now", "5m", "3h", a weekday within the last
 * week ("Mon"), then a date ("Nov 30", with the year when it isn't this year).
 */
fun shortTimeLabel(
    postTime: Long,
    now: Long,
    zone: ZoneId = ZoneId.systemDefault(),
    locale: Locale = Locale.getDefault(),
): String {
    val minutes = (now - postTime) / 60_000
    if (minutes < 1) return "now"
    if (minutes < 60) return "${minutes}m"
    if (minutes < 24 * 60) return "${minutes / 60}h"
    val posted = Instant.ofEpochMilli(postTime).atZone(zone)
    val today = Instant.ofEpochMilli(now).atZone(zone)
    if (minutes < 6 * 24 * 60) return posted.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
    val pattern = if (posted.year == today.year) "MMM d" else "MMM d, yyyy"
    return posted.format(DateTimeFormatter.ofPattern(pattern, locale))
}
