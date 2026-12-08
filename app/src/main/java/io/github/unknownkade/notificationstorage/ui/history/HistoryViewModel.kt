package io.github.unknownkade.notificationstorage.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.unknownkade.notificationstorage.data.HistoryCleaner
import io.github.unknownkade.notificationstorage.data.apps.AppCategoryResolver
import io.github.unknownkade.notificationstorage.data.apps.TrackingPolicy
import io.github.unknownkade.notificationstorage.data.db.AppRuleDao
import io.github.unknownkade.notificationstorage.data.db.FolderDao
import io.github.unknownkade.notificationstorage.data.db.FolderEntity
import io.github.unknownkade.notificationstorage.data.db.NotificationDao
import io.github.unknownkade.notificationstorage.data.db.NotificationEntity
import io.github.unknownkade.notificationstorage.data.settings.CaptureSettingsRepository
import io.github.unknownkade.notificationstorage.open.NotificationOpener
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HistoryState(
    val entries: List<NotificationEntity> = emptyList(),
    /** [entries] with runs from the same app stacked, in the plain newest-first view only. */
    val stacks: List<EntryStack> = emptyList(),
    val folders: List<FolderEntity> = emptyList(),
    val collection: HistoryCollection = HistoryCollection.All,
    val totalCount: Int = 0,
    val options: ListOptions = ListOptions(),
    val loading: Boolean = true,
)

@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val dao: NotificationDao,
    private val folderDao: FolderDao,
    private val cleaner: HistoryCleaner,
    private val opener: NotificationOpener,
    private val resolver: AppCategoryResolver,
    settings: CaptureSettingsRepository,
    appRuleDao: AppRuleDao,
) : ViewModel() {

    /** Entries of apps that are tracked now; untracked apps' entries are hidden, not deleted. */
    private val visibleEntries: Flow<List<NotificationEntity>> = combine(
        dao.observeAll(),
        settings.settings.filterNotNull().map { it.trackedCategories }.distinctUntilChanged(),
        appRuleDao.observeAll().map { rules ->
            rules.mapNotNull { rule -> rule.tracked?.let { rule.packageName to it } }.toMap()
        }.distinctUntilChanged(),
    ) { all, trackedCategories, overrides ->
        TrackingPolicy.visibleOnly(all, { it.packageName }, resolver::categoryOf, trackedCategories, overrides)
    }

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _collection = MutableStateFlow<HistoryCollection>(HistoryCollection.All)

    private val _options = MutableStateFlow(ListOptions())

    private val _openFailures = MutableSharedFlow<NotificationEntity>(extraBufferCapacity = 1)

    /** Entries for which no step of the open chain worked, for a message on screen. */
    val openFailures: SharedFlow<NotificationEntity> = _openFailures.asSharedFlow()

    private val _removed = MutableSharedFlow<NotificationEntity>(extraBufferCapacity = 4)

    /** Entries just deleted, for an "Undo" message. */
    val removed: SharedFlow<NotificationEntity> = _removed.asSharedFlow()

    val state: StateFlow<HistoryState> =
        combine(
            combine(visibleEntries, folderDao.observeAll(), ::Pair),
            _query,
            _collection,
            _options,
        ) { (all, folders), query, collection, options ->
            val current = validCollection(collection, folders.mapTo(HashSet()) { it.id })
            val entries = applyListOptions(filterEntries(all, query, null, current), options)
            // Any search, filter or other sort spreads the stacks out, as in the design.
            val stack = current == HistoryCollection.All && query.isBlank() && options == ListOptions()
            HistoryState(
                entries = entries,
                stacks = stackEntries(entries, stack),
                folders = folders,
                collection = current,
                totalCount = all.size,
                options = options,
                loading = false,
            )
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryState())

    fun setQuery(query: String) {
        _query.value = query
    }

    fun selectCollection(collection: HistoryCollection) {
        _collection.value = collection
    }

    fun setListOptions(options: ListOptions) {
        _options.value = options
    }

    /** Runs the tap-to-open chain. Call it from a tap, while our activity is on screen. */
    fun open(entry: NotificationEntity) {
        viewModelScope.launch {
            if (opener.open(entry) == null) _openFailures.tryEmit(entry)
        }
    }

    /** Marks [entry] read, as when its card is grown or unfolded. */
    fun markRead(entry: NotificationEntity) {
        if (entry.isRead) return
        viewModelScope.launch { dao.setRead(entry.id, true) }
    }

    fun setStarred(entry: NotificationEntity, starred: Boolean) {
        viewModelScope.launch { dao.setFavorite(entry.id, starred) }
    }

    /** Moves [entry] to the folder [folderId], or out of any folder when null. */
    fun moveToFolder(entry: NotificationEntity, folderId: Long?) {
        viewModelScope.launch { dao.setFolder(entry.id, folderId) }
    }

    /** Makes a folder named [name] and moves [entry] into it. Blank names are ignored. */
    fun moveToNewFolder(entry: NotificationEntity, name: String) {
        val clean = cleanFolderName(name) ?: return
        viewModelScope.launch {
            val id = folderDao.insert(FolderEntity(name = clean, createdAt = System.currentTimeMillis()))
            dao.setFolder(entry.id, id)
        }
    }

    fun renameFolder(folderId: Long, name: String) {
        val clean = cleanFolderName(name) ?: return
        viewModelScope.launch { folderDao.rename(folderId, clean) }
    }

    /** Deletes a folder. Its entries are kept and go back to no folder. */
    fun deleteFolder(folderId: Long) {
        viewModelScope.launch {
            dao.clearFolder(folderId)
            folderDao.delete(folderId)
        }
    }

    /** Moves [entry] from the history to the cache. [undoRemove] brings it back. */
    fun remove(entry: NotificationEntity) {
        viewModelScope.launch {
            if (cleaner.deleteEntry(entry.id)) _removed.emit(entry)
        }
    }

    fun undoRemove(entry: NotificationEntity) {
        viewModelScope.launch { cleaner.restore(entry.id) }
    }

    fun observeEntry(id: Long): Flow<NotificationEntity?> = dao.observeById(id)

    fun hasLiveIntent(entry: NotificationEntity): Boolean = opener.hasLiveIntent(entry)
}
