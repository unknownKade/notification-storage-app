package io.github.unknownkade.notificationstorage.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.unknownkade.notificationstorage.ui.theme.NotificationStorageTheme

/** Explains the app and sends the user to Settings to grant notification access. */
@Composable
fun OnboardingScreen(
    onOpenNotificationAccess: () -> Unit,
    onOpenAppInfo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        Text("Never lose a notification", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Notification Storage keeps a history of the notifications on this phone, so you " +
                "can find one after you've swiped it away and open it again.",
            style = MaterialTheme.typography.bodyLarge,
        )

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("What this app reads", style = MaterialTheme.typography.titleMedium)
                Text(
                    "To build the history, the app needs notification access. With it, the app " +
                        "can read the content of every notification, including messages and " +
                        "codes. Everything stays on this phone in an encrypted database. " +
                        "Nothing is uploaded, and the app never sends replies or dismisses " +
                        "notifications.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        Button(onClick = onOpenNotificationAccess, modifier = Modifier.fillMaxWidth()) {
            Text("Turn on notification access")
        }
        Text(
            "In Settings, turn on Notification Storage, then come back here.",
            style = MaterialTheme.typography.bodySmall,
        )

        Spacer(Modifier.height(8.dp))
        Text(
            "Is the switch greyed out? If you installed the app outside the Play Store, open " +
                "App info, tap the ⋮ menu, choose \"Allow restricted settings\", then try again.",
            style = MaterialTheme.typography.bodySmall,
        )
        TextButton(onClick = onOpenAppInfo) { Text("Open App info") }
    }
}

@Preview(showBackground = true)
@Composable
private fun OnboardingScreenPreview() {
    NotificationStorageTheme {
        OnboardingScreen(onOpenNotificationAccess = {}, onOpenAppInfo = {})
    }
}
