package io.github.unknownkade.notificationstorage.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.unknownkade.notificationstorage.R
import io.github.unknownkade.notificationstorage.data.StorageBreakdown
import io.github.unknownkade.notificationstorage.data.apps.AppCategory
import io.github.unknownkade.notificationstorage.data.db.CacheStats
import io.github.unknownkade.notificationstorage.data.formatBytes
import io.github.unknownkade.notificationstorage.data.settings.CACHE_OPTIONS
import io.github.unknownkade.notificationstorage.data.settings.CaptureSettings
import io.github.unknownkade.notificationstorage.data.settings.ColorPalette
import io.github.unknownkade.notificationstorage.data.settings.RETENTION_OPTIONS
import io.github.unknownkade.notificationstorage.data.settings.ThemeMode
import io.github.unknownkade.notificationstorage.feedback.sendFeedback
import io.github.unknownkade.notificationstorage.ui.components.LineIcon
import io.github.unknownkade.notificationstorage.ui.components.PillSwitch
import io.github.unknownkade.notificationstorage.ui.components.SegmentedControl
import io.github.unknownkade.notificationstorage.ui.components.SurfaceCard
import io.github.unknownkade.notificationstorage.ui.theme.appColors
import io.github.unknownkade.notificationstorage.ui.theme.swatch

/** Device checks shown in Settings. */
data class DeviceStatus(
    val accessGranted: Boolean,
    val listenerConnected: Boolean,
    val batteryExempt: Boolean,
)

/** Settings change handlers, grouped so the screen's signature stays readable. */
class SettingsActions(
    val onBack: () -> Unit,
    val onOpenTrackedApps: () -> Unit,
    val onOpenClearApps: () -> Unit,
    val onOpenNotificationAccess: () -> Unit,
    val onOpenBatterySettings: () -> Unit,
    val onCaptureEnabledChange: (Boolean) -> Unit,
    val onIgnoreOngoingChange: (Boolean) -> Unit,
    val onKeepAllUpdatesChange: (Boolean) -> Unit,
    val onHideContentChange: (Boolean) -> Unit,
    val onClearFromShadeChange: (Boolean) -> Unit,
    val onDeleteClearsShadeChange: (Boolean) -> Unit,
    val onRetentionDaysChange: (Int) -> Unit,
    val onCacheDaysChange: (Int) -> Unit,
    val onThemeModeChange: (ThemeMode) -> Unit,
    val onPaletteChange: (ColorPalette) -> Unit,
    val onCategoryTrackedChange: (AppCategory, Boolean) -> Unit,
    val onEmptyCache: () -> Unit,
    val onDeleteAll: () -> Unit,
    val onDeveloperModeChange: (Boolean) -> Unit,
)

/**
 * The settings screen (spec sections 5 and 6.4) as cards, in the design's order: tracked app
 * types, theme, colors, storage and cache, then device status, saving, privacy and about.
 */
@Composable
fun SettingsScreen(
    settings: CaptureSettings,
    categories: List<CategoryRow>,
    storedCount: Int,
    cacheStats: CacheStats,
    storage: StorageBreakdown?,
    status: DeviceStatus,
    actions: SettingsActions,
    modifier: Modifier = Modifier,
) {
    var confirmDeleteAll by rememberSaveable { mutableStateOf(false) }
    var confirmEmptyCache by rememberSaveable { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        SettingsTopBar("Settings", actions.onBack)
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 40.dp),
        ) {
            TrackedAppsCard(settings, categories, actions)
            ThemeCard(settings.themeMode, actions.onThemeModeChange)
            ColorsCard(settings.palette, actions.onPaletteChange)
            StorageCard(storage, storedCount, settings.retentionDays, actions.onRetentionDaysChange) { confirmDeleteAll = true }
            // The cache settings are for developers; otherwise deleted items stay 90 days.
            AnimatedVisibility(
                visible = settings.developerMode,
                enter = expandVertically(tween(380)) + fadeIn(tween(260)),
                exit = shrinkVertically(tween(380)) + fadeOut(tween(200)),
            ) {
                CacheCard(cacheStats, storage, settings.cacheDays, actions.onCacheDaysChange) { confirmEmptyCache = true }
            }

            SurfaceCard(padding = 0.dp) {
                Column(Modifier.padding(vertical = 6.dp)) {
                    CardHeading("Status", Modifier.padding(start = 16.dp, top = 10.dp, bottom = 2.dp))
                    StatusRow(
                        title = "Notification access",
                        status = when {
                            !status.accessGranted -> "Off. Nothing can be saved."
                            !status.listenerConnected -> "On, waiting for Android to connect"
                            else -> "On and connected"
                        },
                        ok = status.accessGranted && status.listenerConnected,
                        action = "Open",
                        onAction = actions.onOpenNotificationAccess,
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
                        onAction = actions.onOpenBatterySettings,
                    )
                }
            }

            SurfaceCard(padding = 0.dp) {
                Column(Modifier.padding(vertical = 6.dp)) {
                    CardHeading("Saving", Modifier.padding(start = 16.dp, top = 10.dp, bottom = 2.dp))
                    SwitchRow(
                        title = "Save notifications",
                        summary = if (settings.captureEnabled) {
                            "Turn off to pause saving without removing notification access"
                        } else {
                            "Paused. New notifications aren't being saved."
                        },
                        checked = settings.captureEnabled,
                        onCheckedChange = actions.onCaptureEnabledChange,
                    )
                    SwitchRow(
                        title = "Skip ongoing notifications",
                        summary = "Calls in progress, timers and \"app is running\" notices",
                        checked = settings.ignoreOngoing,
                        onCheckedChange = actions.onIgnoreOngoingChange,
                    )
                    SwitchRow(
                        title = "Keep every update",
                        summary = "Save each change to a notification as its own entry, instead of only the latest",
                        checked = settings.keepAllUpdates,
                        onCheckedChange = actions.onKeepAllUpdatesChange,
                    )
                    SwitchRow(
                        title = "Clear from notification shade",
                        summary = if (settings.clearFromShade) {
                            "Saved notifications leave the shade a few seconds after they arrive. " +
                                "Calls, alarms and ongoing ones stay."
                        } else {
                            "Off. Saved notifications also stay in your notification shade."
                        },
                        checked = settings.clearFromShade,
                        onCheckedChange = actions.onClearFromShadeChange,
                    )
                    if (settings.clearFromShade) {
                        LinkRow(
                            title = "Choose what's cleared",
                            summary = clearSummary(settings, categories),
                            onClick = actions.onOpenClearApps,
                        )
                    }
                    SwitchRow(
                        title = "Deleting also clears the shade",
                        summary = "Swiping a notification out of your history removes it from the notification " +
                            "shade too, if it's still there. Undo brings it back to the history only.",
                        checked = settings.deleteClearsShade,
                        onCheckedChange = actions.onDeleteClearsShadeChange,
                    )
                    SwitchRow(
                        title = "Hide content in the list",
                        summary = "Show only the app and time until you open a card",
                        checked = settings.hideContent,
                        onCheckedChange = actions.onHideContentChange,
                    )
                }
            }

            val context = LocalContext.current
            SurfaceCard(padding = 0.dp) {
                Column(Modifier.padding(vertical = 6.dp)) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 4.dp),
                    ) {
                        CardHeading("Feedback")
                        Text(
                            "I'm an independent developer building this app on my own, and I'd love to hear " +
                                "from you. Send feedback, requests for new features and bug reports. " +
                                "For a bug, a screenshot helps a lot.",
                            fontSize = 13.sp,
                            color = appColors.variant,
                        )
                    }
                    LinkRow(
                        title = "Send feedback",
                        summary = "Opens an email with your app version and build filled in",
                        onClick = { sendFeedback(context) },
                    )
                }
            }

            SurfaceCard {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    CardHeading("About")
                    Text("Version ${appVersion()}", fontSize = 13.sp, color = appColors.variant)
                }
            }

            SurfaceCard(padding = 0.dp) {
                Column(Modifier.padding(vertical = 6.dp)) {
                    CardHeading("Advanced", Modifier.padding(start = 16.dp, top = 10.dp, bottom = 2.dp))
                    SwitchRow(
                        title = "Developer mode",
                        summary = "Show each card's details (raw notification data) and the cache settings",
                        checked = settings.developerMode,
                        onCheckedChange = actions.onDeveloperModeChange,
                    )
                }
            }
        }
    }

    if (confirmEmptyCache) {
        AlertDialog(
            onDismissRequest = { confirmEmptyCache = false },
            title = { Text("Empty cache?") },
            text = { Text("${cacheTitle(cacheStats.count)} will be removed for good. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmEmptyCache = false
                    actions.onEmptyCache()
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
                    actions.onDeleteAll()
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteAll = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun CardHeading(title: String, modifier: Modifier = Modifier, subtitle: String? = null) {
    val colors = appColors
    Column(modifier) {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.on)
        if (subtitle != null) Text(subtitle, fontSize = 12.sp, color = colors.variant, modifier = Modifier.padding(top = 2.dp))
    }
}

/**
 * Each app type: its bold name, then its apps' overlapping icons and how many apps it has, and
 * a switch. The heading opens the full list, where single apps can be set.
 */
@Composable
private fun TrackedAppsCard(settings: CaptureSettings, categories: List<CategoryRow>, actions: SettingsActions) {
    val colors = appColors
    // Types with apps on this phone; while the apps load, every type.
    val shown = categories.filter { it.appCount > 0 }.ifEmpty {
        AppCategory.entries.map { CategoryRow(it, it in settings.trackedCategories, appCount = 0) }
    }
    SurfaceCard(padding = 0.dp) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClickLabel = "Choose apps", onClick = actions.onOpenTrackedApps)
                    .padding(start = 16.dp, end = 12.dp, top = 16.dp, bottom = 8.dp),
            ) {
                CardHeading("Tracked apps", Modifier.weight(1f), subtitle = "Choose by type")
                LineIcon(R.drawable.ic_line_chevron_right, tint = colors.variant)
            }
            shown.forEachIndexed { index, row ->
                CategoryLine(row, last = index == shown.lastIndex) { actions.onCategoryTrackedChange(row.category, it) }
            }
        }
    }
}

@Composable
private fun CategoryLine(row: CategoryRow, last: Boolean, onChange: (Boolean) -> Unit) {
    val colors = appColors
    val iconAlpha by animateFloatAsState(if (row.tracked) 1f else 0.4f, tween(300), label = "categoryIcons")
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Switch, onClickLabel = "Track ${row.category.label}") { onChange(!row.tracked) }
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(row.category.label, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.on)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (row.apps.isNotEmpty()) {
                        Box(Modifier.graphicsLayer { alpha = iconAlpha }) {
                            AppIconStack(row.apps, ring = colors.card, maxIcons = 4)
                        }
                    }
                    Text(
                        when {
                            row.appCount == 0 -> if (row.tracked) "On" else "Off"
                            row.appCount == 1 -> "1 app"
                            else -> "${row.appCount} apps"
                        } + if (!row.tracked && !row.category.trackedByDefault && row.appCount > 0) " · off by default" else "",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.variant,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            PillSwitch(checked = row.tracked, onCheckedChange = null)
        }
        if (!last) HorizontalDivider(color = colors.line, modifier = Modifier.padding(horizontal = 16.dp))
    }
}

@Composable
private fun ThemeCard(mode: ThemeMode, onChange: (ThemeMode) -> Unit) {
    SurfaceCard(padding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            CardHeading("Theme", Modifier.padding(start = 4.dp))
            SegmentedControl(
                options = ThemeMode.entries.map { it.label },
                selected = ThemeMode.entries.indexOf(mode),
                onSelect = { onChange(ThemeMode.entries[it]) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** Classic, Dusk, Lagoon and Ember, each shown as its four colors. */
@Composable
private fun ColorsCard(selected: ColorPalette, onChange: (ColorPalette) -> Unit) {
    val colors = appColors
    SurfaceCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CardHeading("Colors")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ColorPalette.entries.forEach { palette ->
                    val on = palette == selected
                    val scale by animateFloatAsState(
                        if (on) 1f else 0.92f,
                        spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow),
                        label = "paletteScale",
                    )
                    val ring by animateColorAsState(if (on) colors.accent else colors.line, tween(260), label = "paletteRing")
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .selectable(selected = on, role = Role.RadioButton, onClick = { onChange(palette) })
                            .semantics { contentDescription = palette.label },
                    ) {
                        val shape = RoundedCornerShape(16.dp)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                }
                                .clip(shape)
                                .border(2.dp, ring, shape)
                                .padding(3.dp)
                                .clip(RoundedCornerShape(12.dp)),
                        ) {
                            val swatch = palette.swatch
                            Row(Modifier.weight(1f)) {
                                Box(Modifier.weight(1f).fillMaxSize().background(swatch[0]))
                                Box(Modifier.weight(1f).fillMaxSize().background(swatch[1]))
                            }
                            Row(Modifier.weight(1f)) {
                                Box(Modifier.weight(1f).fillMaxSize().background(swatch[2]))
                                Box(Modifier.weight(1f).fillMaxSize().background(swatch[3]))
                            }
                        }
                        Text(
                            palette.label,
                            fontSize = 12.sp,
                            fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (on) colors.on else colors.variant,
                        )
                    }
                }
            }
        }
    }
}

/** Total space, a bar of what it's made of, and auto-delete. */
@Composable
private fun StorageCard(
    storage: StorageBreakdown?,
    storedCount: Int,
    retentionDays: Int,
    onRetentionChange: (Int) -> Unit,
    onDeleteAll: () -> Unit,
) {
    val colors = appColors
    SurfaceCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                CardHeading(
                    "Storage",
                    Modifier.weight(1f),
                    subtitle = storage?.let {
                        "History ${formatBytes(it.database + it.icons - it.cache)} · Cache ${formatBytes(it.cache)}"
                    } ?: "$storedCount stored · measuring…",
                )
                Text(storage?.let { formatBytes(it.total) } ?: "…", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = colors.on)
            }
            if (storage != null && storage.total > 0) {
                val history = (storage.database + storage.icons - storage.cache).coerceAtLeast(0)
                val other = (storage.total - history - storage.cache).coerceAtLeast(0)
                val historyWeight by animateFloatAsState(history.toFloat().coerceAtLeast(1f), tween(500), label = "barHistory")
                val cacheWeight by animateFloatAsState(storage.cache.toFloat().coerceAtLeast(1f), tween(500), label = "barCache")
                val otherWeight by animateFloatAsState(other.toFloat().coerceAtLeast(1f), tween(500), label = "barOther")
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .semantics { contentDescription = "History, cache and app storage" },
                ) {
                    Box(Modifier.weight(historyWeight).fillMaxSize().background(colors.accent, RoundedCornerShape(4.dp)))
                    Box(Modifier.weight(cacheWeight).fillMaxSize().background(colors.variant, RoundedCornerShape(4.dp)))
                    Box(Modifier.weight(otherWeight).fillMaxSize().background(colors.bg, RoundedCornerShape(4.dp)))
                }
                Text(
                    "$storedCount ${if (storedCount == 1) "notification" else "notifications"} · the app itself takes ${formatBytes(other)}",
                    fontSize = 12.sp,
                    color = colors.variant,
                )
            }
            Text("Auto-delete older than", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.on)
            SegmentedControl(
                options = RETENTION_OPTIONS.map { if (it == 0) "Never" else "$it d" },
                selected = RETENTION_OPTIONS.indexOf(retentionDays).coerceAtLeast(0),
                onSelect = { onRetentionChange(RETENTION_OPTIONS[it]) },
                modifier = Modifier.fillMaxWidth(),
            )
            TextButton(onClick = onDeleteAll, enabled = storedCount > 0, modifier = Modifier.padding(top = 2.dp)) {
                Text("Delete all history", color = if (storedCount > 0) MaterialTheme.colorScheme.error else colors.variant)
            }
        }
    }
}

/** How many deleted notifications wait in the cache, how long they stay, and Empty cache. */
@Composable
private fun CacheCard(
    cacheStats: CacheStats,
    storage: StorageBreakdown?,
    cacheDays: Int,
    onCacheDaysChange: (Int) -> Unit,
    onEmptyCache: () -> Unit,
) {
    val colors = appColors
    val hasCache = cacheStats.count > 0
    val buttonAlpha by animateFloatAsState(if (hasCache) 1f else 0.5f, tween(300), label = "emptyCache")
    SurfaceCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CardHeading(
                    "Cache",
                    Modifier.weight(1f),
                    subtitle = if (hasCache && storage != null) {
                        "${cacheTitle(cacheStats.count)} · about ${formatBytes(storage.cache)}"
                    } else {
                        cacheTitle(cacheStats.count)
                    },
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .height(36.dp)
                        .graphicsLayer { alpha = buttonAlpha }
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.errorContainer)
                        .clickable(enabled = hasCache, role = Role.Button, onClick = onEmptyCache)
                        .padding(horizontal = 14.dp),
                ) {
                    Text("Empty cache", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.onErrorContainer)
                }
            }
            Text("Keep deleted notifications for", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.on)
            SegmentedControl(
                options = CACHE_OPTIONS.map { "$it days" },
                selected = CACHE_OPTIONS.indexOf(cacheDays).coerceAtLeast(0),
                onSelect = { onCacheDaysChange(CACHE_OPTIONS[it]) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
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

/** "All tracked types", or how many of the tracked types with apps are cleared. */
private fun clearSummary(settings: CaptureSettings, categories: List<CategoryRow>): String {
    val tracked = categories.filter { it.tracked && it.appCount > 0 }
    if (tracked.isEmpty()) return "By app type or single app"
    val cleared = tracked.count { it.category in settings.clearCategories }
    return when (cleared) {
        tracked.size -> "All tracked types · set single apps here"
        0 -> "No types · set single apps here"
        else -> "$cleared of ${tracked.size} tracked types · set single apps here"
    }
}

private fun cacheTitle(count: Int): String = when (count) {
    0 -> "Cache is empty"
    1 -> "1 deleted notification"
    else -> "$count deleted notifications"
}
