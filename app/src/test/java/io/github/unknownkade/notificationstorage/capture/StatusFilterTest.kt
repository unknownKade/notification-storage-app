package io.github.unknownkade.notificationstorage.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StatusFilterTest {

    private fun signals(
        packageName: String = "com.example.chat",
        channelId: String? = "messages",
        category: String? = "msg",
        isOngoing: Boolean = false,
        isForegroundService: Boolean = false,
        isGroupSummary: Boolean = false,
        hasProgressBar: Boolean = false,
        isMediaStyle: Boolean = false,
    ) = StatusSignals(
        packageName, channelId, category, isOngoing, isForegroundService,
        isGroupSummary, hasProgressBar, isMediaStyle,
    )

    private fun reason(s: StatusSignals, ignoreOngoing: Boolean = true) =
        StatusFilter.skipReason(s, ignoreOngoing)

    @Test
    fun `an ordinary message is stored`() {
        assertNull(reason(signals()))
        assertNull(reason(signals(category = null, channelId = null)))
    }

    @Test
    fun `group summaries are skipped`() {
        assertEquals(SkipReason.GroupSummary, reason(signals(isGroupSummary = true)))
    }

    @Test
    fun `battery notices are skipped from system and other apps`() {
        assertEquals(SkipReason.Battery, reason(signals(packageName = "com.android.systemui", channelId = "BAT")))
        assertEquals(SkipReason.Battery, reason(signals(packageName = "android", channelId = "low_power")))
        assertEquals(SkipReason.Battery, reason(signals(packageName = "com.example.batt", channelId = "BatteryAlerts")))
        assertEquals(SkipReason.Battery, reason(signals(packageName = "com.google.android.settings.intelligence", channelId = "adaptive_charging")))
    }

    @Test
    fun `power in a regular app's channel is not treated as battery`() {
        assertNull(reason(signals(channelId = "powerlifting_tips")))
    }

    @Test
    fun `android system status channels are skipped`() {
        for (channel in listOf("USB", "FOREGROUND_SERVICE", "DEVELOPER", "ABUSIVE_BACKGROUND_APPS")) {
            assertEquals(channel, SkipReason.SystemStatus, reason(signals(packageName = "android", channelId = channel)))
        }
        assertEquals(SkipReason.SystemStatus, reason(signals(packageName = "com.android.systemui", channelId = "screen_record")))
    }

    @Test
    fun `the same channel ids from a regular app are stored`() {
        assertNull(reason(signals(channelId = "USB")))
    }

    @Test
    fun `media players are skipped even when paused and not ongoing`() {
        assertEquals(SkipReason.Media, reason(signals(isMediaStyle = true)))
        assertEquals(SkipReason.Media, reason(signals(category = "transport")))
    }

    @Test
    fun `progress notifications are skipped`() {
        assertEquals(SkipReason.Progress, reason(signals(hasProgressBar = true)))
        assertEquals(SkipReason.Progress, reason(signals(category = "progress")))
    }

    @Test
    fun `live status categories are skipped`() {
        for (category in listOf("navigation", "stopwatch", "location_sharing", "workout", "service")) {
            assertEquals(category, SkipReason.LiveStatus, reason(signals(category = category)))
        }
    }

    @Test
    fun `ongoing and foreground service notifications follow the setting`() {
        assertEquals(SkipReason.Ongoing, reason(signals(isOngoing = true)))
        assertEquals(SkipReason.Ongoing, reason(signals(isForegroundService = true)))
        assertNull(reason(signals(isOngoing = true), ignoreOngoing = false))
        assertNull(reason(signals(isForegroundService = true), ignoreOngoing = false))
    }

    @Test
    fun `media is skipped even when ongoing is allowed`() {
        assertEquals(SkipReason.Media, reason(signals(isOngoing = true, isMediaStyle = true), ignoreOngoing = false))
    }
}
