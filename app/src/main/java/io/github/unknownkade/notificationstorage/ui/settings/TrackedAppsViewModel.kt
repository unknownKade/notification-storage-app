package io.github.unknownkade.notificationstorage.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.unknownkade.notificationstorage.data.HistoryCleaner
import io.github.unknownkade.notificationstorage.data.apps.AppCategory
import io.github.unknownkade.notificationstorage.data.apps.AppCategoryResolver
import io.github.unknownkade.notificationstorage.data.apps.InstalledApp
import io.github.unknownkade.notificationstorage.data.apps.InstalledApps
import io.github.unknownkade.notificationstorage.data.apps.TrackingPolicy
import io.github.unknownkade.notificationstorage.data.db.AppCount
import io.github.unknownkade.notificationstorage.data.db.AppRuleDao
import io.github.unknownkade.notificationstorage.data.db.AppRuleEntity
import io.github.unknownkade.notificationstorage.data.db.NotificationDao
import io.github.unknownkade.notificationstorage.data.settings.CaptureSettingsRepository
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class TrackedApp(
    val packageName: String,
    val label: String,
    val category: AppCategory,
    val storedCount: Int,
    /** The app's own choice, or null when it follows its type. */
    val override: Boolean?,
    val tracked: Boolean,
)

data class CategoryRow(
    val category: AppCategory,
    val tracked: Boolean,
    val appCount: Int,
    /** The type's apps, most stored first, for the icon stack. */
    val apps: List<TrackedApp> = emptyList(),
) {
    /** Stored notifications from all of the type's apps, hidden ones included. */
    val storedCount: Int get() = apps.sumOf { it.storedCount }
}

data class TrackedAppsState(
    val loading: Boolean = true,
    val categories: List<CategoryRow> = emptyList(),
    /** Sorted by type, then most stored first. */
    val apps: List<TrackedApp> = emptyList(),
)

@HiltViewModel
class TrackedAppsViewModel @Inject constructor(
    private val installedApps: InstalledApps,
    private val resolver: AppCategoryResolver,
    private val repository: CaptureSettingsRepository,
    private val appRuleDao: AppRuleDao,
    private val cleaner: HistoryCleaner,
    dao: NotificationDao,
) : ViewModel() {

    private val installed = MutableStateFlow<List<InstalledApp>?>(null)

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    val state: StateFlow<TrackedAppsState> = combine(
        installed.filterNotNull(),
        dao.observeAppCounts(),
        appRuleDao.observeAll(),
        repository.settings.filterNotNull(),
        _query,
    ) { installed, counts, rules, settings, query ->
        val apps = buildApps(installed, counts, rules, settings.trackedCategories)
        TrackedAppsState(
            loading = false,
            categories = AppCategory.entries.map { category ->
                val inCategory = apps.filter { it.category == category }
                CategoryRow(
                    category = category,
                    tracked = category in settings.trackedCategories,
                    appCount = inCategory.size,
                    apps = inCategory,
                )
            },
            apps = apps.filter { it.matches(query) },
        )
    }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TrackedAppsState())

    /** Reloads the installed apps; call when the screen opens. */
    fun refresh() {
        viewModelScope.launch {
            installed.value = withContext(Dispatchers.IO) { installedApps.launchable() }
        }
    }

    fun setQuery(query: String) {
        _query.value = query
    }

    fun setCategoryTracked(category: AppCategory, tracked: Boolean) {
        viewModelScope.launch { repository.setCategoryTracked(category, tracked) }
    }

    fun setAppTracked(app: TrackedApp, tracked: Boolean) {
        viewModelScope.launch {
            val categories = repository.current().trackedCategories
            appRuleDao.setTracked(app.packageName, TrackingPolicy.overrideFor(tracked, app.category, categories))
        }
    }

    /** Moves the app's stored notifications to the cache. */
    fun deleteStored(app: TrackedApp) {
        viewModelScope.launch { cleaner.deleteApps(listOf(app.packageName)) }
    }

    /** Moves the stored notifications of every app of the type to the cache. */
    fun deleteStoredCategory(row: CategoryRow) {
        val packages = row.apps.filter { it.storedCount > 0 }.map { it.packageName }
        viewModelScope.launch { cleaner.deleteApps(packages) }
    }

    /** Installed apps, plus apps that have stored notifications or their own setting. */
    private fun buildApps(
        installed: List<InstalledApp>,
        counts: List<AppCount>,
        rules: List<AppRuleEntity>,
        trackedCategories: Set<AppCategory>,
    ): List<TrackedApp> {
        val labels = installed.associate { it.packageName to it.label }
        val countByPackage = counts.associateBy { it.packageName }
        val overrides = rules.filter { it.tracked != null }.associate { it.packageName to it.tracked }
        val packages = labels.keys + countByPackage.keys + overrides.keys
        return packages.map { pkg ->
            val category = resolver.categoryOf(pkg)
            val override = overrides[pkg]
            TrackedApp(
                packageName = pkg,
                label = labels[pkg]
                    ?: countByPackage[pkg]?.appLabel?.takeIf { it.isNotBlank() }
                    ?: installedApps.labelOf(pkg)
                    ?: pkg,
                category = category,
                storedCount = countByPackage[pkg]?.notificationCount ?: 0,
                override = override,
                tracked = TrackingPolicy.isTracked(category, trackedCategories, override),
            )
        }.sortedWith(
            compareBy<TrackedApp> { it.category.ordinal }
                .thenByDescending { it.storedCount }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.label },
        )
    }

    private fun TrackedApp.matches(query: String): Boolean =
        query.isBlank() || label.contains(query.trim(), ignoreCase = true) ||
            packageName.contains(query.trim(), ignoreCase = true)
}
