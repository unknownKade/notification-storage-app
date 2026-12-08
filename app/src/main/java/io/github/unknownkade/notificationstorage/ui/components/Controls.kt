package io.github.unknownkade.notificationstorage.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.unknownkade.notificationstorage.ui.theme.appColors

/** A stroke icon from the design's set, tinted. */
@Composable
fun LineIcon(@DrawableRes icon: Int, modifier: Modifier = Modifier, size: Dp = 20.dp, tint: Color = appColors.on) {
    Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = modifier.size(size))
}

/** A square, bordered icon button, like the settings button beside the search field. */
@Composable
fun BoxIconButton(
    @DrawableRes icon: Int,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    selected: Boolean = false,
    badge: Boolean = false,
) {
    val colors = appColors
    val background by animateColorAsState(if (selected) colors.selection else colors.card, tween(260), label = "iconButtonBg")
    val content by animateColorAsState(if (selected) colors.onSelection else colors.on, tween(260), label = "iconButtonFg")
    val border by animateColorAsState(if (selected) colors.selection else colors.line, tween(260), label = "iconButtonBorder")
    val shape = RoundedCornerShape(if (size >= 44.dp) 14.dp else 12.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(background)
            .border(1.dp, border, shape)
            .clickable(role = Role.Button, onClickLabel = description, onClick = onClick)
            .semantics { contentDescription = description },
    ) {
        LineIcon(icon, size = if (size >= 44.dp) 20.dp else 18.dp, tint = content)
        val dotScale by animateFloatAsState(
            if (badge) 1f else 0.3f,
            spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow),
            label = "badgeScale",
        )
        val dotAlpha by animateFloatAsState(if (badge) 1f else 0f, tween(200), label = "badgeAlpha")
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(top = 5.dp, end = 5.dp)
                .size(7.dp)
                .graphicsLayer {
                    scaleX = dotScale
                    scaleY = dotScale
                    alpha = dotAlpha
                }
                .background(colors.accent, CircleShape),
        )
    }
}

/** The design's switch: a 44×26 pill whose knob springs across. */
@Composable
fun PillSwitch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val colors = appColors
    val track by animateColorAsState(if (checked) colors.accent else colors.line, tween(260), label = "switchTrack")
    val knobX by animateDpAsState(
        if (checked) 18.dp else 0.dp,
        spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow),
        label = "switchKnob",
    )
    val toggle = if (onCheckedChange != null) {
        Modifier.toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .size(width = 44.dp, height = 26.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(track)
            .then(toggle)
            .padding(3.dp),
    ) {
        Box(
            Modifier
                .offset(x = knobX)
                .size(20.dp)
                .shadow(2.dp, CircleShape)
                .background(Color.White, CircleShape),
        )
    }
}

/** Options in a row with a highlight that slides to the one picked. */
@Composable
fun SegmentedControl(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 42.dp,
) {
    val colors = appColors
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(13.dp))
            .background(colors.bg)
            .padding(3.dp),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val segment = maxWidth / options.size
            val indicatorX by animateDpAsState(
                segment * selected.coerceIn(0, options.lastIndex),
                spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
                label = "segmentIndicator",
            )
            Box(
                Modifier
                    .offset(x = indicatorX)
                    .width(segment)
                    .fillMaxHeight()
                    .background(colors.selection, RoundedCornerShape(10.dp)),
            )
            Row(Modifier.fillMaxSize()) {
                options.forEachIndexed { index, label ->
                    val isSelected = index == selected
                    val textColor by animateColorAsState(if (isSelected) colors.onSelection else colors.on, tween(300), label = "segmentText")
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .width(segment)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(10.dp))
                            .selectable(
                                selected = isSelected,
                                role = Role.RadioButton,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onSelect(index) },
                            ),
                    ) {
                        Text(
                            label,
                            color = textColor,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/** A white (or dark) rounded card on the screen background, as Settings uses. */
@Composable
fun SurfaceCard(modifier: Modifier = Modifier, padding: Dp = 16.dp, content: @Composable () -> Unit) {
    val colors = appColors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(if (colors.dark) 0.dp else 1.dp, RoundedCornerShape(20.dp), ambientColor = Color.Black.copy(alpha = 0.06f), spotColor = Color.Black.copy(alpha = 0.06f))
            .clip(RoundedCornerShape(20.dp))
            .background(colors.card)
            .padding(padding),
    ) { content() }
}
