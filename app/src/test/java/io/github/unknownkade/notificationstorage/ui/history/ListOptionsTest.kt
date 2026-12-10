package io.github.unknownkade.notificationstorage.ui.history

import io.github.unknownkade.notificationstorage.testEntry
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ListOptionsTest {
    private val utc = TimeZone.getTimeZone("UTC")
    private val day = 24L * 60 * 60 * 1000
    private val now = 100 * day + 15L * 60 * 60 * 1000 // 15:00 on day 100

    private val chat = testEntry(id = 1, appLabel = "Chat").copy(postTime = now - 1_000)
    private val bank = testEntry(id = 2, packageName = "com.example.bank", appLabel = "bank").copy(postTime = now - 2 * day, isRead = true)
    private val alarm = testEntry(id = 3, packageName = "com.example.alarm", appLabel = "Alarm").copy(postTime = now - 20 * day)
    private val newestFirst = listOf(chat, bank, alarm)

    @Test
    fun defaultsKeepEverythingInOrder() {
        assertEquals(newestFirst, applyListOptions(newestFirst, ListOptions(), now, utc))
    }

    @Test
    fun oldestFirstReverses() {
        assertEquals(listOf(alarm, bank, chat), applyListOptions(newestFirst, ListOptions(sort = SortOrder.OLDEST), now, utc))
    }

    @Test
    fun appSortIgnoresCase() {
        assertEquals(listOf(alarm, bank, chat), applyListOptions(newestFirst, ListOptions(sort = SortOrder.APP), now, utc))
    }

    @Test
    fun dateRangeDropsOlderEntries() {
        assertEquals(listOf(chat), applyListOptions(newestFirst, ListOptions(dateRange = DateRange.TODAY), now, utc))
        assertEquals(listOf(chat, bank), applyListOptions(newestFirst, ListOptions(dateRange = DateRange.WEEK), now, utc))
        assertEquals(newestFirst, applyListOptions(newestFirst, ListOptions(dateRange = DateRange.MONTH), now, utc))
    }

    @Test
    fun unreadOnlyDropsReadEntries() {
        assertEquals(listOf(chat, alarm), applyListOptions(newestFirst, ListOptions(unreadOnly = true), now, utc))
    }

    @Test
    fun todayStartsAtLocalMidnight() {
        assertEquals(100 * day, DateRange.TODAY.since(now, utc))
        assertNull(DateRange.ALL.since(now, utc))
    }
}
