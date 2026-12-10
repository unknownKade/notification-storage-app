package io.github.unknownkade.notificationstorage.ui.history

import io.github.unknownkade.notificationstorage.testEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class StackEntriesTest {
    private val m1 = testEntry(id = 1, packageName = "com.example.messages")
    private val m2 = testEntry(id = 2, packageName = "com.example.messages")
    private val m3 = testEntry(id = 3, packageName = "com.example.messages")
    private val mail = testEntry(id = 4, packageName = "com.example.mail")
    private val m5 = testEntry(id = 5, packageName = "com.example.messages")

    @Test
    fun runsFromTheSameAppStack() {
        val stacks = stackEntries(listOf(m1, m2, m3, mail, m5), stack = true)
        assertEquals(listOf(listOf(m1, m2, m3), listOf(mail), listOf(m5)), stacks.map { it.entries })
        assertEquals(m1, stacks[0].head)
        assertEquals(listOf(m2, m3), stacks[0].members)
    }

    @Test
    fun keyIsTheOldestEntrySoNewOnesKeepIt() {
        val before = stackEntries(listOf(m2, m3), stack = true).single()
        val after = stackEntries(listOf(m1, m2, m3), stack = true).single()
        assertEquals(before.key, after.key)
    }

    @Test
    fun offMeansStacksOfOne() {
        assertEquals(5, stackEntries(listOf(m1, m2, m3, mail, m5), stack = false).size)
    }

    @Test
    fun emptyStaysEmpty() {
        assertEquals(emptyList<EntryStack>(), stackEntries(emptyList(), stack = true))
    }
}
