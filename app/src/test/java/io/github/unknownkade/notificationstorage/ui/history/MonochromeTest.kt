package io.github.unknownkade.notificationstorage.ui.history

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MonochromeTest {
    private val clear = 0x00000000
    private val white = 0xFFFFFFFF.toInt()
    private val almostWhite = 0xFFF0F0F0.toInt()
    private val blue = 0xFF1565C0.toInt()

    @Test
    fun oneColorOnTransparencyIsAStatusIcon() {
        assertTrue(isMonochrome(intArrayOf(clear, white, white, clear, almostWhite)))
    }

    @Test
    fun twoColorsIsAPicture() {
        assertFalse(isMonochrome(intArrayOf(blue, white, blue)))
    }

    @Test
    fun nothingVisibleCountsAsMonochrome() {
        assertTrue(isMonochrome(intArrayOf(clear, clear)))
    }
}
