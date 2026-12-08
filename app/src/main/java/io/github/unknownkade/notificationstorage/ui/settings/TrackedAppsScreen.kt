package io.github.unknownkade.notificationstorage.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.unknownkade.notificationstorage.data.apps.AppCategory
import io.github.unknownkade.notificationstorage.ui.history.AppIcon

/**
 * Which notifications are saved: switch whole app types on or off, then set single apps
 * either way. Each app shows how many of its notifications are stored.
 */
@Composable
fun TrackedAppsScreen(
    state: TrackedAppsState,
    query: String,
    onBack: () -> Unit,
    onQueryChange: (String) -> Unit,
    onCategoryTrackedChange: (AppCategory, Boolean) -> Unit,
    onAppTrackedChange: (TrackedApp, Boolean) -> Unit,
    onDeleteStored: (TrackedApp) -> Unit,
    onDeleteStoredCategory: (CategoryRow) -> Unit,
    modifier: Modifier = Modifier,
) {
    var pendingDelete by remember { mutableStateOf<TrackedApp?>(null) }
    var pendingCategoryDelete by remember { mutableStateOf<CategoryRow?>(null) }
    val appsByCategory = state.apps.groupBy { it.category }

    LazyColumn(modifier = modifier.fillMaxSize()) {
        item(key = "top") { SettingsTopBar("Tracked apps", onBack) }
        item(key = "intro") {
            Text(
                "Turn off an app type to stop saving notifications from every app of that type " +
                    "and hide the ones already stored. Turn it back on to show them again. " +
                    "Below, each app can be turned on or off on its own. Deleting moves stored " +
                    "notifications to the cache.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        item(key = "types-header") { SectionHeader("App types") }
        items(state.categories, key = { "type-${it.category.name}" }) { row ->
            SwitchRow(
                title = row.category.label,
                summary = "${row.category.description} · ${row.appCount} ${if (row.appCount == 1) "app" else "apps"}",
                checked = row.tracked,
                onCheckedChange = { onCategoryTrackedChange(row.category, it) },
                below = if (row.apps.isEmpty()) null else ({ AppIconStack(row.apps) }),
            )
            if (row.storedCount > 0) {
                TextButton(onClick = { pendingCategoryDelete = row }, modifier = Modifier.padding(start = 8.dp)) {
                    Text("Delete stored (${row.storedCount})", color = MaterialTheme.colorScheme.error)
                }
            }
        }

        item(key = "apps-divider") { HorizontalDivider(Modifier.padding(top = 12.dp)) }
        item(key = "apps-header") { SectionHeader("Apps") }
        item(key = "search") {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("Search apps") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        if (state.loading) {
            item(key = "loading") { Message("Loading apps…") }
        } else if (state.apps.isEmpty()) {
            item(key = "empty") { Message("No apps match.") }
        }
        AppCategory.entries.forEach { category ->
            val apps = appsByCategory[category].orEmpty()
            if (apps.isNotEmpty()) {
                item(key = "group-${category.name}") {
                    Text(
                        category.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
                    )
                }
                items(apps, key = { "app-${it.packageName}" }) { app ->
                    AppRow(
                        app = app,
                        onTrackedChange = { onAppTrackedChange(app, it) },
                        onDelete = { pendingDelete = app },
                    )
                }
            }
        }
    }

    pendingDelete?.let { app ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete ${app.label} history?") },
            text = {
                Text(
                    "${app.storedCount} stored ${if (app.storedCount == 1) "notification" else "notifications"} " +
                        "from ${app.label} will move to the cache.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    onDeleteStored(app)
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancel") } },
        )
    }

    pendingCategoryDelete?.let { row ->
        AlertDialog(
            onDismissRequest = { pendingCategoryDelete = null },
            title = { Text("Delete ${row.category.label} history?") },
            text = {
                val apps = row.apps.count { it.storedCount > 0 }
                Text(
                    "${row.storedCount} stored ${if (row.storedCount == 1) "notification" else "notifications"} " +
                        "from ${if (apps == 1) "1 app" else "$apps apps"} of this type will move to the cache.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingCategoryDelete = null
                    onDeleteStoredCategory(row)
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { pendingCategoryDelete = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun AppRow(app: TrackedApp, onTrackedChange: (Boolean) -> Unit, onDelete: () -> Unit) {
    val stored = when (app.storedCount) {
        0 -> "None stored"
        1 -> "1 stored"
        else -> "${app.storedCount} stored"
    }
    val choice = when (app.override) {
        null -> "same as ${app.category.label}"
        true -> "always saved"
        false -> "never saved"
    }
    SwitchRow(
        title = app.label,
        summary = "$stored · $choice",
        checked = app.tracked,
        onCheckedChange = onTrackedChange,
        leading = { AppIcon(iconPath = null, packageName = app.packageName, label = app.label, size = 36.dp) },
    )
    if (app.storedCount > 0) {
        TextButton(onClick = onDelete, modifier = Modifier.padding(start = 56.dp)) {
            Text("Delete stored", color = MaterialTheme.colorScheme.error)
        }
    }
}

/**
 * Small overlapping icons of the first few apps of a type, like a stack of avatars, with
 * "+N" for the rest.
 */
@Composable
internal fun AppIconStack(
    apps: List<TrackedApp>,
    ring: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.surface,
    maxIcons: Int = MAX_STACKED_ICONS,
) {
    val shown = apps.take(maxIcons)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy((-8).dp),
        modifier = Modifier.semantics(mergeDescendants = true) {
            contentDescription = apps.joinToString { it.label }
        },
    ) {
        shown.forEach { app ->
            AppIcon(
                iconPath = null,
                packageName = app.packageName,
                label = app.label,
                size = STACK_ICON_SIZE,
                modifier = Modifier.border(1.5.dp, ring, CircleShape),
            )
        }
        val more = apps.size - shown.size
        if (more > 0) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .height(STACK_ICON_SIZE)
                    .widthIn(min = STACK_ICON_SIZE)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .border(1.5.dp, ring, CircleShape)
                    .padding(horizontal = 6.dp),
            ) {
                Text(
                    "+$more",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
    }
}

private const val MAX_STACKED_ICONS = 7
private val STACK_ICON_SIZE = 24.dp

@Composable
private fun Message(text: String) {
    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
