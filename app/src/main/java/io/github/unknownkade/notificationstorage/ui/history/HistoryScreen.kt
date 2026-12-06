package io.github.unknownkade.notificationstorage.ui.history

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.unknownkade.notificationstorage.data.db.NotificationEntity
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

/**
 * The history list (spec section 6.2): newest first, search, filter by app, app icons and the
 * open-strategy badge. Tap a row to open it; long-press, or tap "Extras", to see its raw extras.
 */
@Composable
fun HistoryScreen(
    state: HistoryState,
    query: String,
    selectedPackage: String?,
    listenerConnected: Boolean,
    hideContent: Boolean,
    onQueryChange: (String) -> Unit,
    onSelectPackage: (String?) -> Unit,
    onOpen: (NotificationEntity) -> Unit,
    onShowExtras: (NotificationEntity) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        if (!listenerConnected) {
            Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Waiting for Android to connect. New notifications aren't being saved yet.",
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("Search notifications") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onOpenSettings) { Text("Settings") }
        }
        if (state.apps.size > 1) {
            AppFilterRow(state.apps, selectedPackage, onSelectPackage)
        }
        when {
            state.loading -> Unit
            state.totalCount == 0 -> EmptyMessage("No notifications saved yet. New ones will appear here.")
            state.entries.isEmpty() -> EmptyMessage("Nothing matches.")
            else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(state.entries, key = { it.id }) { entry ->
                    HistoryRow(
                        entry = entry,
                        hideContent = hideContent,
                        onOpen = { onOpen(entry) },
                        onShowExtras = { onShowExtras(entry) },
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun AppFilterRow(
    apps: List<AppOption>,
    selectedPackage: String?,
    onSelectPackage: (String?) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            FilterChip(
                selected = selectedPackage == null,
                onClick = { onSelectPackage(null) },
                label = { Text("All apps") },
            )
        }
        items(apps, key = { it.packageName }) { app ->
            FilterChip(
                selected = selectedPackage == app.packageName,
                onClick = {
                    onSelectPackage(if (selectedPackage == app.packageName) null else app.packageName)
                },
                label = { Text(app.label) },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HistoryRow(
    entry: NotificationEntity,
    hideContent: Boolean,
    onOpen: () -> Unit,
    onShowExtras: () -> Unit,
) {
    val label = entry.appLabel.ifBlank { entry.packageName }
    // With "hide content" on, the first tap reveals the row and the next one opens it.
    var revealed by rememberSaveable(entry.id) { mutableStateOf(false) }
    val hidden = hideContent && !revealed
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClickLabel = if (hidden) "Show content" else "Open",
                onLongClickLabel = "Show raw extras",
                onLongClick = onShowExtras,
                onClick = { if (hidden) revealed = true else onOpen() },
            )
            .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        AppIcon(iconPath = entry.iconPath, packageName = entry.packageName, label = label)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Text(
                    text = " · " + formatPostTime(entry.postTime),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                entry.lastOpenStrategy?.let {
                    Spacer(Modifier.width(8.dp))
                    OpenStrategyBadge(it)
                }
            }
            if (hidden) {
                Text(
                    text = "Content hidden. Tap to show.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            } else entry.title?.takeIf { it.isNotBlank() }?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (entry.isRead) FontWeight.Normal else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!hidden) (entry.text ?: entry.bigText)?.takeIf { it.isNotBlank() }?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (!hidden) TextButton(onClick = onShowExtras) { Text("Extras") }
    }
}

@Composable
private fun EmptyMessage(text: String) {
    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Time only for today, otherwise date and time. */
@Composable
private fun formatPostTime(postTime: Long): String {
    val formats = remember {
        DateFormat.getTimeInstance(DateFormat.SHORT) to
            DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
    }
    val today = Calendar.getInstance()
    val posted = Calendar.getInstance().apply { timeInMillis = postTime }
    val sameDay = today.get(Calendar.YEAR) == posted.get(Calendar.YEAR) &&
        today.get(Calendar.DAY_OF_YEAR) == posted.get(Calendar.DAY_OF_YEAR)
    return (if (sameDay) formats.first else formats.second).format(Date(postTime))
}
