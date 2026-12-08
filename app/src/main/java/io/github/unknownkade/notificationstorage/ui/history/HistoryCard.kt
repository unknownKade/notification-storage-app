package io.github.unknownkade.notificationstorage.ui.history

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import io.github.unknownkade.notificationstorage.R
import io.github.unknownkade.notificationstorage.data.db.NotificationEntity
import io.github.unknownkade.notificationstorage.ui.theme.appColors
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException

/** The design's ease for growing, folding and unfolding. */
internal val EaseOutSoft = CubicBezierEasing(0.2f, 0.9f, 0.2f, 1f)

/** How far a card must be swiped right before letting go deletes it. */
private val DELETE_THRESHOLD = 112.dp

/** What a card reports back: taps, hold-and-drag, deletion and its three action icons. */
class CardCallbacks(
    val onTap: () -> Unit,
    /** Hold, then drag: [onHoldDragStart], each step's total [onHoldDrag] in px since the start, then [onHoldDragEnd]. */
    val onHoldDragStart: () -> Unit,
    val onHoldDrag: (Float) -> Unit,
    val onHoldDragEnd: () -> Unit,
    val onDelete: () -> Unit,
    val onOpen: () -> Unit,
    val onMove: () -> Unit,
    /** Null hides the details icon (it shows only in developer mode). */
    val onDetails: (() -> Unit)?,
    val onStar: (Boolean) -> Unit,
)

/**
 * One notification card. [grow] runs from 0 (concise: one line; otherwise: text folded to
 * two lines) to 1 (the full card). [tuck] runs from 0 to 1 as the card slides under the one
 * above it in a folded stack, where it shows only as a plain layer in [tuckColor]. Swipe it
 * right to delete it: a red gradient bleeds in and the trash button clicks on past a
 * threshold, with a haptic tick.
 */
@Composable
fun NotificationCard(
    entry: NotificationEntity,
    folderName: String?,
    concise: Boolean,
    grow: Float,
    hideContent: Boolean,
    callbacks: CardCallbacks,
    modifier: Modifier = Modifier,
    tuck: Float = 0f,
    tuckColor: Color = appColors.layerA,
    interactive: Boolean = true,
    raised: Boolean = false,
) {
    val colors = appColors
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val current by rememberUpdatedState(callbacks)
    val thresholdPx = with(density) { DELETE_THRESHOLD.toPx() }

    val dx = remember(entry.id) { Animatable(0f) }
    var raw by remember(entry.id) { mutableStateOf(0f) }
    var armed by remember(entry.id) { mutableStateOf(false) }
    var gone by remember(entry.id) { mutableStateOf(false) }
    var width by remember { mutableStateOf(0) }
    var pressed by remember { mutableStateOf(false) }
    val pressScale by animateFloatAsState(
        if (pressed) 0.975f else 1f,
        spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "pressScale",
    )

    val swipe = dx.value.coerceAtLeast(0f)
    val progress = (swipe / thresholdPx).coerceIn(0f, 1f)
    val eased = progress * progress * (3 - 2 * progress)
    val isArmed = gone || armed
    val trackStart = if (isArmed) 1f else 0.10f + 0.55f * eased
    val bleed = if (isArmed) 0.85f else 0.35f * eased
    val reach = with(density) { (if (isArmed) 300.dp else 40.dp + 220.dp * eased).toPx() }
    val showing = swipe > 0.5f

    val cardColor = lerp(colors.card, tuckColor, tuck)
    // While swiping, the card's left corners square off, so no rounded edge shows against the red.
    val leftCorner = 18.dp * (1f - (swipe / with(density) { 24.dp.toPx() }).coerceIn(0f, 1f))
    val loadedPicture = rememberPicture(entry.iconPath)
    // With "hide content" on, the picture shows only once the card is open.
    val picture = if (hideContent) null else loadedPicture
    val cardShape = RoundedCornerShape(topStart = leftCorner, bottomStart = leftCorner, topEnd = 18.dp, bottomEnd = 18.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { width = it.width }
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
                if (raised) {
                    shadowElevation = 3.dp.toPx()
                    shape = RoundedCornerShape(18.dp)
                }
            }
            .clip(RoundedCornerShape(18.dp))
            .drawBehind {
                if (showing || isArmed) {
                    // The red sits on the card's own color, not the screen background.
                    drawRect(cardColor)
                    drawRect(
                        Brush.horizontalGradient(
                            0f to colors.error.copy(alpha = trackStart),
                            1f to colors.error.copy(alpha = bleed),
                            startX = 0f,
                            endX = max(swipe, 1f),
                        ),
                    )
                }
            },
    ) {
        if (showing || isArmed) DeleteThumb(swipe, eased, isArmed, thresholdPx, Modifier.align(Alignment.CenterStart))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = dx.value }
                .clip(cardShape)
                .drawBehind {
                    drawRect(cardColor)
                    if (showing || isArmed) {
                        drawRect(
                            Brush.horizontalGradient(
                                0f to colors.error.copy(alpha = bleed),
                                0.35f to colors.error.copy(alpha = bleed * 0.45f),
                                1f to colors.error.copy(alpha = 0f),
                                startX = 0f,
                                endX = reach,
                            ),
                        )
                    }
                }
                .border(1.dp, colors.line.copy(alpha = tuck), cardShape)
                .then(
                    if (!interactive) {
                        Modifier
                    } else {
                        Modifier
                            .pointerInput(entry.id) {
                                detectTapGestures(
                                    onPress = {
                                        pressed = true
                                        tryAwaitRelease()
                                        pressed = false
                                    },
                                    onTap = { current.onTap() },
                                )
                            }
                            .pointerInput(entry.id) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        pressed = false
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        raw = 0f
                                        current.onHoldDragStart()
                                    },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        raw += amount.y
                                        current.onHoldDrag(raw)
                                    },
                                    onDragEnd = { current.onHoldDragEnd() },
                                    onDragCancel = { current.onHoldDragEnd() },
                                )
                            }
                            .pointerInput(entry.id) {
                                detectHorizontalDragGestures(
                                    onDragStart = {
                                        pressed = false
                                        raw = dx.value
                                    },
                                    onHorizontalDrag = { change, amount ->
                                        change.consume()
                                        raw += amount
                                        // Resists going left, and past one and a half thresholds.
                                        val next = when {
                                            raw < 0 -> raw * 0.18f
                                            raw > thresholdPx * 1.5f -> thresholdPx * 1.5f + (raw - thresholdPx * 1.5f) * 0.35f
                                            else -> raw
                                        }
                                        val nowArmed = if (armed) next > thresholdPx * 0.85f else next >= thresholdPx
                                        if (nowArmed != armed) {
                                            haptics.performHapticFeedback(
                                                if (nowArmed) HapticFeedbackType.GestureThresholdActivate else HapticFeedbackType.SegmentTick,
                                            )
                                            armed = nowArmed
                                        }
                                        scope.launch { dx.snapTo(next) }
                                    },
                                    onDragEnd = {
                                        if (armed) {
                                            gone = true
                                            scope.launch {
                                                dx.animateTo(
                                                    max(width.toFloat(), thresholdPx * 3),
                                                    tween(240, easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)),
                                                )
                                                current.onDelete()
                                            }
                                        } else {
                                            scope.launch { dx.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = 420f)) }
                                        }
                                    },
                                    onDragCancel = {
                                        armed = false
                                        scope.launch { dx.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = 420f)) }
                                    },
                                )
                            }
                    },
                )
                .padding(horizontal = 14.dp, vertical = (10f + 4f * (if (concise) grow else 1f)).dp),
        ) {
            Box(Modifier.graphicsLayer { alpha = 1f - tuck }) {
                if (concise) {
                    MorphLayout(
                        fraction = grow,
                        first = { ConciseRow(entry, hideContent, picture) },
                        second = { FullContent(entry, folderName, expanded = true, hideContent = false, callbacks = callbacks, picture = loadedPicture) },
                    )
                } else {
                    MorphLayout(
                        fraction = grow,
                        first = { FullContent(entry, folderName, expanded = false, hideContent = hideContent, callbacks = callbacks, picture = picture) },
                        second = { FullContent(entry, folderName, expanded = true, hideContent = false, callbacks = callbacks, picture = loadedPicture) },
                    )
                }
            }
        }
    }
}

/**
 * The trash icon behind a card being swiped, centered on the card's height. It clicks on like
 * a switch once armed: it turns solid and springs to full size.
 */
@Composable
private fun DeleteThumb(swipe: Float, eased: Float, armed: Boolean, thresholdPx: Float, modifier: Modifier = Modifier) {
    val colors = appColors
    val density = LocalDensity.current
    val tint by animateColorAsState(
        if (armed) colors.onError else colors.error.copy(alpha = 0.35f + 0.65f * eased),
        tween(160),
        label = "thumbTint",
    )
    val scale by animateFloatAsState(
        if (armed) 1f else 0.55f + 0.35f * eased,
        spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium),
        label = "thumbScale",
    )
    val x = with(density) { min(max(16.dp.toPx(), swipe - 56.dp.toPx()), thresholdPx * 0.5f).toDp() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .offset(x = x)
            .size(40.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
    ) {
        Icon(painterResource(R.drawable.ic_line_trash), contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
    }
}

/**
 * Shows [first] at [fraction] 0 and [second] at 1. In between, the height runs from one to
 * the other while [first] fades out and [second] fades and slides in, so a card grows
 * smoothly from one form into the other. Only the one in front takes touches.
 */
@Composable
private fun MorphLayout(fraction: Float, first: @Composable () -> Unit, second: @Composable () -> Unit) {
    val f = fraction.coerceIn(0f, 1f)
    val slide = with(LocalDensity.current) { 6.dp.toPx() }
    Layout(
        modifier = Modifier.clipToBounds(),
        content = {
            if (f < 1f) Box(Modifier.layoutId("first")) { first() }
            if (f > 0f) Box(Modifier.layoutId("second")) { second() }
        },
    ) { measurables, constraints ->
        val loose = constraints.copy(minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity)
        val a = measurables.firstOrNull { it.layoutId == "first" }?.measure(loose)
        val b = measurables.firstOrNull { it.layoutId == "second" }?.measure(loose)
        val heightA = a?.height ?: 0
        val heightB = b?.height ?: 0
        val height = when {
            a == null -> heightB
            b == null -> heightA
            else -> lerp(heightA.toFloat(), heightB.toFloat(), f).toInt()
        }
        val width = max(a?.width ?: 0, b?.width ?: 0).coerceIn(constraints.minWidth, constraints.maxWidth)
        layout(width, height.coerceIn(constraints.minHeight, constraints.maxHeight)) {
            val firstOnTop = f < 0.5f
            a?.placeWithLayer(0, 0, zIndex = if (firstOnTop) 1f else 0f) {
                alpha = (1f - f * 1.8f).coerceIn(0f, 1f)
            }
            b?.placeWithLayer(0, (-slide * (1f - f)).toInt(), zIndex = if (firstOnTop) 0f else 1f) {
                alpha = (f * 1.6f - 0.6f).coerceIn(0f, 1f)
            }
        }
    }
}

/** A concise card: icon, title, the text cut off with "…", an unread dot and the time. */
@Composable
private fun ConciseRow(entry: NotificationEntity, hideContent: Boolean, picture: ImageBitmap?) {
    val colors = appColors
    val label = entry.appLabel.ifBlank { entry.packageName }
    val unread = !entry.isRead
    val dotScale by animateFloatAsState(
        if (unread) 1f else 0.3f,
        spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMediumLow),
        label = "dotScale",
    )
    val dotAlpha by animateFloatAsState(if (unread) 1f else 0f, tween(200), label = "dotAlpha")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 28.dp),
    ) {
        AppIcon(iconPath = null, packageName = entry.packageName, label = label, size = 28.dp, shape = RoundedCornerShape(9.dp))
        Text(
            text = buildAnnotatedString {
                val title = entry.title?.takeIf { it.isNotBlank() } ?: label
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = colors.on)) { append(title) }
                append("  ")
                val body = if (hideContent) "Content hidden" else (entry.text ?: entry.bigText).orEmpty()
                withStyle(SpanStyle(color = colors.variant)) { append(body.replace('\n', ' ')) }
            },
            fontSize = 14.sp,
            lineHeight = 20.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (picture != null) NotificationPicture(picture, grown = false, size = 24.dp)
        if (unread || dotAlpha > 0f) Box(
            Modifier
                .size(8.dp)
                .graphicsLayer {
                    scaleX = dotScale
                    scaleY = dotScale
                    alpha = dotAlpha
                }
                .background(colors.mark, CircleShape),
        )
        Text(
            shortTimeLabel(entry.postTime, System.currentTimeMillis()),
            fontSize = 12.sp,
            color = colors.variant,
            maxLines = 1,
        )
    }
}

/** The full card: header with folder and star, title, text, and the three action icons. */
@Composable
private fun FullContent(
    entry: NotificationEntity,
    folderName: String?,
    expanded: Boolean,
    hideContent: Boolean,
    callbacks: CardCallbacks,
    picture: ImageBitmap?,
) {
    val colors = appColors
    val label = entry.appLabel.ifBlank { entry.packageName }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 8.dp),
        ) {
            AppIcon(iconPath = null, packageName = entry.packageName, label = label, size = 32.dp, shape = RoundedCornerShape(10.dp))
            Text(
                label,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = colors.on,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (folderName != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .widthIn(max = 110.dp)
                        .height(22.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .clickable(onClickLabel = "Move to another folder", onClick = callbacks.onMove)
                        .padding(horizontal = 4.dp)
                        .semantics(mergeDescendants = true) { contentDescription = "Folder: $folderName" },
                ) {
                    Icon(painterResource(R.drawable.ic_line_folder), contentDescription = null, tint = colors.variant, modifier = Modifier.size(12.dp))
                    Text(folderName, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.variant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (!entry.isRead) {
                Text(
                    "New",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onBadge,
                    modifier = Modifier
                        .background(colors.badge, RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            Text(shortTimeLabel(entry.postTime, System.currentTimeMillis()), fontSize = 12.sp, color = colors.variant, maxLines = 1)
            StarButton(entry.isFavorite) { callbacks.onStar(!entry.isFavorite) }
        }
        if (hideContent) {
            Text("Content hidden. Tap to show.", fontSize = 14.sp, lineHeight = 20.sp, color = colors.variant, maxLines = 1)
        } else {
            // The notification's own picture sits right of the message, and grows with the card.
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    entry.title?.takeIf { it.isNotBlank() }?.let {
                        Text(
                            it,
                            fontSize = 16.sp,
                            lineHeight = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.on,
                            maxLines = if (expanded) 3 else 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(bottom = 2.dp),
                        )
                    }
                    CardBody(entry, expanded)
                }
                if (picture != null) NotificationPicture(picture, grown = expanded, size = 44.dp, modifier = Modifier.padding(top = 2.dp))
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.End),
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp).offset(x = 6.dp, y = 6.dp),
        ) {
            ActionIcon(R.drawable.ic_line_open, "Open in app", colors.accent, callbacks.onOpen)
            ActionIcon(R.drawable.ic_line_folder, "Move to folder", colors.variant, callbacks.onMove)
            callbacks.onDetails?.let { ActionIcon(R.drawable.ic_line_info, "Details", colors.variant, it) }
        }
    }
}

/**
 * The notification's picture. Square ones (contact photos, avatars) are circles; others are
 * photos in a rounded box. [size] square normally (photos a little bigger); [grown], an
 * avatar is a 64dp circle and a photo 132×100.
 */
@Composable
private fun NotificationPicture(picture: ImageBitmap, grown: Boolean, size: Dp, modifier: Modifier = Modifier) {
    val ratio = picture.width.toFloat() / picture.height.coerceAtLeast(1)
    val avatar = ratio in 0.8f..1.25f
    val (width, height) = when {
        avatar && grown -> 64.dp to 64.dp
        avatar -> size to size
        grown -> 132.dp to 100.dp
        size > 24.dp -> size + 4.dp to size + 4.dp
        else -> size to size
    }
    Image(
        bitmap = picture,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(width, height)
            .clip(if (avatar) CircleShape else RoundedCornerShape(if (grown) 14.dp else if (size > 24.dp) 10.dp else 6.dp)),
    )
}

/** The saved picture at [iconPath], loaded off the main thread, or null if there's none to show. */
@Composable
private fun rememberPicture(iconPath: String?): ImageBitmap? {
    val picture by produceState<ImageBitmap?>(null, iconPath) {
        value = iconPath?.let { path ->
            withContext(Dispatchers.IO) {
                val bitmap = runCatching { BitmapFactory.decodeFile(path) }.getOrNull() ?: return@withContext null
                // Older entries saved the small status icon when there was no picture; skip those.
                val pixels = IntArray(bitmap.width * bitmap.height)
                bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                if (isMonochrome(pixels)) null else bitmap.asImageBitmap()
            }
        }
    }
    return picture
}

/** The text: two lines that fade out only when there's more, or more of it when expanded. */
@Composable
private fun CardBody(entry: NotificationEntity, expanded: Boolean) {
    val colors = appColors
    val messages = if (expanded) remember(entry.messagesJson) { recentMessages(entry.messagesJson) } else emptyList()
    val text = when {
        messages.isNotEmpty() -> messages.joinToString("\n") { (sender, body) -> if (sender.isNullOrBlank()) body else "$sender: $body" }
        expanded -> listOfNotNull(entry.bigText ?: entry.text, entry.subText).filter { it.isNotBlank() }.joinToString("\n")
        else -> entry.text ?: entry.bigText
    }
    if (text.isNullOrBlank()) return
    FadingText(text, maxLines = if (expanded) EXPANDED_TEXT_LINES else 2, color = colors.variant)
}

/** Text that fades out at the bottom only when it's cut off. */
@Composable
private fun FadingText(text: String, maxLines: Int, color: Color) {
    var overflows by remember(text, maxLines) { mutableStateOf(false) }
    Text(
        text,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Clip,
        onTextLayout = { overflows = it.hasVisualOverflow },
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                if (overflows) {
                    drawRect(
                        Brush.verticalGradient(
                            0.55f to Color.Black,
                            1f to Color.Transparent,
                            startY = 0f,
                            endY = size.height,
                        ),
                        topLeft = Offset.Zero,
                        size = size,
                        blendMode = BlendMode.DstIn,
                    )
                }
            },
    )
}

@Composable
private fun StarButton(starred: Boolean, onClick: () -> Unit) {
    val colors = appColors
    val scope = rememberCoroutineScope()
    val pop = remember { Animatable(1f) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .offset(x = 6.dp)
            .size(32.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClickLabel = if (starred) "Unstar" else "Star") {
                onClick()
                // Pops when starred, dips when unstarred, then settles.
                scope.launch {
                    pop.animateTo(if (starred) 0.8f else 1.4f, tween(if (starred) 100 else 130))
                    pop.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMedium))
                }
            }
            .semantics { contentDescription = if (starred) "Starred" else "Star" },
    ) {
        Icon(
            painterResource(if (starred) R.drawable.ic_line_star_filled else R.drawable.ic_line_star),
            contentDescription = null,
            tint = if (starred) colors.mark else colors.variant,
            modifier = Modifier
                .size(18.dp)
                .graphicsLayer {
                    scaleX = pop.value
                    scaleY = pop.value
                },
        )
    }
}

@Composable
private fun ActionIcon(@DrawableRes icon: Int, description: String, tint: Color, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClickLabel = description, onClick = onClick)
            .semantics { contentDescription = description },
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
    }
}

/**
 * Places a stack's cards. At [unfold] 0 the cards behind the first sit under it, each
 * peeking [peek] below the one in front (at most two show). At 1 they're laid out one under
 * another with [gap] between. Each card moves on its own slightly staggered schedule, from
 * [staggered].
 */
@Composable
fun StackLayout(
    unfold: Float,
    peek: Dp,
    gap: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val loose = constraints.copy(minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity)
        val placeables = measurables.map { it.measure(loose) }
        if (placeables.isEmpty()) return@Layout layout(constraints.minWidth, constraints.minHeight) {}
        val members = placeables.size - 1
        val gapPx = gap.toPx()
        val peekPx = peek.toPx()
        val ys = FloatArray(placeables.size)
        val fractions = FloatArray(placeables.size) { 1f }
        var openY = 0f
        var bottom = 0f
        placeables.forEachIndexed { i, p ->
            if (i == 0) {
                ys[0] = 0f
            } else {
                val s = staggered(unfold, i, members)
                fractions[i] = s
                val folded = placeables[0].height + peekPx * min(i, 2) - p.height
                ys[i] = lerp(folded, openY, s)
            }
            bottom = max(bottom, ys[i] + p.height)
            openY += p.height + gapPx
        }
        val width = placeables.maxOf { it.width }.coerceIn(constraints.minWidth, constraints.maxWidth)
        layout(width, bottom.toInt().coerceIn(constraints.minHeight, constraints.maxHeight)) {
            placeables.forEachIndexed { i, p ->
                val s = fractions[i]
                p.placeWithLayer(0, ys[i].toInt(), zIndex = (placeables.size - i).toFloat()) {
                    if (i > 0) {
                        val scale = 1f - 0.04f * min(i, 2) * (1f - s)
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                        // Cards past the second hide completely behind the stack.
                        alpha = if (i > 2) s else 1f
                    }
                }
            }
        }
    }
}

/** How far card [index] (1-based among [members] cards behind the top) has unfolded at [unfold]. */
fun staggered(unfold: Float, index: Int, members: Int): Float {
    if (members <= 1) return unfold.coerceIn(0f, 1f)
    // Each card starts a little after the one before; big stacks share a fixed total delay.
    val step = min(STAGGER, MAX_TOTAL_STAGGER / (members - 1))
    val spread = 1f + step * (members - 1)
    return (unfold * spread - step * (index - 1)).coerceIn(0f, 1f)
}

private const val STAGGER = 0.18f
private const val MAX_TOTAL_STAGGER = 0.6f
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
