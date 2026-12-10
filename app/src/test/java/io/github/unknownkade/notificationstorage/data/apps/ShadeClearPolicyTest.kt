package io.github.unknownkade.notificationstorage.data.apps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShadeClearPolicyTest {

    private val all = AppCategory.entries.toSet()

    @Test
    fun `apps follow their type without an override`() {
        assertTrue(ShadeClearPolicy.appliesTo(AppCategory.SHOPPING, all, null))
        assertFalse(ShadeClearPolicy.appliesTo(AppCategory.MESSAGING, all - AppCategory.MESSAGING, null))
    }

    @Test
    fun `an app override wins over its type`() {
        assertFalse(ShadeClearPolicy.appliesTo(AppCategory.SHOPPING, all, false))
        assertTrue(ShadeClearPolicy.appliesTo(AppCategory.MESSAGING, emptySet(), true))
    }

    @Test
    fun `switching an app to what its type does clears the override`() {
        assertNull(ShadeClearPolicy.overrideFor(true, AppCategory.NEWS, all))
        assertEquals(false, ShadeClearPolicy.overrideFor(false, AppCategory.NEWS, all))
        assertEquals(true, ShadeClearPolicy.overrideFor(true, AppCategory.NEWS, emptySet()))
    }
}
