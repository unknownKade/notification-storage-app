package io.github.unknownkade.notificationstorage.open

import io.github.unknownkade.notificationstorage.data.db.OpenStrategy
import io.github.unknownkade.notificationstorage.testEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OpenChainTest {
    private val tried = mutableListOf<OpenStrategy>()

    private fun step(strategy: OpenStrategy, works: Boolean) =
        strategy to OpenStep { tried += strategy; works }

    @Test
    fun usesLiveIntentWhenItWorks() {
        val chain = OpenChain(listOf(step(OpenStrategy.LIVE_PENDING_INTENT, true), step(OpenStrategy.LAUNCH_APP, true)))
        assertEquals(OpenStrategy.LIVE_PENDING_INTENT, chain.open(testEntry()))
        assertEquals(listOf(OpenStrategy.LIVE_PENDING_INTENT), tried)
    }

    @Test
    fun fallsThroughToLaunchApp() {
        val chain = OpenChain(listOf(step(OpenStrategy.LIVE_PENDING_INTENT, false), step(OpenStrategy.LAUNCH_APP, true)))
        assertEquals(OpenStrategy.LAUNCH_APP, chain.open(testEntry()))
        assertEquals(listOf(OpenStrategy.LIVE_PENDING_INTENT, OpenStrategy.LAUNCH_APP), tried)
    }

    @Test
    fun returnsNullWhenNothingWorks() {
        val chain = OpenChain(listOf(step(OpenStrategy.LIVE_PENDING_INTENT, false), step(OpenStrategy.LAUNCH_APP, false)))
        assertNull(chain.open(testEntry()))
    }
}
