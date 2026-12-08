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

    @Test
    fun `untracked apps are hidden and come back when tracked again`() {
        val entries = listOf("chat" to 1, "bank" to 2, "chat" to 3, "game" to 4)
        val categories = mapOf(
            "chat" to AppCategory.MESSAGING,
            "bank" to AppCategory.FINANCE,
            "game" to AppCategory.GAMES,
        )
        val categoryOf = { pkg: String -> categories.getValue(pkg) }
        fun visible(types: Set<AppCategory>, overrides: Map<String, Boolean> = emptyMap()) =
            TrackingPolicy.visibleOnly(entries, { it.first }, categoryOf, types, overrides).map { it.second }

        assertEquals(listOf(1, 3, 4), visible(defaults))
        assertEquals(listOf(1, 3), visible(defaults - AppCategory.GAMES))
        assertEquals(listOf(1, 3, 4), visible(defaults - AppCategory.GAMES + AppCategory.GAMES))
        assertEquals(listOf(2, 4), visible(defaults, mapOf("chat" to false, "bank" to true)))
    }
}
