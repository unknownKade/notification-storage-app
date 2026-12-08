package io.github.unknownkade.notificationstorage.capture

import android.app.Notification
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClearRulesTest {

    private val plain = ClearSignals(
        category = Notification.CATEGORY_MESSAGE,
        isOngoing = false,
        isForegroundService = false,
        isNoClear = false,
        isBubble = false,
    )

    @Test
    fun `an ordinary saved notification is cleared`() {
        assertTrue(ClearRules.canClear(plain))
        assertTrue(ClearRules.canClear(plain.copy(category = null)))
    }

    @Test
    fun `notifications the user can't swipe away stay`() {
        assertFalse(ClearRules.canClear(plain.copy(isOngoing = true)))
        assertFalse(ClearRules.canClear(plain.copy(isForegroundService = true)))
        assertFalse(ClearRules.canClear(plain.copy(isNoClear = true)))
    }

    @Test
    fun `bubbles, calls and alarms stay`() {
        assertFalse(ClearRules.canClear(plain.copy(isBubble = true)))
        assertFalse(ClearRules.canClear(plain.copy(category = Notification.CATEGORY_CALL)))
        assertFalse(ClearRules.canClear(plain.copy(category = Notification.CATEGORY_MISSED_CALL)))
        assertFalse(ClearRules.canClear(plain.copy(category = Notification.CATEGORY_ALARM)))
    }

    @Test
    fun `a notification the app keeps posting again is left after a few clears`() {
        val now = 100_000_000L
        assertFalse(ClearRules.isLooping(listOf(now - 1_000, now - 2_000), now))
        assertTrue(ClearRules.isLooping(listOf(now - 1_000, now - 2_000, now - 3_000), now))
        val old = now - ClearRules.LOOP_WINDOW_MS
        assertFalse(ClearRules.isLooping(listOf(old, old - 1, now - 1_000), now))
    }
}
