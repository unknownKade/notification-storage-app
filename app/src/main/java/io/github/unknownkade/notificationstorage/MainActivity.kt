package io.github.unknownkade.notificationstorage

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import io.github.unknownkade.notificationstorage.ui.CapturingScreen
import io.github.unknownkade.notificationstorage.ui.MainViewModel
import io.github.unknownkade.notificationstorage.ui.onboarding.NotificationAccess
import io.github.unknownkade.notificationstorage.ui.onboarding.OnboardingScreen
import io.github.unknownkade.notificationstorage.ui.theme.NotificationStorageTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NotificationStorageTheme {
                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshAccess() }
                val accessGranted by viewModel.accessGranted.collectAsStateWithLifecycle()
                val connected by viewModel.listenerConnected.collectAsStateWithLifecycle()
                val savedCount by viewModel.savedCount.collectAsStateWithLifecycle()

                Scaffold(modifier = Modifier.fillMaxSize()) { padding ->
                    if (accessGranted) {
                        CapturingScreen(
                            savedCount = savedCount,
                            listenerConnected = connected,
                            modifier = Modifier.padding(padding),
                        )
                    } else {
                        OnboardingScreen(
                            onOpenNotificationAccess = { NotificationAccess.openSettings(this) },
                            onOpenAppInfo = { NotificationAccess.openAppInfo(this) },
                            modifier = Modifier.padding(padding),
                        )
                    }
                }
            }
        }
    }
}
