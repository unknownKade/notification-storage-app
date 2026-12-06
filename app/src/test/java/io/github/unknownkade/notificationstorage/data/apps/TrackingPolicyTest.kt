package io.github.unknownkade.notificationstorage.data.apps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackingPolicyTest {

    private val defaults = AppCategory.defaultTracked

    @Test
    fun `finance is the only type off by default`() {
        assertEquals(AppCategory.entries.toSet() - AppCategory.FINANCE, defaults)
    }

    @Test
    fun `apps follow their type without an override`() {
        assertTrue(TrackingPolicy.isTracked(AppCategory.MESSAGING, defaults, null))
        assertFalse(TrackingPolicy.isTracked(AppCategory.FINANCE, defaults, null))
    }

    @Test
    fun `an app override wins over its type`() {
        assertTrue(TrackingPolicy.isTracked(AppCategory.FINANCE, defaults, true))
        assertFalse(TrackingPolicy.isTracked(AppCategory.MESSAGING, defaults, false))
    }

    @Test
    fun `switching an app to what its type does clears the override`() {
        assertNull(TrackingPolicy.overrideFor(true, AppCategory.MESSAGING, defaults))
        assertNull(TrackingPolicy.overrideFor(false, AppCategory.FINANCE, defaults))
        assertEquals(false, TrackingPolicy.overrideFor(false, AppCategory.MESSAGING, defaults))
        assertEquals(true, TrackingPolicy.overrideFor(true, AppCategory.FINANCE, defaults))
    }

    @Test
    fun `toggled types flip from their default`() {
        assertEquals(defaults, AppCategory.tracked(emptySet()))
        val tracked = AppCategory.tracked(setOf("FINANCE", "SHOPPING"))
        assertTrue(AppCategory.FINANCE in tracked)
        assertFalse(AppCategory.SHOPPING in tracked)
        assertEquals(defaults, AppCategory.tracked(setOf("NOT_A_TYPE")))
    }
}
