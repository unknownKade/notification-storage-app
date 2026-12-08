package io.github.unknownkade.notificationstorage.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.unknownkade.notificationstorage.data.apps.AppCategory
import io.github.unknownkade.notificationstorage.data.StorageBreakdown
import io.github.unknownkade.notificationstorage.data.db.CacheStats
import io.github.unknownkade.notificationstorage.data.formatBytes
import io.github.unknownkade.notificationstorage.data.settings.CACHE_OPTIONS
import io.github.unknownkade.notificationstorage.data.settings.CaptureSettings
import io.github.unknownkade.notificationstorage.data.settings.ThemeMode
import io.github.unknownkade.notificationstorage.data.settings.RETENTION_OPTIONS

/** Device checks shown at the top of Settings. */
data class DeviceStatus(
    val accessGranted: Boolean,
    val listenerConnected: Boolean,
    val batteryExempt: Boolean,
)

/** The settings screen (spec sections 5 and 6.4). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: CaptureSettings,
    storedCount: Int,
    cacheStats: CacheStats,
    storage: StorageBreakdown?,
    status: DeviceStatus,
    onBack: () -> Unit,
    onOpenTrackedApps: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onCaptureEnabledChange: (Boolean) -> Unit,
    onIgnoreOngoingChange: (Boolean) -> Unit,
    onKeepAllUpdatesChange: (Boolean) -> Unit,
    onHideContentChange: (Boolean) -> Unit,
    onRetentionDaysChange: (Int) -> Unit,
    onCacheDaysChange: (Int) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onEmptyCache: () -> Unit,
    onDeleteAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmDeleteAll by rememberSaveable { mutableStateOf(false) }
    var confirmEmptyCache by rememberSaveable { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        SettingsTopBar("Settings", onBack)

        SectionHeader("Status")
        StatusRow(
            title = "Notification access",
            status = when {
                !status.accessGranted -> "Off. Nothing can be saved."
                !status.listenerConnected -> "On, waiting for Android to connect"
                else -> "On and connected"
            },
            ok = status.accessGranted && status.listenerConnected,
            action = "Open",
            onAction = onOpenNotificationAccess,
        )
        StatusRow(
            title = "Battery optimization",
            status = if (status.batteryExempt) {
                "Not restricted"
            } else {
                "Restricted. Your phone may stop saving notifications in the background."
            },
            ok = status.batteryExempt,
            action = if (status.batteryExempt) "Open" else "Fix",
            onAction = onOpenBatterySettings,
        )

        HorizontalDivider(Modifier.padding(top = 12.dp))
        SectionHeader("Saving")
        SwitchRow(
            title = "Save notifications",
            summary = if (settings.captureEnabled) {
                "Turn off to pause saving without removing notification access"
            } else {
                "Paused. New notifications aren't being saved."
            },
            checked = settings.captureEnabled,
            onCheckedChange = onCaptureEnabledChange,
        )
        LinkRow(
            title = "Tracked apps",
            summary = trackedSummary(settings.trackedCategories),
            onClick = onOpenTrackedApps,
        )
        SwitchRow(
            title = "Skip ongoing notifications",
            summary = "Calls in progress, timers and \"app is running\" notices",
            checked = settings.ignoreOngoing,
            onCheckedChange = onIgnoreOngoingChange,
        )
        SwitchRow(
            title = "Keep every update",
            summary = "Save each change to a notification as its own entry, instead of only the latest",
            checked = settings.keepAllUpdates,
            onCheckedChange = onKeepAllUpdatesChange,
        )

        HorizontalDivider(Modifier.padding(top = 12.dp))
        SectionHeader("Privacy")
        SwitchRow(
            title = "Hide content in the list",
            summary = "Show only the app and time until you tap a notification",
            checked = settings.hideContent,
            onCheckedChange = onHideContentChange,
        )

        HorizontalDivider(Modifier.padding(top = 12.dp))
        SectionHeader("Appearance")
        Text(
            "Theme",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        ) {
            ThemeMode.entries.forEach { mode ->
                FilterChip(
                    selected = settings.themeMode == mode,
                    onClick = { onThemeModeChange(mode) },
                    label = { Text(if (mode == ThemeMode.AUTO) "Auto (system)" else mode.label) },
                )
            }
        }

        HorizontalDivider(Modifier.padding(top = 12.dp))
        SectionHeader("Storage")
        StorageSummary(storage, storedCount)
        Text(
            "Auto-delete notifications older than",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        ) {
            RETENTION_OPTIONS.forEach { days ->
                FilterChip(
                    selected = settings.retentionDays == days,
                    onClick = { onRetentionDaysChange(days) },
                    label = { Text(if (days == 0) "Never" else "$days days") },
                )
            }
        }
        OutlinedButton(
            onClick = { confirmDeleteAll = true },
            enabled = storedCount > 0,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        ) { Text("Delete all history") }

        HorizontalDivider(Modifier.padding(top = 12.dp))
        SectionHeader("Cache")
        RowText(
            title = cacheTitle(cacheStats.count),
            summary = buildString {
                if (cacheStats.count > 0 && storage != null) append("About ${formatBytes(storage.cache)}. ")
                append("Deleted notifications are kept here so you can undo, then removed for good.")
            },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Text(
            "Keep deleted notifications for",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        ) {
            CACHE_OPTIONS.forEach { days ->
                FilterChip(
                    selected = settings.cacheDays == days,
                    onClick = { onCacheDaysChange(days) },
                    label = { Text(cacheDaysLabel(days)) },
                )
            }
        }
        OutlinedButton(
            onClick = { confirmEmptyCache = true },
            enabled = cacheStats.count > 0,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        ) { Text("Empty cache") }

        HorizontalDivider(Modifier.padding(top = 12.dp))
        SectionHeader("About")
        Text(
            text = "Version ${appVersion()}",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Spacer(Modifier.height(24.dp))
    }

    if (confirmEmptyCache) {
        AlertDialog(
            onDismissRequest = { confirmEmptyCache = false },
            title = { Text("Empty cache?") },
            text = { Text("${cacheTitle(cacheStats.count)} will be removed for good. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmEmptyCache = false
                    onEmptyCache()
                }) { Text("Empty") }
            },
            dismissButton = { TextButton(onClick = { confirmEmptyCache = false }) { Text("Cancel") } },
        )
    }

    if (confirmDeleteAll) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAll = false },
            title = { Text("Delete all history?") },
            text = {
                Text(
                    "All $storedCount stored notifications, and any in the cache, will be deleted for good. " +
                        "This can't be undone.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeleteAll = false
                    onDeleteAll()
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteAll = false }) { Text("Cancel") } },
        )
    }
}

/** The installed version, such as "0.2.0 (build 42)". */
@Composable
private fun appVersion(): String {
    val context = LocalContext.current
    return remember(context) {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        "${info.versionName} (build ${info.longVersionCode})"
    }
}

/** Total space used, what it's made of, and how many notifications are stored. */
@Composable
private fun StorageSummary(storage: StorageBreakdown?, storedCount: Int) {
    val stored = "$storedCount ${if (storedCount == 1) "notification" else "notifications"} stored"
    RowText(
        title = storage?.let { "Using ${formatBytes(it.total)}" } ?: "Measuring…",
        summary = storage?.let {
            "$stored · History ${formatBytes(it.database)} · Icons ${formatBytes(it.icons)}"
        } ?: stored,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

private fun cacheTitle(count: Int): String = when (count) {
    0 -> "Cache is empty"
    1 -> "1 deleted notification"
    else -> "$count deleted notifications"
}

private fun cacheDaysLabel(days: Int): String = when (days) {
    7 -> "1 week"
    30 -> "1 month"
    90 -> "3 months"
    else -> "$days days"
}

private fun trackedSummary(tracked: Set<AppCategory>): String {
    val total = AppCategory.entries.size
    return when (tracked.size) {
        total -> "All app types are tracked. Choose types or single apps."
        0 -> "No app types are tracked, only apps you turned on"
        else -> "${tracked.size} of $total app types tracked. Choose types or single apps."
    }
}
