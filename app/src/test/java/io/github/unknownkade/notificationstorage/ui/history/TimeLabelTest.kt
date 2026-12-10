package io.github.unknownkade.notificationstorage.ui.history

import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class TimeLabelTest {
    // Tuesday 8 December 2026, 15:00 UTC.
    private val now = ZonedDateTime.of(2026, 12, 8, 15, 0, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()
    private val minute = 60_000L

    private fun label(ago: Long) = shortTimeLabel(now - ago, now, ZoneOffset.UTC, Locale.US)

    @Test
    fun recentTimesAreMinutesAndHours() {
        assertEquals("now", label(20_000))
        assertEquals("5m", label(5 * minute))
        assertEquals("3h", label(3 * 60 * minute))
    }

    @Test
    fun thisWeekIsAWeekday() {
        assertEquals("Mon", label(30 * 60 * minute))
    }

    @Test
    fun olderIsADate() {
        assertEquals("Nov 30", label(8 * 24 * 60 * minute))
        assertEquals("Dec 1, 2025", label(372 * 24 * 60 * minute))
    }
}
