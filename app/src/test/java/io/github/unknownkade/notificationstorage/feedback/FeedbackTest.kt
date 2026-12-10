package io.github.unknownkade.notificationstorage.feedback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedbackTest {
    private val info = FeedbackInfo(
        versionName = "0.2.0",
        versionCode = 42,
        deviceModel = "Google Pixel 9",
        androidRelease = "16",
        sdkInt = 36,
    )

    @Test
    fun subjectNamesVersionAndBuild() {
        assertEquals("Notification Storage feedback (0.2.0, build 42)", feedbackSubject(info))
    }

    @Test
    fun bodyGivesVersionBuildAndDevice() {
        val body = feedbackBody(info)
        assertTrue(body.contains("App version: 0.2.0 (build 42)"))
        assertTrue(body.contains("Device: Google Pixel 9, Android 16 (API 36)"))
    }
}
