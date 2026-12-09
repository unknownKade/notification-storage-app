package io.github.unknownkade.notificationstorage

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import io.github.unknownkade.notificationstorage.data.settings.ColorPalette
import io.github.unknownkade.notificationstorage.data.settings.ThemeMode
import io.github.unknownkade.notificationstorage.ui.MainViewModel
import io.github.unknownkade.notificationstorage.ui.history.CardStyle
import io.github.unknownkade.notificationstorage.ui.history.DetailSheet
import io.github.unknownkade.notificationstorage.ui.history.HistoryActions
import io.github.unknownkade.notificationstorage.ui.history.HistoryScreen
import io.github.unknownkade.notificationstorage.ui.history.HistoryViewModel
import io.github.unknownkade.notificationstorage.ui.onboarding.NotificationAccess
import io.github.unknownkade.notificationstorage.ui.onboarding.OnboardingScreen
import io.github.unknownkade.notificationstorage.ui.settings.BatteryOptimization
import io.github.unknownkade.notificationstorage.ui.settings.ClearAppsScreen
import io.github.unknownkade.notificationstorage.ui.settings.DeviceStatus
import io.github.unknownkade.notificationstorage.ui.settings.SettingsActions
import io.github.unknownkade.notificationstorage.ui.settings.SettingsScreen
import io.github.unknownkade.notificationstorage.ui.settings.SettingsViewModel
import io.github.unknownkade.notificationstorage.ui.settings.TrackedAppsScreen
import io.github.unknownkade.notificationstorage.ui.settings.TrackedAppsViewModel
import io.github.unknownkade.notificationstorage.ui.theme.NotificationStorageTheme
import io.github.unknownkade.notificationstorage.ui.theme.appColors
import io.github.unknownkade.notificationstorage.ui.theme.isDark
import kotlinx.coroutines.launch

/** Full screens. The detail sheet opens over the history list. */
private enum class Screen { History, Settings, TrackedApps, ClearApps }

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
            val themeSettings by settingsViewModel.settings.collectAsStateWithLifecycle()
            val darkTheme = (themeSettings?.themeMode ?: ThemeMode.AUTO).isDark()
            // Status and navigation bar icons follow the app's theme, not only the system's.
            DisposableEffect(darkTheme) {
                val style = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT) {
                    darkTheme
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }
            NotificationStorageTheme(darkTheme = darkTheme, palette = themeSettings?.palette ?: ColorPalette.CLASSIC) {
                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                    viewModel.refreshAccess()
                    settingsViewModel.refreshStatus()
                }
                val accessGranted by viewModel.accessGranted.collectAsStateWithLifecycle()
                val connected by viewModel.listenerConnected.collectAsStateWithLifecycle()
                val settings by settingsViewModel.settings.collectAsStateWithLifecycle()

                var screen by rememberSaveable { mutableStateOf(Screen.History) }
                BackHandler(enabled = screen != Screen.History) {
                    screen = if (screen == Screen.TrackedApps || screen == Screen.ClearApps) Screen.Settings else Screen.History
                }

                // The entry whose detail sheet is showing, or null.
                var detailEntryId by rememberSaveable { mutableStateOf<Long?>(null) }
                val snackbarHostState = remember { SnackbarHostState() }

                LaunchedEffect(Unit) {
                    historyViewModel.openFailures.collect { entry ->
                        Toast.makeText(
                            this@MainActivity,
                            "Couldn't open ${entry.appLabel.ifBlank { entry.packageName }}",
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }

                LaunchedEffect(Unit) {
                    historyViewModel.removed.collect { entry ->
                        // Each deletion gets its own message; a newer one replaces the one showing.
                        // Deleted entries stay in the cache either way, until it's emptied.
                        snackbarHostState.currentSnackbarData?.dismiss()
                        launch {
                            val result = snackbarHostState.showSnackbar(
                                message = "Moved to cache",
                                actionLabel = "Undo",
                                duration = SnackbarDuration.Short,
                            )
                            if (result == SnackbarResult.ActionPerformed) historyViewModel.undoRemove(entry)
                        }
                    }
                }

                val colors = appColors
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = colors.bg,
                    snackbarHost = {
                        SnackbarHost(snackbarHostState) { data ->
                            Snackbar(
                                snackbarData = data,
                                shape = RoundedCornerShape(14.dp),
                                containerColor = colors.snackBg,
                                contentColor = colors.snackFg,
                                actionColor = colors.snackAccent,
                            )
                        }
                    },
                ) { padding ->
                    val contentModifier = Modifier.padding(padding)
                    if (!accessGranted) {
                        OnboardingScreen(
                            onOpenNotificationAccess = { NotificationAccess.openSettings(this) },
                            onOpenAppInfo = { NotificationAccess.openAppInfo(this) },
                            modifier = contentModifier,
                        )
                    } else {
                    // History, Settings and Tracked apps slide between each other.
                    AnimatedContent(
                        targetState = screen,
                        transitionSpec = {
                            val forward = targetState.ordinal > initialState.ordinal
                            val spec = tween<IntOffset>(460, easing = CubicBezierEasing(0.2f, 0.9f, 0.2f, 1f))
                            (slideInHorizontally(spec) { if (forward) it else -it / 3 } + fadeIn(tween(300)))
                                .togetherWith(slideOutHorizontally(spec) { if (forward) -it / 3 else it } + fadeOut(tween(300)))
                        },
                        label = "screen",
                    ) { shown ->
                    when (shown) {
                        Screen.Settings -> settings?.let { current ->
                            LaunchedEffect(Unit) { trackedAppsViewModel.refresh() }
                            val storedCount by settingsViewModel.storedCount.collectAsStateWithLifecycle()
                            val cacheStats by settingsViewModel.cacheStats.collectAsStateWithLifecycle()
                            val storage by settingsViewModel.storage.collectAsStateWithLifecycle()
                            val batteryExempt by settingsViewModel.batteryExempt.collectAsStateWithLifecycle()
                            val tracked by trackedAppsViewModel.state.collectAsStateWithLifecycle()
                            SettingsScreen(
                                settings = current,
                                categories = tracked.categories,
                                storedCount = storedCount,
                                cacheStats = cacheStats,
                                storage = storage,
                                status = DeviceStatus(accessGranted, connected, batteryExempt),
                                actions = SettingsActions(
                                    onBack = { screen = Screen.History },
                                    onOpenTrackedApps = { screen = Screen.TrackedApps },
                                    onOpenClearApps = { screen = Screen.ClearApps },
                                    onOpenNotificationAccess = { NotificationAccess.openSettings(this@MainActivity) },
                                    onOpenBatterySettings = { BatteryOptimization.openSettings(this@MainActivity) },
                                    onCaptureEnabledChange = settingsViewModel::setCaptureEnabled,
                                    onIgnoreOngoingChange = settingsViewModel::setIgnoreOngoing,
                                    onKeepAllUpdatesChange = settingsViewModel::setKeepAllUpdates,
                                    onHideContentChange = settingsViewModel::setHideContent,
                                    onClearFromShadeChange = settingsViewModel::setClearFromShade,
                                    onDeleteClearsShadeChange = settingsViewModel::setDeleteClearsShade,
                                    onRetentionDaysChange = settingsViewModel::setRetentionDays,
                                    onCacheDaysChange = settingsViewModel::setCacheDays,
                                    onThemeModeChange = settingsViewModel::setThemeMode,
                                    onPaletteChange = settingsViewModel::setPalette,
                                    onCategoryTrackedChange = trackedAppsViewModel::setCategoryTracked,
                                    onEmptyCache = settingsViewModel::emptyCache,
                                    onDeleteAll = settingsViewModel::deleteAll,
                                    onDeveloperModeChange = settingsViewModel::setDeveloperMode,
                                ),
                                modifier = contentModifier,
                            )
                        }

                        Screen.TrackedApps -> {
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

                        Screen.ClearApps -> {
                            LaunchedEffect(Unit) { trackedAppsViewModel.refresh() }
                            val state by trackedAppsViewModel.state.collectAsStateWithLifecycle()
                            val query by trackedAppsViewModel.query.collectAsStateWithLifecycle()
                            ClearAppsScreen(
                                state = state,
                                query = query,
                                onBack = { screen = Screen.Settings },
                                onQueryChange = trackedAppsViewModel::setQuery,
                                onCategoryClearChange = trackedAppsViewModel::setCategoryCleared,
                                onAppClearChange = trackedAppsViewModel::setAppCleared,
                                modifier = contentModifier,
                            )
                        }

                        Screen.History -> {
                            val state by historyViewModel.state.collectAsStateWithLifecycle()
                            val query by historyViewModel.query.collectAsStateWithLifecycle()
                            val historyActions = remember {
                                HistoryActions(
                                    onOpen = historyViewModel::open,
                                    onShowDetail = { detailEntryId = it.id },
                                    onSetStarred = historyViewModel::setStarred,
                                    onMarkRead = historyViewModel::markRead,
                                    onMoveToFolder = historyViewModel::moveToFolder,
                                    onMoveToNewFolder = historyViewModel::moveToNewFolder,
                                    onRemove = historyViewModel::remove,
                                    onRenameFolder = historyViewModel::renameFolder,
                                    onDeleteFolder = historyViewModel::deleteFolder,
                                )
                            }
                            HistoryScreen(
                                state = state,
                                query = query,
                                listenerConnected = connected,
                                hideContent = settings?.hideContent ?: false,
                                style = CardStyle(
                                    concise = settings?.conciseCards ?: true,
                                    unfoldAll = settings?.unfoldAll ?: false,
                                    onConciseChange = settingsViewModel::setConciseCards,
                                    onUnfoldAllChange = settingsViewModel::setUnfoldAll,
                                    developerMode = settings?.developerMode ?: false,
                                ),
                                onQueryChange = historyViewModel::setQuery,
                                onSelectCollection = historyViewModel::selectCollection,
                                onOptionsChange = historyViewModel::setListOptions,
                                actions = historyActions,
                                onOpenSettings = { screen = Screen.Settings },
                                modifier = contentModifier,
                            )
                            detailEntryId?.let { entryId ->
                                val entryFlow = remember(entryId) { historyViewModel.observeEntry(entryId) }
                                val entry by entryFlow.collectAsStateWithLifecycle(initialValue = null)
                                DetailSheet(
                                    entry = entry,
                                    hasLiveIntent = entry?.let(historyViewModel::hasLiveIntent) ?: false,
                                    onDismiss = { detailEntryId = null },
                                    onOpen = historyViewModel::open,
                                )
                            }
                        }
                    }
                    }
                    }
                }
            }
        }
    }
}
