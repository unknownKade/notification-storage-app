package io.github.unknownkade.notificationstorage.data.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class CaptureSettingsTest {
    @Test
    fun cacheSettingAppliesOnlyInDeveloperMode() {
        assertEquals(90, CaptureSettings(cacheDays = 7).effectiveCacheDays)
        assertEquals(7, CaptureSettings(cacheDays = 7, developerMode = true).effectiveCacheDays)
        assertEquals(90, CaptureSettings(developerMode = true).effectiveCacheDays)
    }
}
