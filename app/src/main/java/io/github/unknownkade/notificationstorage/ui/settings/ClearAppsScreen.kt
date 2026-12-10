package io.github.unknownkade.notificationstorage.ui.settings

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.unknownkade.notificationstorage.data.apps.AppCategory
import io.github.unknownkade.notificationstorage.ui.history.AppIcon

/**
 * Which saved notifications are cleared from the notification shade: by app type, then single
 * apps either way. Only tracked types and apps are listed, since only saved notifications are
 * ever cleared.
 */
@Composable
fun ClearAppsScreen(
    state: TrackedAppsState,
    query: String,
    onBack: () -> Unit,
    onQueryChange: (String) -> Unit,
    onCategoryClearChange: (AppCategory, Boolean) -> Unit,
    onAppClearChange: (TrackedApp, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val types = state.categories.filter { it.tracked && it.apps.any { app -> app.tracked } }
    val appsByCategory = state.apps.filter { it.tracked }.groupBy { it.category }

    LazyColumn(modifier = modifier.fillMaxSize()) {
        item(key = "top") { SettingsTopBar("Clear from shade", onBack) }
        item(key = "intro") {
            Text(
                "Saved notifications from these types and apps are removed from your notification " +
                    "shade a few seconds after they arrive. They stay in your history and still open " +
                    "the app. Calls, alarms, bubbles and ongoing notifications always stay.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        item(key = "note") {
            Text(
                "Clearing counts as swiping the notification away, so some chat apps treat those " +
                    "messages as seen. Turn those apps off here if that matters to you.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
            )
        }

        item(key = "types-header") { SectionHeader("App types") }
        items(types, key = { "type-${it.category.name}" }) { row ->
            val trackedApps = row.apps.filter { it.tracked }
            SwitchRow(
                title = row.category.label,
                summary = "${trackedApps.size} tracked ${if (trackedApps.size == 1) "app" else "apps"}",
                checked = row.clear,
                onCheckedChange = { onCategoryClearChange(row.category, it) },
                below = if (trackedApps.isEmpty()) null else ({ AppIconStack(trackedApps) }),
            )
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
            item(key = "loading") { ClearMessage("Loading apps…") }
        } else if (appsByCategory.isEmpty()) {
            item(key = "empty") { ClearMessage("No tracked apps match.") }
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
                    SwitchRow(
                        title = app.label,
                        summary = when (app.clearOverride) {
                            null -> "Same as ${app.category.label}"
                            true -> "Always cleared"
                            false -> "Never cleared"
                        },
                        checked = app.clear,
                        onCheckedChange = { onAppClearChange(app, it) },
                        leading = { AppIcon(iconPath = null, packageName = app.packageName, label = app.label, size = 36.dp) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ClearMessage(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(24.dp),
    )
}
