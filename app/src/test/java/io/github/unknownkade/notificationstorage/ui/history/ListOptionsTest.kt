package io.github.unknownkade.notificationstorage.ui.history

import io.github.unknownkade.notificationstorage.testEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListOptionsTest {
    private val day = 24L * 60 * 60 * 1000
    private val now = 100 * day

    private val chat = testEntry(id = 1, appLabel = "Chat").copy(postTime = now - 1_000)
    private val bank = testEntry(id = 2, packageName = "com.example.bank", appLabel = "bank").copy(postTime = now - 2 * day, isRead = true)
    private val alarm = testEntry(id = 3, packageName = "com.example.alarm", appLabel = "Alarm").copy(postTime = now - 20 * day)
    private val newestFirst = listOf(chat, bank, alarm)

    @Test
    fun defaultsKeepEverythingInOrder() {
        assertEquals(newestFirst, applyListOptions(newestFirst, ListOptions()))
    }

    @Test
    fun oldestFirstReverses() {
        assertEquals(listOf(alarm, bank, chat), applyListOptions(newestFirst, ListOptions(sort = SortOrder.OLDEST)))
    }

    @Test
    fun nameSortIgnoresCaseBothWays() {
        assertEquals(listOf(alarm, bank, chat), applyListOptions(newestFirst, ListOptions(sort = SortOrder.NAME_AZ)))
        assertEquals(listOf(chat, bank, alarm), applyListOptions(newestFirst, ListOptions(sort = SortOrder.NAME_ZA)))
    }

    @Test
    fun reversedFlipsDirectionOnly() {
        assertEquals(SortOrder.OLDEST, SortOrder.NEWEST.reversed())
        assertEquals(SortOrder.NAME_ZA, SortOrder.NAME_AZ.reversed())
        assertTrue(SortOrder.NAME_ZA.reversed().byName)
    }

    @Test
    fun unreadOnlyDropsReadEntries() {
        assertEquals(listOf(chat, alarm), applyListOptions(newestFirst, ListOptions(unreadOnly = true)))
    }

    @Test
    fun changedIsFalseOnlyForDefaults() {
        assertFalse(ListOptions().changed)
        assertTrue(ListOptions(sort = SortOrder.OLDEST).changed)
        assertTrue(ListOptions(unreadOnly = true).changed)
    }
}
