package io.github.unknownkade.notificationstorage.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RetentionTest {

    @Test
    fun `never keeps everything`() {
        assertNull(Retention.cutoff(0, 1_000_000L))
    }

    @Test
    fun `cutoff is that many days before now`() {
        val now = 100L * 24 * 60 * 60 * 1000
        assertEquals(now - 30L * 24 * 60 * 60 * 1000, Retention.cutoff(30, now))
        assertEquals(now - 90L * 24 * 60 * 60 * 1000, Retention.cutoff(90, now))
    }
}
