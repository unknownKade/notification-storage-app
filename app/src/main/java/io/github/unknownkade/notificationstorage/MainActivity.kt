package io.github.unknownkade.notificationstorage

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import io.github.unknownkade.notificationstorage.ui.MainViewModel
import io.github.unknownkade.notificationstorage.ui.debug.RawExtrasScreen
import io.github.unknownkade.notificationstorage.ui.history.HistoryScreen
import io.github.unknownkade.notificationstorage.ui.history.HistoryViewModel
import io.github.unknownkade.notificationstorage.ui.onboarding.NotificationAccess
import io.github.unknownkade.notificationstorage.ui.onboarding.OnboardingScreen
import io.github.unknownkade.notificationstorage.ui.settings.BatteryOptimization
import io.github.unknownkade.notificationstorage.ui.settings.DeviceStatus
import io.github.unknownkade.notificationstorage.ui.settings.SettingsScreen
import io.github.unknownkade.notificationstorage.ui.settings.SettingsViewModel
import io.github.unknownkade.notificationstorage.ui.settings.TrackedAppsScreen
import io.github.unknownkade.notificationstorage.ui.settings.TrackedAppsViewModel
import io.github.unknownkade.notificationstorage.ui.theme.NotificationStorageTheme

/** Screens other than the raw extras view, which opens over the history list. */
private enum class Screen { History, Settings, TrackedApps }

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private val historyViewModel: HistoryViewModel by viewModels()
    private val settingsViewModel: SettingsViewModel by viewModels()
    private val trackedAppsViewModel: TrackedAppsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NotificationStorageTheme {
                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                    viewModel.refreshAccess()
                    settingsViewModel.refreshStatus()
                }
                val accessGranted by viewModel.accessGranted.collectAsStateWithLifecycle()
                val connected by viewModel.listenerConnected.collectAsStateWithLifecycle()
                val settings by settingsViewModel.settings.collectAsStateWithLifecycle()

                var screen by rememberSaveable { mutableStateOf(Screen.History) }
                BackHandler(enabled = screen != Screen.History) {
                    screen = if (screen == Screen.TrackedApps) Screen.Settings else Screen.History
                }

                // The entry whose raw extras are showing, or null for the history list.
                var extrasEntryId by rememberSaveable { mutableStateOf<Long?>(null) }
                BackHandler(enabled = extrasEntryId != null) { extrasEntryId = null }

                LaunchedEffect(Unit) {
                    historyViewModel.openFailures.collect { entry ->
                        Toast.makeText(
                            this@MainActivity,
                            "Couldn't open ${entry.appLabel.ifBlank { entry.packageName }}",
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }

                Scaffold(modifier = Modifier.fillMaxSize()) { padding ->
                    val contentModifier = Modifier.padding(padding)
                    val entryId = extrasEntryId
                    when {
                        !accessGranted -> OnboardingScreen(
                            onOpenNotificationAccess = { NotificationAccess.openSettings(this) },
                            onOpenAppInfo = { NotificationAccess.openAppInfo(this) },
                            modifier = contentModifier,
                        )

                        entryId != null -> {
                            val entryFlow = remember(entryId) { historyViewModel.observeEntry(entryId) }
                            val entry by entryFlow.collectAsStateWithLifecycle(initialValue = null)
                            RawExtrasScreen(
                                entry = entry,
                                hasLiveIntent = entry?.let(historyViewModel::hasLiveIntent) ?: false,
                                onBack = { extrasEntryId = null },
                                onOpen = historyViewModel::open,
                                modifier = contentModifier,
                            )
                        }

                        screen == Screen.Settings -> settings?.let { current ->
                            val storedCount by settingsViewModel.storedCount.collectAsStateWithLifecycle()
                            val batteryExempt by settingsViewModel.batteryExempt.collectAsStateWithLifecycle()
                            SettingsScreen(
                                settings = current,
                                storedCount = storedCount,
                                status = DeviceStatus(accessGranted, connected, batteryExempt),
                                onBack = { screen = Screen.History },
                                onOpenTrackedApps = { screen = Screen.TrackedApps },
                                onOpenNotificationAccess = { NotificationAccess.openSettings(this) },
                                onOpenBatterySettings = { BatteryOptimization.openSettings(this) },
                                onCaptureEnabledChange = settingsViewModel::setCaptureEnabled,
                                onIgnoreOngoingChange = settingsViewModel::setIgnoreOngoing,
                                onKeepAllUpdatesChange = settingsViewModel::setKeepAllUpdates,
                                onHideContentChange = settingsViewModel::setHideContent,
                                onRetentionDaysChange = settingsViewModel::setRetentionDays,
                                onDeleteAll = settingsViewModel::deleteAll,
                                modifier = contentModifier,
                            )
                        }

                        screen == Screen.TrackedApps -> {
                            LaunchedEffect(Unit) { trackedAppsViewModel.refresh() }
                            val state by trackedAppsViewModel.state.collectAsStateWithLifecycle()
                            val query by trackedAppsViewModel.query.collectAsStateWithLifecycle()
                            TrackedAppsScreen(
                                state = state,
                                query = query,
                                onBack = { screen = Screen.Settings },
                                onQueryChange = trackedAppsViewModel::setQuery,
                                onCategoryTrackedChange = trackedAppsViewModel::setCategoryTracked,
                                onAppTrackedChange = trackedAppsViewModel::setAppTracked,
                                onDeleteStored = trackedAppsViewModel::deleteStored,
                                modifier = contentModifier,
                            )
                        }

                        else -> {
                            val state by historyViewModel.state.collectAsStateWithLifecycle()
                            val query by historyViewModel.query.collectAsStateWithLifecycle()
                            val selectedPackage by historyViewModel.selectedPackage.collectAsStateWithLifecycle()
                            HistoryScreen(
                                state = state,
                                query = query,
                                selectedPackage = selectedPackage,
                                listenerConnected = connected,
                                hideContent = settings?.hideContent ?: false,
                                onQueryChange = historyViewModel::setQuery,
                                onSelectPackage = historyViewModel::selectPackage,
                                onOpen = historyViewModel::open,
                                onShowExtras = { extrasEntryId = it.id },
                                onOpenSettings = { screen = Screen.Settings },
                                modifier = contentModifier,
                            )
                        }
                    }
                }
            }
        }
    }
}
