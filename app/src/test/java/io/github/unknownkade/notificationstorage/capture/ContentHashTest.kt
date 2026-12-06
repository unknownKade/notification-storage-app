package io.github.unknownkade.notificationstorage.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ContentHashTest {

    @Test
    fun `same content gives the same hash`() {
        assertEquals(
            ContentHash.of("Title", "Body", null, null, null),
            ContentHash.of("Title", "Body", null, null, null),
        )
    }

    @Test
    fun `changed text changes the hash`() {
        assertNotEquals(
            ContentHash.of("Title", "Body", null, null, null),
            ContentHash.of("Title", "Body!", null, null, null),
        )
    }

    @Test
    fun `null and empty are different`() {
        assertNotEquals(
            ContentHash.of(null, "Body", null, null, null),
            ContentHash.of("", "Body", null, null, null),
        )
    }

    @Test
    fun `moving characters between fields changes the hash`() {
        assertNotEquals(
            ContentHash.of("ab", "c", null, null, null),
            ContentHash.of("a", "bc", null, null, null),
        )
    }

    @Test
    fun `hash is hex sha-256`() {
        val hash = ContentHash.of("a", null, null, null, null)
        assertEquals(64, hash.length)
        assert(hash.all { it in '0'..'9' || it in 'a'..'f' })
    }
}
