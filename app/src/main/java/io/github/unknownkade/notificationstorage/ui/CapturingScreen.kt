package io.github.unknownkade.notificationstorage.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Placeholder home screen until the history list lands. */
@Composable
fun CapturingScreen(
    savedCount: Int,
    listenerConnected: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            if (listenerConnected) "Saving your notifications" else "Waiting for Android to connect…",
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(
            when (savedCount) {
                1 -> "1 notification saved"
                else -> "$savedCount notifications saved"
            },
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}
