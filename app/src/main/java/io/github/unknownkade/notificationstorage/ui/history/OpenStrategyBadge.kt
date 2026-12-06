package io.github.unknownkade.notificationstorage.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.unknownkade.notificationstorage.data.db.OpenStrategy

/** Badge text for each strategy (spec section 3.4). */
fun OpenStrategy.badgeLabel(): String = when (this) {
    OpenStrategy.LIVE_PENDING_INTENT -> "Exact"
    OpenStrategy.ADAPTER -> "Exact"
    OpenStrategy.URL -> "Link"
    OpenStrategy.LAUNCH_APP -> "Opens app"
}

/** Shows how the entry opened last time it was tapped. */
@Composable
fun OpenStrategyBadge(strategy: OpenStrategy, modifier: Modifier = Modifier) {
    val exact = strategy == OpenStrategy.LIVE_PENDING_INTENT || strategy == OpenStrategy.ADAPTER
    val colors = MaterialTheme.colorScheme
    Text(
        text = strategy.badgeLabel(),
        style = MaterialTheme.typography.labelSmall,
        color = if (exact) colors.onPrimaryContainer else colors.onSurfaceVariant,
        modifier = modifier
            .background(
                color = if (exact) colors.primaryContainer else colors.surfaceVariant,
                shape = RoundedCornerShape(6.dp),
            )
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}
