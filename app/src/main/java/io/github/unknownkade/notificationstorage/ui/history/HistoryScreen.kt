package io.github.unknownkade.notificationstorage.ui.history

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.unknownkade.notificationstorage.R
import io.github.unknownkade.notificationstorage.data.db.FolderEntity
import io.github.unknownkade.notificationstorage.data.db.NotificationEntity
import java.text.DateFormat
import java.util.Calendar
import java.util.Date
import org.json.JSONArray
import org.json.JSONException

/** What the history list can do with an entry or a folder. */
class HistoryActions(
    val onOpen: (NotificationEntity) -> Unit,
    val onShowDetail: (NotificationEntity) -> Unit,
    val onSetStarred: (NotificationEntity, Boolean) -> Unit,
    val onMoveToFolder: (NotificationEntity, Long?) -> Unit,
    val onMoveToNewFolder: (NotificationEntity, String) -> Unit,
    val onRemove: (NotificationEntity) -> Unit,
    val onRenameFolder: (Long, String) -> Unit,
    val onDeleteFolder: (Long) -> Unit,
)

/**
 * The history list (spec section 6.2): newest first, search, filter by app, starred or folder,
 * app icons and the open-strategy badge. Tap a row to expand it, like a notification in the
 * shade: it shows more of the content and a row of actions (open, star, move to folder,
 * detail, delete). Long-press a row for its detail sheet; swipe it right to delete it.
 * Sort, date and unread filters sit above the list.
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
    onSelectCollection: (HistoryCollection) -> Unit,
    onOptionsChange: (ListOptions) -> Unit,
    actions: HistoryActions,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // One row is expanded at a time; tapping another one moves the expansion there.
    var expandedId by rememberSaveable { mutableStateOf<Long?>(null) }
    var moveEntryId by rememberSaveable { mutableStateOf<Long?>(null) }
    val folderNames = remember(state.folders) { state.folders.associate { it.id to it.name } }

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
        if (state.totalCount > 0) {
            CollectionRow(state.folders, state.collection, onSelectCollection)
        }
        (state.collection as? HistoryCollection.Folder)?.let { selected ->
            state.folders.firstOrNull { it.id == selected.id }?.let { folder ->
                FolderBar(folder, actions.onRenameFolder, actions.onDeleteFolder)
            }
        }
        if (state.apps.size > 1) {
            AppFilterRow(state.apps, selectedPackage, onSelectPackage)
        }
        if (state.totalCount > 0) {
            ListControlsRow(state.options, state.entries.size, onOptionsChange)
        }
        when {
            state.loading -> Unit
            state.totalCount == 0 -> EmptyMessage("No notifications saved yet. New ones will appear here.")
            state.entries.isEmpty() -> EmptyMessage(
                when (state.collection) {
                    HistoryCollection.Starred -> "No starred notifications. Tap one, then the star."
                    is HistoryCollection.Folder -> "This folder is empty. Tap a notification, then the folder icon."
                    HistoryCollection.All -> "Nothing matches."
                },
                action = if (state.options.filtering) {
                    "Clear filters" to { onOptionsChange(state.options.copy(dateRange = DateRange.ALL, unreadOnly = false)) }
                } else {
                    null
                },
            )
            else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(state.entries, key = { it.id }) { entry ->
                    Column(modifier = Modifier.animateItem()) {
                        SwipeToDelete(entry, onDelete = actions.onRemove) {
                            HistoryRow(
                                entry = entry,
                                folderName = entry.folderId?.let(folderNames::get),
                                hideContent = hideContent,
                                expanded = expandedId == entry.id,
                                onToggle = { expandedId = if (expandedId == entry.id) null else entry.id },
                                onMove = { moveEntryId = entry.id },
                                actions = actions,
                            )
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    val moveEntry = moveEntryId?.let { id -> state.entries.firstOrNull { it.id == id } }
    if (moveEntry != null) {
        MoveToFolderDialog(
            folders = state.folders,
            currentFolderId = moveEntry.folderId,
            onMove = { folderId ->
                actions.onMoveToFolder(moveEntry, folderId)
                moveEntryId = null
            },
            onCreate = { name ->
                actions.onMoveToNewFolder(moveEntry, name)
                moveEntryId = null
            },
            onDismiss = { moveEntryId = null },
        )
    }
}

/**
 * Swiping a row to the right deletes it (into the cache, with an Undo message). The row's
 * background shows red with "Delete" while it's being swiped.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeToDelete(
    entry: NotificationEntity,
    onDelete: (NotificationEntity) -> Unit,
    content: @Composable () -> Unit,
) {
    val state = rememberSwipeToDismissBoxState(positionalThreshold = { distance -> distance * SWIPE_THRESHOLD })
    // A row that comes back through Undo starts in place, not swiped away.
    LaunchedEffect(entry.id) {
        if (state.currentValue != SwipeToDismissBoxValue.Settled) state.snapTo(SwipeToDismissBoxValue.Settled)
    }
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = true,
        enableDismissFromEndToStart = false,
        onDismiss = { direction ->
            if (direction == SwipeToDismissBoxValue.StartToEnd) onDelete(entry)
        },
        backgroundContent = {
            val swiping = state.dismissDirection == SwipeToDismissBoxValue.StartToEnd
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (swiping) MaterialTheme.colorScheme.errorContainer else Color.Transparent)
                    .padding(horizontal = 24.dp),
            ) {
                if (swiping) {
                    Icon(
                        painterResource(R.drawable.ic_action_delete),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "Delete",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
        },
    ) {
        content()
    }
}

private const val SWIPE_THRESHOLD = 0.35f

/** Sort order, date range and unread filter, with how many entries are showing. */
@Composable
private fun ListControlsRow(options: ListOptions, shown: Int, onChange: (ListOptions) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
    ) {
        MenuChip(
            label = options.sort.label,
            selected = options.sort != SortOrder.NEWEST,
            choices = SortOrder.entries,
            choiceLabel = { it.label },
            current = options.sort,
            onChoose = { onChange(options.copy(sort = it)) },
        )
        MenuChip(
            label = options.dateRange.label,
            selected = options.dateRange != DateRange.ALL,
            choices = DateRange.entries,
            choiceLabel = { it.label },
            current = options.dateRange,
            onChoose = { onChange(options.copy(dateRange = it)) },
        )
        FilterChip(
            selected = options.unreadOnly,
            onClick = { onChange(options.copy(unreadOnly = !options.unreadOnly)) },
            label = { Text("Unread") },
        )
        Text(
            if (shown == 1) "1 shown" else "$shown shown",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** A chip that opens a menu of [choices]; highlighted when [selected]. */
@Composable
private fun <T> MenuChip(
    label: String,
    selected: Boolean,
    choices: List<T>,
    choiceLabel: (T) -> String,
    current: T,
    onChoose: (T) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = selected,
            onClick = { open = true },
            label = { Text("$label ▾", maxLines = 1) },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            choices.forEach { choice ->
                DropdownMenuItem(
                    text = {
                        Text(
                            choiceLabel(choice),
                            fontWeight = if (choice == current) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    },
                    onClick = {
                        open = false
                        onChoose(choice)
                    },
                )
            }
        }
    }
}

/** All, Starred, then each folder. */
@Composable
private fun CollectionRow(
    folders: List<FolderEntity>,
    selected: HistoryCollection,
    onSelect: (HistoryCollection) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            FilterChip(
                selected = selected == HistoryCollection.All,
                onClick = { onSelect(HistoryCollection.All) },
                label = { Text("All") },
            )
        }
        item {
            FilterChip(
                selected = selected == HistoryCollection.Starred,
                onClick = { onSelect(HistoryCollection.Starred) },
                label = { Text("Starred") },
                leadingIcon = { SmallIcon(R.drawable.ic_action_star) },
            )
        }
        items(folders, key = { it.id }) { folder ->
            val folderCollection = HistoryCollection.Folder(folder.id)
            FilterChip(
                selected = selected == folderCollection,
                onClick = {
                    onSelect(if (selected == folderCollection) HistoryCollection.All else folderCollection)
                },
                label = { Text(folder.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { SmallIcon(R.drawable.ic_action_folder) },
            )
        }
    }
}

/** Rename and delete for the folder being viewed. */
@Composable
private fun FolderBar(
    folder: FolderEntity,
    onRename: (Long, String) -> Unit,
    onDelete: (Long) -> Unit,
) {
    var renaming by rememberSaveable(folder.id) { mutableStateOf(false) }
    var deleting by rememberSaveable(folder.id) { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
    ) {
        Text(
            folder.name,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = { renaming = true }) { Text("Rename") }
        TextButton(onClick = { deleting = true }) { Text("Delete folder") }
    }
    if (renaming) {
        FolderNameDialog(
            title = "Rename folder",
            initial = folder.name,
            confirmLabel = "Rename",
            onConfirm = { name ->
                onRename(folder.id, name)
                renaming = false
            },
            onDismiss = { renaming = false },
        )
    }
    if (deleting) {
        ConfirmDialog(
            title = "Delete \"${folder.name}\"?",
            text = "The notifications in it are kept and go back to no folder.",
            confirmLabel = "Delete",
            onConfirm = {
                onDelete(folder.id)
                deleting = false
            },
            onDismiss = { deleting = false },
        )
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
    folderName: String?,
    hideContent: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    onMove: () -> Unit,
    actions: HistoryActions,
    modifier: Modifier = Modifier,
) {
    val label = entry.appLabel.ifBlank { entry.packageName }
    // With "hide content" on, content shows only while the row is expanded.
    val hidden = hideContent && !expanded
    // Opaque, so the red swipe-to-delete background shows only beside the row as it moves.
    val background = if (expanded) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surface
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(background)
            .combinedClickable(
                onClickLabel = if (expanded) "Collapse" else "Expand",
                onLongClickLabel = "Show detail",
                onLongClick = { actions.onShowDetail(entry) },
                onClick = onToggle,
            )
            .animateContentSize()
            .padding(start = 16.dp, top = 12.dp, bottom = if (expanded) 4.dp else 12.dp, end = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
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
                    if (entry.isFavorite) {
                        Spacer(Modifier.width(6.dp))
                        SmallIcon(R.drawable.ic_action_star, tint = MaterialTheme.colorScheme.primary, description = "Starred")
                    }
                }
                if (hidden) {
                    Text(
                        text = "Content hidden. Tap to show.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                } else {
                    RowContent(entry, expanded)
                }
                if (expanded && folderName != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                        SmallIcon(R.drawable.ic_action_folder, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(4.dp))
                        Text(
                            folderName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            ActionRow(entry, onMove, actions)
        }
    }
}

/** Title and text: a short preview when collapsed, more of it when expanded. */
@Composable
private fun RowContent(entry: NotificationEntity, expanded: Boolean) {
    entry.title?.takeIf { it.isNotBlank() }?.let {
        Text(
            text = it,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (entry.isRead) FontWeight.Normal else FontWeight.SemiBold,
            maxLines = if (expanded) 3 else 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    val body = if (expanded) entry.bigText ?: entry.text else entry.text ?: entry.bigText
    val messages = if (expanded) remember(entry.messagesJson) { recentMessages(entry.messagesJson) } else emptyList()
    if (messages.isNotEmpty()) {
        messages.forEach { (sender, text) ->
            Text(
                text = if (sender.isNullOrBlank()) text else "$sender: $text",
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    } else {
        body?.takeIf { it.isNotBlank() }?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = if (expanded) EXPANDED_TEXT_LINES else 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    if (expanded) {
        entry.subText?.takeIf { it.isNotBlank() }?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ActionRow(entry: NotificationEntity, onMove: () -> Unit, actions: HistoryActions) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 44.dp, top = 4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        ActionIcon(R.drawable.ic_action_open, "Open in app") { actions.onOpen(entry) }
        if (entry.isFavorite) {
            ActionIcon(R.drawable.ic_action_star, "Unstar", tint = MaterialTheme.colorScheme.primary) {
                actions.onSetStarred(entry, false)
            }
        } else {
            ActionIcon(R.drawable.ic_action_star_border, "Star") { actions.onSetStarred(entry, true) }
        }
        ActionIcon(R.drawable.ic_action_folder, "Move to folder", onClick = onMove)
        ActionIcon(R.drawable.ic_action_detail, "Detail") { actions.onShowDetail(entry) }
        ActionIcon(R.drawable.ic_action_delete, "Delete") { actions.onRemove(entry) }
    }
}

@Composable
private fun ActionIcon(
    icon: Int,
    description: String,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick) {
        Icon(painterResource(icon), contentDescription = description, tint = tint)
    }
}

@Composable
private fun SmallIcon(icon: Int, tint: Color = MaterialTheme.colorScheme.onSurfaceVariant, description: String? = null) {
    Icon(painterResource(icon), contentDescription = description, tint = tint, modifier = Modifier.size(16.dp))
}

private const val EXPANDED_TEXT_LINES = 8
private const val EXPANDED_MESSAGES = 4

/** The last few MessagingStyle messages as (sender, text), oldest first, or empty if none. */
private fun recentMessages(messagesJson: String?): List<Pair<String?, String>> {
    if (messagesJson.isNullOrBlank()) return emptyList()
    return try {
        val array = JSONArray(messagesJson)
        (0 until array.length())
            .mapNotNull { i ->
                val message = array.optJSONObject(i) ?: return@mapNotNull null
                val text = message.optString("text").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                message.optString("sender").takeIf { it.isNotBlank() && it != "null" } to text
            }
            .takeLast(EXPANDED_MESSAGES)
    } catch (e: JSONException) {
        emptyList()
    }
}

@Composable
private fun EmptyMessage(text: String, action: Pair<String, () -> Unit>? = null) {
    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            action?.let { (label, onClick) -> TextButton(onClick = onClick) { Text(label) } }
        }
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
