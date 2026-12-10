package io.github.unknownkade.notificationstorage.data

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class StorageUsageTest {

    @Test
    fun formatsBytesInReadableUnits() {
        val default = Locale.getDefault()
        Locale.setDefault(Locale.US)
        try {
            assertEquals("512 B", formatBytes(512))
            assertEquals("1.5 KB", formatBytes(1536))
            assertEquals("12.3 MB", formatBytes((12.3 * 1024 * 1024).toLong()))
            assertEquals("250 MB", formatBytes(250L * 1024 * 1024))
            assertEquals("2.0 GB", formatBytes(2L * 1024 * 1024 * 1024))
        } finally {
            Locale.setDefault(default)
        }
    }
}
