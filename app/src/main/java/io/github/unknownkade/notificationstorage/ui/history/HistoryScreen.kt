package io.github.unknownkade.notificationstorage.ui.history

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.unknownkade.notificationstorage.R
import io.github.unknownkade.notificationstorage.data.db.FolderEntity
import io.github.unknownkade.notificationstorage.data.db.NotificationEntity
import io.github.unknownkade.notificationstorage.ui.components.BoxIconButton
import io.github.unknownkade.notificationstorage.ui.components.LineIcon
import io.github.unknownkade.notificationstorage.ui.components.PillSwitch
import io.github.unknownkade.notificationstorage.ui.components.SegmentedControl
import io.github.unknownkade.notificationstorage.ui.theme.appColors
import kotlinx.coroutines.launch

/** What the history list can do with an entry or a folder. */
class HistoryActions(
    val onOpen: (NotificationEntity) -> Unit,
    val onShowDetail: (NotificationEntity) -> Unit,
    val onSetStarred: (NotificationEntity, Boolean) -> Unit,
    val onMarkRead: (NotificationEntity) -> Unit,
    val onMoveToFolder: (NotificationEntity, Long?) -> Unit,
    val onMoveToNewFolder: (NotificationEntity, String) -> Unit,
    val onRemove: (NotificationEntity) -> Unit,
    val onRenameFolder: (Long, String) -> Unit,
    val onDeleteFolder: (Long) -> Unit,
)

/** The card style and stack choices from the filter panel, kept in settings. */
class CardStyle(
    val concise: Boolean,
    val unfoldAll: Boolean,
    val onConciseChange: (Boolean) -> Unit,
    val onUnfoldAllChange: (Boolean) -> Unit,
    /** Developer mode shows each card's details icon. */
    val developerMode: Boolean = false,
)

/**
 * The history list as cards (design direction C): a search field and settings button, the
 * All / Starred / folder chips with a filter panel behind the icon at their end, then the
 * cards. Concise cards are one line and grow into the full card on a tap or on hold and drag
 * down. Same-app notifications in a row stack; hold and drag down to unfold a stack, up to
 * fold it. Swipe a card right to delete it into the cache.
 */
@Composable
fun HistoryScreen(
    state: HistoryState,
    query: String,
    listenerConnected: Boolean,
    hideContent: Boolean,
    style: CardStyle,
    onQueryChange: (String) -> Unit,
    onSelectCollection: (HistoryCollection) -> Unit,
    onOptionsChange: (ListOptions) -> Unit,
    actions: HistoryActions,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = appColors
    var filtersOpen by rememberSaveable { mutableStateOf(false) }
    var moveEntryId by rememberSaveable { mutableStateOf<Long?>(null) }
    val folderNames = remember(state.folders) { state.folders.associate { it.id to it.name } }
    // Which cards are grown (concise) or unfolded (full cards), and which stacks the user
    // opened or closed by hand; stacks not in the map follow "Unfold all".
    val grown = remember { mutableStateMapOf<Long, Boolean>() }
    val stackOpen = remember { mutableStateMapOf<Long, Boolean>() }
    LaunchedEffect(style.unfoldAll) {
        stackOpen.clear()
        if (!style.unfoldAll) grown.clear()
    }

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
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SearchField(query, onQueryChange, Modifier.weight(1f))
                BoxIconButton(R.drawable.ic_line_settings, "Settings", onOpenSettings)
            }
            ChipRow(
                folders = state.folders,
                selected = state.collection,
                onSelect = onSelectCollection,
                filtersOpen = filtersOpen,
                filtersChanged = state.options.changed,
                onToggleFilters = { filtersOpen = !filtersOpen },
            )
            AnimatedVisibility(
                visible = filtersOpen,
                enter = expandVertically(tween(380, easing = EaseOutSoft)) + fadeIn(tween(260)),
                exit = shrinkVertically(tween(380, easing = EaseOutSoft)) + fadeOut(tween(200)),
            ) {
                FilterPanel(state.options, onOptionsChange, style)
            }
            (state.collection as? HistoryCollection.Folder)?.let { selected ->
                state.folders.firstOrNull { it.id == selected.id }?.let { folder ->
                    FolderBar(folder, actions.onRenameFolder, actions.onDeleteFolder)
                }
            }
        }
        when {
            state.loading -> Unit
            state.totalCount == 0 -> EmptyMessage("No notifications saved yet. New ones will appear here.")
            state.entries.isEmpty() -> EmptyMessage(
                when (state.collection) {
                    HistoryCollection.Starred -> "No starred notifications. Grow a card, then tap its star."
                    is HistoryCollection.Folder -> "This folder is empty. Use a card's folder icon to move one here."
                    HistoryCollection.All -> "Nothing matches."
                },
                action = if (state.options.filtering || query.isNotBlank()) {
                    "Clear filters" to {
                        onQueryChange("")
                        onOptionsChange(state.options.copy(unreadOnly = false))
                    }
                } else {
                    null
                },
            )
            else -> LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(if (style.concise) 8.dp else 10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(state.stacks, key = { it.key }) { stack ->
                    StackItem(
                        stack = stack,
                        open = stackOpen[stack.key] ?: style.unfoldAll,
                        onOpenChange = { stackOpen[stack.key] = it },
                        grown = grown,
                        concise = style.concise,
                        developerMode = style.developerMode,
                        hideContent = hideContent,
                        folderNames = folderNames,
                        actions = actions,
                        onMove = { moveEntryId = it.id },
                        modifier = Modifier.animateItem(
                            fadeInSpec = tween(260),
                            placementSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow),
                            fadeOutSpec = tween(200),
                        ),
                    )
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

/** How a hold-and-drag on a card is being used. */
private sealed interface HoldDrag {
    /** Folding or unfolding the whole stack, from [base] (0 folded, 1 open). */
    data class Stack(val base: Float) : HoldDrag

    /** Growing or shrinking one card, from [base]. */
    data class Grow(val id: Long, val base: Float) : HoldDrag
}

/**
 * A stack of same-app cards (or a single card). Folded, the cards behind the top one peek
 * 8dp below it, with "+ N more from App" under them. Hold and drag down to unfold, with the
 * top card growing into the full card as the rest slide down one after another; drag up on
 * any card of an open stack, or tap "Show less", to fold it again.
 */
@Composable
private fun StackItem(
    stack: EntryStack,
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    grown: SnapshotStateMap<Long, Boolean>,
    concise: Boolean,
    developerMode: Boolean,
    hideContent: Boolean,
    folderNames: Map<Long, String>,
    actions: HistoryActions,
    onMove: (NotificationEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = appColors
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val isStack = stack.members.isNotEmpty()
    val members = stack.members.size

    val unfold = remember { Animatable(if (open) 1f else 0f) }
    val growAnims = remember { HashMap<Long, Animatable<Float, AnimationVector1D>>() }
    fun growAnim(id: Long): Animatable<Float, AnimationVector1D> = growAnims.getOrPut(id) { Animatable(if (grown[id] == true) 1f else 0f) }
    var drag by remember { mutableStateOf<HoldDrag?>(null) }
    var over by remember { mutableStateOf(false) }

    fun animateUnfold(to: Boolean) = scope.launch {
        unfold.animateTo(
            if (to) 1f else 0f,
            if (to) {
                tween(560 + 80 * (members - 1).coerceIn(0, 4), easing = CubicBezierEasing(0.5f, 0f, 0.2f, 1f))
            } else {
                tween(1100, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))
            },
        )
    }

    fun animateGrow(id: Long, to: Boolean) = scope.launch {
        growAnim(id).animateTo(if (to) 1f else 0f, tween(420, easing = EaseOutSoft))
    }

    fun setOpen(to: Boolean) {
        onOpenChange(to)
        if (to) {
            grown[stack.head.id] = true
            actions.onMarkRead(stack.head)
        } else {
            stack.entries.forEach { grown[it.id] = false }
        }
    }

    // Follows changes made elsewhere: "Unfold all", "Show less", a tap or a drag let go.
    LaunchedEffect(open) { if (drag == null && unfold.targetValue != (if (open) 1f else 0f)) animateUnfold(open) }
    stack.entries.forEach { entry ->
        val target = grown[entry.id] == true
        LaunchedEffect(entry.id, target) {
            if (drag == null) growAnim(entry.id).animateTo(if (target) 1f else 0f, tween(420, easing = EaseOutSoft))
        }
    }

    val unfoldValue = if (isStack) unfold.value else 1f
    val folded = isStack && unfoldValue < 0.99f

    Column(modifier = modifier.fillMaxWidth()) {
        StackLayout(unfold = unfoldValue, peek = 8.dp, gap = if (concise) 8.dp else 10.dp) {
            stack.entries.forEachIndexed { index, entry ->
                val id = entry.id
                // The top card grows along with the stack while it's being dragged open or shut.
                val grow = when {
                    index == 0 && isStack && drag is HoldDrag.Stack -> unfold.value.coerceIn(0f, 1f)
                    else -> growAnim(id).value
                }
                val tuck = if (index == 0) 0f else 1f - staggered(unfoldValue, index, members)
                val callbacks = CardCallbacks(
                    onTap = {
                        if (index == 0 && isStack && !open) {
                            setOpen(true)
                            animateUnfold(true)
                        } else {
                            val next = grown[id] != true
                            grown[id] = next
                            if (next) actions.onMarkRead(entry)
                        }
                    },
                    onHoldDragStart = {
                        over = false
                        drag = if (isStack && index == 0 && !open) {
                            HoldDrag.Stack(0f)
                        } else {
                            HoldDrag.Grow(id, if (grown[id] == true) 1f else 0f)
                        }
                    },
                    onHoldDrag = holdDrag@{ dy ->
                        val started = drag ?: return@holdDrag
                        // In an open stack, pushing up folds it, unless this card is grown and can shrink first.
                        val mode = if (started is HoldDrag.Grow && isStack && open && dy < 0 && (index == 0 || grown[id] != true)) {
                            HoldDrag.Stack(1f).also { drag = it }
                        } else {
                            started
                        }
                        val stackMode = mode is HoldDrag.Stack
                        val base = when (mode) {
                            is HoldDrag.Stack -> mode.base
                            is HoldDrag.Grow -> mode.base
                        }
                        // Folding an open stack by pushing up is half again as sensitive, so a
                        // short flick of about 17dp is enough.
                        val distance = if (stackMode) (if (base > 0.5f && dy < 0) 170.dp / 1.5f else 170.dp) else 110.dp
                        val px = with(density) { distance.toPx() }
                        var f = base + dy / px
                        if (f > 1f) f = 1f + (f - 1f) * (if (stackMode) 0.3f else 0.15f)
                        if (f < 0f) f *= if (stackMode) 0.25f else 0.15f
                        val nowOver = f > snapPoint(base)
                        if (nowOver != over) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        over = nowOver
                        val target = if (stackMode) unfold else growAnim((mode as HoldDrag.Grow).id)
                        val value = if (stackMode) f else f.coerceIn(0f, 1f)
                        scope.launch { target.snapTo(value) }
                    },
                    onHoldDragEnd = {
                        when (val mode = drag) {
                            is HoldDrag.Stack -> {
                                val openIt = unfold.value > snapPoint(mode.base)
                                // The top card takes over from the stack's progress before it settles.
                                scope.launch { growAnim(stack.head.id).snapTo(unfold.value.coerceIn(0f, 1f)) }
                                drag = null
                                setOpen(openIt)
                                animateUnfold(openIt)
                                animateGrow(stack.head.id, openIt)
                                stack.members.forEach { if (!openIt) animateGrow(it.id, false) }
                            }
                            is HoldDrag.Grow -> {
                                val g = growAnim(mode.id).value > snapPoint(mode.base)
                                drag = null
                                grown[mode.id] = g
                                if (g) actions.onMarkRead(entry)
                                animateGrow(mode.id, g)
                            }
                            null -> Unit
                        }
                    },
                    onDelete = { actions.onRemove(entry) },
                    onOpen = { actions.onOpen(entry) },
                    onMove = { onMove(entry) },
                    onDetails = if (developerMode) ({ actions.onShowDetail(entry) }) else null,
                    onStar = { actions.onSetStarred(entry, it) },
                )
                NotificationCard(
                    entry = entry,
                    folderName = entry.folderId?.let(folderNames::get),
                    concise = concise,
                    grow = grow,
                    hideContent = hideContent,
                    callbacks = callbacks,
                    tuck = tuck,
                    tuckColor = if (index == 1) colors.layerA else colors.layerB,
                    interactive = index == 0 || !folded,
                    raised = index == 0 && folded,
                )
            }
        }
        if (isStack) {
            val label = stack.head.appLabel.ifBlank { stack.head.packageName }
            MoreButton(
                text = if (open) "Show less" else "+ $members more from $label",
                open = open,
                onClick = {
                    setOpen(!open)
                    animateUnfold(!open)
                },
            )
        }
    }
}

/**
 * Where a hold-and-drag snaps the other way: opening from closed ([base] 0) needs 35% of the
 * way; closing from open needs only 15%, so a short drag up folds or shrinks.
 */
private fun snapPoint(base: Float): Float = if (base > 0.5f) 0.85f else 0.35f

/** "+ N more from App" under a folded stack, "Show less" under an open one. */
@Composable
private fun MoreButton(text: String, open: Boolean, onClick: () -> Unit) {
    val colors = appColors
    val rotation by animateFloatAsState(if (open) 180f else 0f, tween(380, easing = EaseOutSoft), label = "chevron")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .padding(top = if (open) 6.dp else 4.dp)
            .height(30.dp)
            .clip(RoundedCornerShape(15.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { stateDescription = if (open) "Unfolded" else "Folded" }
            .padding(start = 14.dp, end = 10.dp),
    ) {
        AnimatedContent(
            targetState = text,
            transitionSpec = {
                (fadeIn(tween(320, delayMillis = 120)) + slideInVertically(tween(320, delayMillis = 120)) { it / 3 })
                    .togetherWith(fadeOut(tween(160)))
            },
            label = "moreText",
        ) { shown ->
            Text(shown, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.accent, maxLines = 1)
        }
        LineIcon(
            R.drawable.ic_line_chevron_down,
            size = 14.dp,
            tint = colors.accent,
            modifier = Modifier.graphicsLayer { rotationZ = rotation },
        )
    }
}

/** The search field: a bordered box with a search icon. */
@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val colors = appColors
    val shape = RoundedCornerShape(14.dp)
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        textStyle = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, color = colors.on),
        cursorBrush = SolidColor(colors.accent),
        modifier = modifier,
        decorationBox = { field ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .height(48.dp)
                    .background(colors.card, shape)
                    .border(1.dp, colors.line, shape)
                    .padding(horizontal = 14.dp),
            ) {
                LineIcon(R.drawable.ic_line_search, tint = colors.variant)
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text("Search notifications", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = colors.variant, maxLines = 1)
                    }
                    field()
                }
                ClearButton(visible = query.isNotEmpty()) { onQueryChange("") }
            }
        },
    )
}

/** A small round × that clears the search; it pops in once there's text. */
@Composable
private fun ClearButton(visible: Boolean, onClick: () -> Unit) {
    val colors = appColors
    val scale by animateFloatAsState(
        if (visible) 1f else 0.4f,
        spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "clearScale",
    )
    val alpha by animateFloatAsState(if (visible) 1f else 0f, tween(180), label = "clearAlpha")
    if (!visible && alpha == 0f) return
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(22.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
            }
            .background(colors.variant, androidx.compose.foundation.shape.CircleShape)
            .clip(androidx.compose.foundation.shape.CircleShape)
            .clickable(enabled = visible, role = Role.Button, onClickLabel = "Clear search", onClick = onClick),
    ) {
        LineIcon(R.drawable.ic_line_close, size = 12.dp, tint = colors.card)
    }
}

/** All, Starred, then each folder, with the filter button at the end. */
@Composable
private fun ChipRow(
    folders: List<FolderEntity>,
    selected: HistoryCollection,
    onSelect: (HistoryCollection) -> Unit,
    filtersOpen: Boolean,
    filtersChanged: Boolean,
    onToggleFilters: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
        ) {
            Chip("All", selected == HistoryCollection.All) { onSelect(HistoryCollection.All) }
            Chip("Starred", selected == HistoryCollection.Starred) { onSelect(HistoryCollection.Starred) }
            folders.forEach { folder ->
                val collection = HistoryCollection.Folder(folder.id)
                Chip(folder.name, selected == collection) {
                    onSelect(if (selected == collection) HistoryCollection.All else collection)
                }
            }
        }
        Spacer(Modifier.width(6.dp))
        BoxIconButton(
            R.drawable.ic_line_filter,
            if (filtersOpen) "Hide filters" else "Filters",
            onToggleFilters,
            size = 36.dp,
            selected = filtersOpen,
            badge = filtersChanged,
        )
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = appColors
    val shape = RoundedCornerShape(12.dp)
    val background by animateColorAsState(if (selected) colors.selection else colors.card, tween(260), label = "chipBg")
    val content by animateColorAsState(if (selected) colors.onSelection else colors.on, tween(260), label = "chipFg")
    val border by animateColorAsState(if (selected) colors.selection else colors.line, tween(260), label = "chipBorder")
    val scale by animateFloatAsState(
        if (selected) 1.03f else 1f,
        spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "chipScale",
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .height(36.dp)
            .widthIn(max = 160.dp)
            .background(background, shape)
            .border(1.dp, border, shape)
            .clip(shape)
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { stateDescription = if (selected) "Selected" else "" }
            .padding(horizontal = 12.dp),
    ) {
        Text(
            label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Sort (time or name, and which way round), unread only, concise cards and unfold all. */
@Composable
private fun FilterPanel(options: ListOptions, onChange: (ListOptions) -> Unit, style: CardStyle) {
    val colors = appColors
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.card, RoundedCornerShape(18.dp))
            .border(1.dp, colors.line.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
            .padding(14.dp),
    ) {
        Text("Sort", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.variant, letterSpacing = 0.24.sp)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 4.dp),
        ) {
            SegmentedControl(
                options = listOf("Time", "Name"),
                selected = if (options.sort.byName) 1 else 0,
                onSelect = { index ->
                    val byName = index == 1
                    if (byName != options.sort.byName) onChange(options.copy(sort = SortOrder.of(byName)))
                },
                height = 40.dp,
                modifier = Modifier.weight(1f),
            )
            DirectionButton(options.sort) { onChange(options.copy(sort = options.sort.reversed())) }
        }
        SwitchLine("Unread only", options.unreadOnly) { onChange(options.copy(unreadOnly = it)) }
        SwitchLine("Concise cards", style.concise, style.onConciseChange)
        SwitchLine("Unfold all", style.unfoldAll, style.onUnfoldAllChange)
    }
}

/** The arrow beside Time/Name: shows the direction and reverses it. */
@Composable
private fun DirectionButton(sort: SortOrder, onClick: () -> Unit) {
    val colors = appColors
    // The arrow points down for newest first and for Z–A, as in the design.
    val rotation by animateFloatAsState(
        if (sort == SortOrder.NEWEST || sort == SortOrder.NAME_ZA) 0f else 180f,
        spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
        label = "directionArrow",
    )
    val description = when (sort) {
        SortOrder.NEWEST -> "newest first"
        SortOrder.OLDEST -> "oldest first"
        SortOrder.NAME_AZ -> "A to Z"
        SortOrder.NAME_ZA -> "Z to A"
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .height(40.dp)
            .background(colors.bg, RoundedCornerShape(13.dp))
            .clip(RoundedCornerShape(13.dp))
            .clickable(role = Role.Button, onClickLabel = "Reverse order", onClick = onClick)
            .semantics { stateDescription = description }
            .padding(horizontal = 12.dp),
    ) {
        LineIcon(R.drawable.ic_line_arrow_down, size = 16.dp, modifier = Modifier.graphicsLayer { rotationZ = rotation })
        Text(sort.label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.on, modifier = Modifier.widthIn(min = 44.dp))
    }
}

@Composable
private fun SwitchLine(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val colors = appColors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 36.dp)
            .clickable(role = Role.Switch, onClickLabel = label) { onChange(!checked) }
            .semantics { stateDescription = if (checked) "On" else "Off" },
    ) {
        Text(label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.on, modifier = Modifier.weight(1f))
        PillSwitch(checked = checked, onCheckedChange = null)
    }
}

/** Rename and delete for the folder being viewed. */
@Composable
private fun FolderBar(
    folder: FolderEntity,
    onRename: (Long, String) -> Unit,
    onDelete: (Long) -> Unit,
) {
    val colors = appColors
    var renaming by rememberSaveable(folder.id) { mutableStateOf(false) }
    var deleting by rememberSaveable(folder.id) { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Icon(painterResource(R.drawable.ic_line_folder), contentDescription = null, tint = colors.variant, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            folder.name,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = colors.on,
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
private fun EmptyMessage(text: String, action: Pair<String, () -> Unit>? = null) {
    val colors = appColors
    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.variant)
            action?.let { (label, onClick) ->
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .height(36.dp)
                        .background(colors.card, RoundedCornerShape(12.dp))
                        .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button, onClick = onClick)
                        .padding(horizontal = 14.dp),
                ) {
                    Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.on)
                }
            }
        }
    }
}
