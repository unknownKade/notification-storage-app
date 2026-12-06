package io.github.unknownkade.notificationstorage.capture

import org.junit.Assert.assertEquals
import org.junit.Test

class DedupePolicyTest {

    @Test
    fun `first time a key is seen, insert`() {
        assertEquals(SaveDecision.Insert, DedupePolicy.decide(null, null, "h1", keepAllUpdates = false))
    }

    @Test
    fun `identical update is skipped in both modes`() {
        assertEquals(SaveDecision.Skip, DedupePolicy.decide(7, "h1", "h1", keepAllUpdates = false))
        assertEquals(SaveDecision.Skip, DedupePolicy.decide(7, "h1", "h1", keepAllUpdates = true))
    }

    @Test
    fun `changed update replaces the latest row by default`() {
        assertEquals(SaveDecision.Replace(7), DedupePolicy.decide(7, "h1", "h2", keepAllUpdates = false))
    }

    @Test
    fun `changed update is inserted when keeping every update`() {
        assertEquals(SaveDecision.Insert, DedupePolicy.decide(7, "h1", "h2", keepAllUpdates = true))
    }
}
