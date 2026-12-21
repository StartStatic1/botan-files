package com.botan.files.ui.viewmodel

import android.app.Application
import android.content.Context
import android.os.Environment
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.botan.files.engine.FileRepository
import com.botan.files.engine.InstantDeleteEngine
import com.botan.files.engine.MediaStoreSync
import com.botan.files.BuildConfig
import com.botan.files.engine.CategoryFolderDeleter
import com.botan.files.engine.SettingsPrefsStore
import com.botan.files.model.AppSettings
import com.botan.files.model.AppThemeMode
import com.botan.files.model.ListStyle
import com.botan.files.model.TrashAutoClean
import com.botan.files.update.AppUpdater
import com.botan.files.update.DownloadResult
import com.botan.files.update.UpdateCheckResult
import com.botan.files.update.UpdateUiState
import com.botan.files.model.AppTab
import com.botan.files.model.CategoryCounts
import com.botan.files.model.CategoryFilter
import com.botan.files.model.ClipboardState
import com.botan.files.model.FileItem
import com.botan.files.model.OriginGroup
import com.botan.files.model.SortOption
import com.botan.files.model.StorageInfo
import com.botan.files.model.TrashBatch
import com.botan.files.model.ViewMode
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class SnackbarEvent(
    val message: String,
    val actionLabel: String? = null,
    val undoBatchId: String? = null,
    val success: Boolean = false
)

data class MainUiState(
    val hasPermission: Boolean = false,
    val currentTab: AppTab = AppTab.HOME,
    val settings: AppSettings = AppSettings(),
    val storageRootPath: String = Environment.getExternalStorageDirectory().absolutePath,

    // Home
    val storageInfo: StorageInfo? = null,
    val categoryCounts: CategoryCounts = CategoryCounts(),
    val todayGroups: List<OriginGroup> = emptyList(),
    val isTodayLoading: Boolean = false,

    // Files
    val currentDirPath: String = Environment.getExternalStorageDirectory().absolutePath,
    val activeCategory: CategoryFilter? = null,
    val allFiles: List<FileItem> = emptyList(),
    val displayedFiles: List<FileItem> = emptyList(),
    val isFolderLoading: Boolean = false,
    val searchQuery: String = "",
    val isSearchOpen: Boolean = false,
    val sortOption: SortOption = SortOption.NAME_ASC,
    val viewMode: ViewMode = ViewMode.LIST,
    val selectedPaths: Set<String> = emptySet(),
    val clipboard: ClipboardState? = null,

    // Trash
    val trashBatches: List<TrashBatch> = emptyList(),
    val isTrashLoading: Boolean = false,
    val missingFolderPath: String? = null,

    // v1.1.0 category subfolders
    val categoryFoldersMode: Boolean = true,
    val categorySubfolderPath: String? = null,
    val categoryGroups: List<com.botan.files.engine.CategoryFolderGroup> = emptyList(),

    // v1.1.0 shortcuts + background purge
    val pinnedFolders: List<com.botan.files.engine.PinnedFolder> = emptyList(),
    val purgeInProgress: Boolean = false,

    // v1.2.0 category folder batch selection, cache size & remote updates
    val selectedCategoryFolders: Set<String> = emptySet(),
    val thumbnailCacheBytes: Long = 0L,
    val updateState: UpdateUiState = UpdateUiState.Idle
) {
    /** True when the category screen shows the folder grid instead of files. */
    val showingCategoryFolders: Boolean
        get() = activeCategory != null && activeCategory != CategoryFilter.DOWNLOADS &&
            categoryFoldersMode && categorySubfolderPath == null
    val isSelectionMode: Boolean get() = selectedPaths.isNotEmpty() || selectedCategoryFolders.isNotEmpty()
    val trashItemCount: Int get() = trashBatches.sumOf { it.itemCount }
    val trashTotalBytes: Long get() = trashBatches.sumOf { it.totalBytes }
}

@OptIn(FlowPreview::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsStore = SettingsPrefsStore(application)
    val storageRoot: File = Environment.getExternalStorageDirectory()
    private val deleteEngine = InstantDeleteEngine(storageRoot)
    private val pinnedStore = com.botan.files.engine.PinnedFoldersStore(application)
    private val viewPrefs = com.botan.files.engine.ViewPrefsStore(application)
    private var storagePollJob: Job? = null
    private var updateDownloadJob: Job? = null
    private var autoUpdateChecked = false
    private var loadGeneration = 0
    private var todayLoadedOnce = false
    private var pendingEmptyReport: Pair<Int, Long>? = null

    private val _uiState = MutableStateFlow(
        MainUiState(
            settings = settingsStore.load(),
            storageRootPath = storageRoot.absolutePath,
            currentDirPath = storageRoot.absolutePath,
            pinnedFolders = loadPinnedFolders()
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<SnackbarEvent>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<SnackbarEvent> = _snackbarEvents.asSharedFlow()

    private val searchQueryFlow = MutableStateFlow("")
    private var folderJob: Job? = null
    private var todayJob: Job? = null
    private var trashJob: Job? = null
    private var initialized = false

    init {
        viewModelScope.launch {
            deleteEngine.purgeInProgress.collect { running ->
                _uiState.update { it.copy(purgeInProgress = running) }
                storagePollJob?.cancel()
                if (running) {
                    storagePollJob = viewModelScope.launch {
                        while (true) {
                            kotlinx.coroutines.delay(1000L)
                            val info = FileRepository.getStorageInfo(storageRoot)
                            _uiState.update { it.copy(storageInfo = info) }
                        }
                    }
                } else {
                    // final read once background deletion is done
                    val info = FileRepository.getStorageInfo(storageRoot)
                    _uiState.update { it.copy(storageInfo = info) }
                }
            }
        }
        viewModelScope.launch {
            deleteEngine.purgeCompleted.collect { freed ->
                // Physical deletion finished on disk: refresh storage + categories automatically
                refreshStorageAndCounts()
                val report = pendingEmptyReport
                if (report != null && !deleteEngine.purgeInProgress.value) {
                    pendingEmptyReport = null
                    val bytes = if (freed > 0L) freed else report.second
                    if (report.second >= LARGE_PURGE_BYTES || bytes >= LARGE_PURGE_BYTES) {
                        emitSuccess("Limpeza concluída · ${com.botan.files.util.Formatters.formatSize(bytes)} liberados")
                    }
                }
            }
        }
    }

    private fun loadPinnedFolders(): List<com.botan.files.engine.PinnedFolder> =
        pinnedStore.load().map { path ->
            com.botan.files.engine.PinnedFolder(path, java.io.File(path).name.ifBlank { path })
        }

    private fun updatePinned(newList: List<String>) {
        pinnedStore.save(newList)
        _uiState.update { it.copy(pinnedFolders = loadPinnedFolders()) }
    }

    fun pinFolder(path: String) {
        val list = pinnedStore.load()
        if (!com.botan.files.engine.PinnedFoldersLogic.contains(list, path)) {
            updatePinned(com.botan.files.engine.PinnedFoldersLogic.add(list, path))
            emitSuccess("Pasta adicionada aos atalhos")
        }
    }

    fun unpinFolder(path: String) {
        updatePinned(com.botan.files.engine.PinnedFoldersLogic.remove(pinnedStore.load(), path))
        emitSuccess("Atalho removido (a pasta continua no aparelho)")
    }

    fun togglePinCurrentFolder() {
        val state = _uiState.value
        if (state.activeCategory != null) return
        val path = state.currentDirPath
        val (next, pinned) = com.botan.files.engine.PinnedFoldersLogic.toggle(pinnedStore.load(), path)
        updatePinned(next)
        if (pinned) emitSuccess("Pasta fixada nos atalhos") else emitSuccess("Pasta removida dos atalhos")
    }

    fun openPinnedFolder(path: String) {
        openFolder(File(path), switchToFilesTab = true)
    }
    private var trashLoadedOnce = false

    init {
        viewModelScope.launch {
            searchQueryFlow
                .debounce(250L)
                .distinctUntilChanged()
                .collect { query ->
                    _uiState.update { state ->
                        state.copy(
                            displayedFiles = FileRepository.filterAndSort(
                                items = scopedFiles(state),
                                query = query,
                                sortOption = state.sortOption
                            )
                        )
                    }
                }
        }
    }

    fun onPermissionChanged(granted: Boolean) {
        val wasGranted = _uiState.value.hasPermission
        _uiState.update { it.copy(hasPermission = granted) }
        if (granted && (!wasGranted || !initialized)) {
            initialized = true
            viewModelScope.launch {
                deleteEngine.cleanupStalePurges()
                val autoCleanDays = _uiState.value.settings.trashAutoClean.days
                if (autoCleanDays > 0) {
                    val purged = deleteEngine.purgeExpiredTrash(autoCleanDays)
                    if (purged > 0) refreshTrash()
                }
            }
            // v1.0.1: clean ghost MediaStore rows left by deletions made in v1.0.0, then refresh counters
            viewModelScope.launch {
                val removed = MediaStoreSync.removeStaleRows(getApplication())
                if (removed > 0) refreshHome()
            }
            refreshHome()
            applyLocationPrefs()
            loadFolder(File(_uiState.value.currentDirPath))
            refreshTrash()
            refreshThumbnailCacheSize()
            if (BuildConfig.ENABLE_IN_APP_UPDATE && !autoUpdateChecked && _uiState.value.settings.autoCheckUpdates) {
                autoUpdateChecked = true
                checkForUpdates(manual = false)
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update {
            it.copy(
                currentTab = tab,
                selectedPaths = emptySet(),
                selectedCategoryFolders = emptySet()
            )
        }
        when (tab) {
            AppTab.HOME -> refreshHome()
            AppTab.FILES -> {
                val state = _uiState.value
                if (state.activeCategory != null) {
                    openCategory(state.activeCategory)
                } else {
                    loadFolder(File(state.currentDirPath))
                }
            }
            AppTab.TRASH -> refreshTrash()
        }
    }

    fun refreshHome() {
        if (!_uiState.value.hasPermission) return
        viewModelScope.launch {
            val info = FileRepository.getStorageInfo(storageRoot)
            _uiState.update { it.copy(storageInfo = info) }
        }
        viewModelScope.launch {
            val counts = FileRepository.loadCategoryCounts(getApplication(), storageRoot)
            _uiState.update { it.copy(categoryCounts = counts) }
        }
        refreshTodayByOrigin()
    }

    fun refreshTodayByOrigin() {
        todayJob?.cancel()
        todayJob = viewModelScope.launch {
            // v1.1.0: only show "Verificando..." on the very first scan; later refreshes are silent
            if (!todayLoadedOnce) _uiState.update { it.copy(isTodayLoading = true) }
            try {
                val groups = FileRepository.scanTodayByOrigin(storageRoot, timeoutMs = 4000L)
                _uiState.update { it.copy(todayGroups = groups) }
            } catch (_: Throwable) {
                _uiState.update { it.copy(todayGroups = emptyList()) }
            } finally {
                todayLoadedOnce = true
                _uiState.update { it.copy(isTodayLoading = false) }
            }
        }
    }

    fun openFolder(dir: File, switchToFilesTab: Boolean = true) {
        // v1.0.1: never silently redirect a missing folder to the root. Show it with a clear empty state.
        val target = dir
        val st = _uiState.value
        val changed = st.currentDirPath != target.absolutePath || st.activeCategory != null
        _uiState.update {
            it.copy(
                currentTab = if (switchToFilesTab) AppTab.FILES else it.currentTab,
                activeCategory = null,
                categorySubfolderPath = null,
                currentDirPath = target.absolutePath,
                // v1.1.0: never show the previous folder's content under the new title
                allFiles = if (changed) emptyList() else it.allFiles,
                displayedFiles = if (changed) emptyList() else it.displayedFiles,
                isFolderLoading = if (changed) true else it.isFolderLoading,
                selectedPaths = emptySet(),
                selectedCategoryFolders = emptySet(),
                searchQuery = "",
                isSearchOpen = false
            )
        }
        searchQueryFlow.value = ""
        applyLocationPrefs()
        loadFolder(target)
    }

    fun openQuickFolder(relativePath: String) {
        val candidates = when (relativePath) {
            "Screenshots" -> listOf("Pictures/Screenshots", "DCIM/Screenshots")
            "WhatsApp" -> listOf("Android/media/com.whatsapp/WhatsApp/Media", "WhatsApp/Media")
            else -> listOf(relativePath)
        }
        val resolved = candidates
            .map { File(storageRoot, it) }
            .firstOrNull { it.exists() && it.isDirectory }
            ?: File(storageRoot, candidates.first())
        // v1.0.1: always navigate, even if the folder was deleted — the Files tab shows "Esta pasta está vazia".
        openFolder(resolved, switchToFilesTab = true)
    }

    fun openCategory(filter: CategoryFilter) {
        if (filter == CategoryFilter.DOWNLOADS) {
            // Downloads is a real folder: open it directly
            openQuickFolder("Download")
            return
        }
        val changed = _uiState.value.activeCategory != filter
        _uiState.update {
            it.copy(
                currentTab = AppTab.FILES,
                activeCategory = filter,
                categorySubfolderPath = if (changed) null else it.categorySubfolderPath,
                allFiles = if (changed) emptyList() else it.allFiles,
                displayedFiles = if (changed) emptyList() else it.displayedFiles,
                categoryGroups = if (changed) emptyList() else it.categoryGroups,
                isFolderLoading = if (changed) true else it.isFolderLoading,
                selectedPaths = emptySet(),
                selectedCategoryFolders = emptySet(),
                searchQuery = "",
                isSearchOpen = false
            )
        }
        searchQueryFlow.value = ""
        applyLocationPrefs()
        folderJob?.cancel()
        folderJob = viewModelScope.launch {
            _uiState.update { it.copy(isFolderLoading = true) }
            val gen = ++loadGeneration
            try {
                val items = FileRepository.loadCategoryFiles(
                    context = getApplication(),
                    filter = filter,
                    storageRoot = storageRoot,
                    sortOption = _uiState.value.sortOption
                )
                if (gen != loadGeneration) return@launch
                _uiState.update { state ->
                    val sub = state.categorySubfolderPath
                    val scoped = if (sub != null) com.botan.files.engine.CategoryGrouping.filesInFolder(items, sub) else items
                    state.copy(
                        allFiles = items,
                        displayedFiles = FileRepository.filterAndSort(scoped, state.searchQuery, state.sortOption),
                        categoryGroups = com.botan.files.engine.sortCategoryFolders(
                            com.botan.files.engine.CategoryGrouping.groupByFolder(items, storageRoot.absolutePath),
                            state.sortOption
                        ),
                        missingFolderPath = null
                    )
                }
            } catch (_: Throwable) {
                _uiState.update { it.copy(allFiles = emptyList(), displayedFiles = emptyList()) }
            } finally {
                _uiState.update { it.copy(isFolderLoading = false) }
            }
        }
    }

    fun loadFolder(dir: File = File(_uiState.value.currentDirPath)) {
        folderJob?.cancel()
        folderJob = viewModelScope.launch {
            _uiState.update { it.copy(isFolderLoading = true) }
            val gen = ++loadGeneration
            try {
                val missing = withContext(Dispatchers.IO) { !dir.exists() || !dir.isDirectory }
                val items = FileRepository.listFolder(
                    dir = dir,
                    showHidden = _uiState.value.settings.showHidden,
                    sortOption = _uiState.value.sortOption
                )
                if (gen != loadGeneration) return@launch
                if (_uiState.value.activeCategory != null) return@launch
                _uiState.update { state ->
                    state.copy(
                        allFiles = items,
                        displayedFiles = FileRepository.filterAndSort(items, state.searchQuery, state.sortOption),
                        missingFolderPath = if (missing) dir.absolutePath else null
                    )
                }
            } catch (_: Throwable) {
                _uiState.update { it.copy(allFiles = emptyList(), displayedFiles = emptyList()) }
            } finally {
                _uiState.update { it.copy(isFolderLoading = false) }
            }
        }
    }

    fun navigateUp(): Boolean {
        val state = _uiState.value
        if (state.isSelectionMode) {
            clearSelection()
            return true
        }
        if (state.isSearchOpen) {
            toggleSearch(false)
            return true
        }
        if (state.currentTab == AppTab.FILES) {
            if (state.activeCategory != null) {
                if (state.categorySubfolderPath != null) {
                    _uiState.update { it.copy(categorySubfolderPath = null, searchQuery = "", isSearchOpen = false) }
                    searchQueryFlow.value = ""
                    applyLocationPrefs()
                    return true
                }
                _uiState.update { it.copy(activeCategory = null, currentTab = AppTab.HOME) }
                return true
            }
            val current = File(state.currentDirPath)
            val rootPath = storageRoot.absolutePath
            if (current.absolutePath != rootPath && current.parentFile != null && current.absolutePath.startsWith(rootPath)) {
                openFolder(current.parentFile!!, switchToFilesTab = false)
                return true
            }
        }
        return false
    }

    fun toggleSearch(open: Boolean) {
        _uiState.update {
            it.copy(
                isSearchOpen = open,
                searchQuery = if (open) it.searchQuery else ""
            )
        }
        if (!open) {
            searchQueryFlow.value = ""
            _uiState.update { state ->
                state.copy(
                    displayedFiles = FileRepository.filterAndSort(scopedFiles(state), "", state.sortOption)
                )
            }
        }
    }

    private fun scopedFiles(state: MainUiState): List<FileItem> {
        val sub = state.categorySubfolderPath
        return if (state.activeCategory != null && sub != null) {
            com.botan.files.engine.CategoryGrouping.filesInFolder(state.allFiles, sub)
        } else state.allFiles
    }

    private fun recomputeDisplayed() {
        _uiState.update { state ->
            state.copy(
                displayedFiles = FileRepository.filterAndSort(scopedFiles(state), state.searchQuery, state.sortOption)
            )
        }
    }

    fun setCategoryFoldersMode(folders: Boolean) {
        _uiState.update {
            it.copy(
                categoryFoldersMode = folders,
                categorySubfolderPath = null,
                selectedPaths = emptySet(),
                selectedCategoryFolders = emptySet(),
                searchQuery = "",
                isSearchOpen = false
            )
        }
        searchQueryFlow.value = ""
        applyLocationPrefs()
    }

    fun openCategorySubfolder(path: String) {
        _uiState.update {
            it.copy(
                categorySubfolderPath = path,
                selectedPaths = emptySet(),
                selectedCategoryFolders = emptySet(),
                searchQuery = "",
                isSearchOpen = false
            )
        }
        searchQueryFlow.value = ""
        applyLocationPrefs()
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        searchQueryFlow.value = query
    }

    private fun currentLocationKey(state: MainUiState = _uiState.value): String =
        com.botan.files.engine.ViewPrefsLogic.locationKey(
            activeCategory = state.activeCategory,
            categoryFoldersMode = state.categoryFoldersMode,
            categorySubfolderPath = state.categorySubfolderPath,
            currentDirPath = state.currentDirPath
        )

    /** Loads the grid/list + sort preference of the CURRENT location only. */
    private fun applyLocationPrefs() {
        val pref = viewPrefs.get(currentLocationKey())
        _uiState.update { state ->
            val groups = if (state.activeCategory != null) {
                com.botan.files.engine.sortCategoryFolders(state.categoryGroups, pref.sortOption)
            } else state.categoryGroups
            state.copy(
                viewMode = pref.viewMode,
                sortOption = pref.sortOption,
                categoryGroups = groups,
                displayedFiles = FileRepository.filterAndSort(scopedFiles(state), state.searchQuery, pref.sortOption)
            )
        }
    }

    private fun saveLocationPrefs() {
        val st = _uiState.value
        viewPrefs.save(currentLocationKey(st), com.botan.files.engine.ViewPref(st.viewMode, st.sortOption))
    }

    fun toggleViewMode() {
        _uiState.update {
            it.copy(viewMode = if (it.viewMode == ViewMode.LIST) ViewMode.GRID else ViewMode.LIST)
        }
        saveLocationPrefs()
    }

    fun setSortOption(option: SortOption) {
        _uiState.update { state ->
            state.copy(
                sortOption = option,
                categoryGroups = com.botan.files.engine.sortCategoryFolders(state.categoryGroups, option),
                displayedFiles = FileRepository.filterAndSort(scopedFiles(state), state.searchQuery, option)
            )
        }
        saveLocationPrefs()
    }

    fun toggleSelection(path: String) {
        _uiState.update { state ->
            val next = state.selectedPaths.toMutableSet()
            if (!next.add(path)) next.remove(path)
            state.copy(selectedPaths = next)
        }
    }

    fun selectAllVisible() {
        _uiState.update { state ->
            if (state.showingCategoryFolders) {
                val query = state.searchQuery.trim()
                val visibleFolders = state.categoryGroups
                    .filter { query.isEmpty() || it.name.contains(query, ignoreCase = true) }
                    .map { it.folderPath }
                    .toSet()
                val allSelected = visibleFolders.isNotEmpty() && state.selectedCategoryFolders.containsAll(visibleFolders)
                state.copy(selectedCategoryFolders = if (allSelected) emptySet() else visibleFolders)
            } else {
                val visiblePaths = state.displayedFiles.map { it.path }.toSet()
                val allSelected = visiblePaths.isNotEmpty() && state.selectedPaths.containsAll(visiblePaths)
                state.copy(selectedPaths = if (allSelected) emptySet() else visiblePaths)
            }
        }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedPaths = emptySet(), selectedCategoryFolders = emptySet()) }
    }

    fun toggleCategoryFolderSelection(folderPath: String) {
        _uiState.update { state ->
            val next = state.selectedCategoryFolders.toMutableSet()
            if (!next.add(folderPath)) next.remove(folderPath)
            state.copy(selectedCategoryFolders = next)
        }
    }

    fun deleteSelectedCategoryFolders(permanent: Boolean) {
        val state = _uiState.value
        val selectedFolders = state.selectedCategoryFolders
        if (selectedFolders.isEmpty()) return
        val items = CategoryFolderDeleter.collectFilesForFolders(state.allFiles, selectedFolders)
        val pathsToRemove = items.map { it.path }.toSet()
        val folderCount = selectedFolders.size
        val fileCount = items.size
        val totalBytes = items.sumOf { it.sizeBytes.coerceAtLeast(0L) }
        val categoryLabel = state.activeCategory?.title ?: "Categorias"

        // Immediate optimistic removal from UI
        _uiState.update { s ->
            val nextAll = s.allFiles.filterNot { it.path in pathsToRemove }
            val nextDisplayed = s.displayedFiles.filterNot { it.path in pathsToRemove }
            val nextToday = s.todayGroups.mapNotNull { group ->
                val remaining = group.files.filterNot { it.path in pathsToRemove }
                if (remaining.isEmpty()) null else group.copy(
                    files = remaining,
                    totalBytes = remaining.sumOf { it.sizeBytes },
                    formattedSize = com.botan.files.util.Formatters.formatSize(remaining.sumOf { it.sizeBytes })
                )
            }
            s.copy(
                allFiles = nextAll,
                displayedFiles = nextDisplayed,
                todayGroups = nextToday,
                selectedCategoryFolders = emptySet(),
                categoryGroups = if (s.activeCategory != null) {
                    com.botan.files.engine.sortCategoryFolders(
                        com.botan.files.engine.CategoryGrouping.groupByFolder(nextAll, storageRoot.absolutePath),
                        s.sortOption
                    )
                } else s.categoryGroups
            )
        }

        if (items.isEmpty()) return

        viewModelScope.launch {
            val files = items.map { File(it.path) }
            val folderWord = if (folderCount == 1) "1 pasta" else "$folderCount pastas"
            val fileWord = if (fileCount == 1) "1 arquivo" else "$fileCount arquivos"
            if (permanent) {
                val res = deleteEngine.deleteDirect(files)
                MediaStoreSync.removePathsFromMediaStore(getApplication(), res.deletedPaths)
                withContext(Dispatchers.IO) {
                    CategoryFolderDeleter.pruneEmptyDirectories(selectedFolders, storageRoot)
                }
                if (res.failedPaths.isNotEmpty()) {
                    reinsertFailedItems(items.filter { it.path in res.failedPaths })
                    emitSnackbar("Não foi possível excluir ${res.failedPaths.size} arquivo(s)")
                } else {
                    val sizePart = if (totalBytes > 0L) " (${com.botan.files.util.Formatters.formatSize(totalBytes)})" else ""
                    emitSuccess("$folderWord ($fileWord) excluída(s)$sizePart")
                }
            } else {
                val res = deleteEngine.moveToTrash(files, sourceLabel = categoryLabel)
                MediaStoreSync.removePathsFromMediaStore(getApplication(), res.movedPaths)
                withContext(Dispatchers.IO) {
                    CategoryFolderDeleter.pruneEmptyDirectories(selectedFolders, storageRoot)
                }
                if (res.failedPaths.isNotEmpty()) {
                    reinsertFailedItems(items.filter { it.path in res.failedPaths })
                    emitSnackbar("Falha ao mover ${res.failedPaths.size} arquivo(s)")
                }
                if (res.batchId != null && res.movedPaths.isNotEmpty()) {
                    _snackbarEvents.tryEmit(
                        SnackbarEvent(
                            message = "$folderWord ($fileWord) movida(s) para a Lixeira",
                            actionLabel = "Desfazer",
                            undoBatchId = res.batchId,
                            success = true
                        )
                    )
                    refreshTrash()
                }
            }
            refreshStorageAndCounts()
        }
    }

    fun getSelectedFileItems(): List<FileItem> {
        val selected = _uiState.value.selectedPaths
        return _uiState.value.allFiles.filter { it.path in selected }
    }

    /**
     * Optimistic Instant Delete:
     * 1. Removes items from UI immediately (0ms perceived delay)
     * 2. Clears selection immediately
     * 3. Moves to .botan-trash (or purges directly) on dedicated serial background queue
     * 4. Shows Undo Snackbar for 5 seconds
     */
    fun deleteItemsInstant(items: List<FileItem>, sourceLabel: String? = null) {
        if (items.isEmpty()) return
        val pathsToRemove = items.map { it.path }.toSet()
        val count = items.size
        val totalBytes = items.sumOf { it.sizeBytes.coerceAtLeast(0L) }
        val directDelete = _uiState.value.settings.directDelete

        // Step 1: Immediate optimistic UI removal (never waits for disk!)
        _uiState.update { state ->
            val nextAll = state.allFiles.filterNot { it.path in pathsToRemove }
            val nextDisplayed = state.displayedFiles.filterNot { it.path in pathsToRemove }
            val nextToday = state.todayGroups.mapNotNull { group ->
                val remaining = group.files.filterNot { it.path in pathsToRemove }
                if (remaining.isEmpty()) null else group.copy(
                    files = remaining,
                    totalBytes = remaining.sumOf { it.sizeBytes },
                    formattedSize = com.botan.files.util.Formatters.formatSize(remaining.sumOf { it.sizeBytes })
                )
            }
            state.copy(
                allFiles = nextAll,
                displayedFiles = nextDisplayed,
                todayGroups = nextToday,
                selectedPaths = emptySet(),
                categoryGroups = if (state.activeCategory != null) com.botan.files.engine.sortCategoryFolders(com.botan.files.engine.CategoryGrouping.groupByFolder(nextAll, storageRoot.absolutePath), state.sortOption) else state.categoryGroups
            )
        }

        // Step 2: Background execution on dedicated serial queue
        viewModelScope.launch {
            val files = items.map { File(it.path) }
            if (directDelete) {
                val res = deleteEngine.deleteDirect(files)
                MediaStoreSync.removePathsFromMediaStore(getApplication(), res.deletedPaths)
                if (res.failedPaths.isNotEmpty()) {
                    reinsertFailedItems(items.filter { it.path in res.failedPaths })
                    emitSnackbar("Não foi possível excluir ${res.failedPaths.size} item(ns)")
                } else {
                    val label = (if (count == 1) "1 item excluído" else "$count itens excluídos") +
                        (if (totalBytes > 0L) " (${com.botan.files.util.Formatters.formatSize(totalBytes)})" else "")
                    emitSuccess(label)
                }
            } else {
                val res = deleteEngine.moveToTrash(files, sourceLabel)
                MediaStoreSync.removePathsFromMediaStore(getApplication(), res.movedPaths)
                if (res.failedPaths.isNotEmpty()) {
                    reinsertFailedItems(items.filter { it.path in res.failedPaths })
                    emitSnackbar("Falha ao mover ${res.failedPaths.size} item(ns)")
                }
                if (res.batchId != null && res.movedPaths.isNotEmpty()) {
                    val movedCount = res.movedPaths.size
                    val label = if (movedCount == 1) "1 item movido para a Lixeira" else "$movedCount itens movidos para a Lixeira"
                    _snackbarEvents.tryEmit(
                        SnackbarEvent(
                            message = label,
                            actionLabel = "Desfazer",
                            undoBatchId = res.batchId,
                            success = true
                        )
                    )
                    refreshTrash()
                }
            }
            // Refresh storage + category counters (MediaStore already cleaned)
            refreshStorageAndCounts()
        }
    }

    fun deleteTodayFilesInstant(groups: List<OriginGroup>) {
        val allToday = groups.flatMap { it.files }
        if (allToday.isEmpty()) return
        deleteItemsInstant(allToday, sourceLabel = "Hoje por Origem")
    }

    private fun reinsertFailedItems(failed: List<FileItem>) {
        if (failed.isEmpty()) return
        _uiState.update { state ->
            val merged = (state.allFiles + failed).distinctBy { it.path }
            state.copy(
                allFiles = merged,
                displayedFiles = FileRepository.filterAndSort(scopedFiles(state.copy(allFiles = merged)), state.searchQuery, state.sortOption),
                categoryGroups = if (state.activeCategory != null) com.botan.files.engine.sortCategoryFolders(com.botan.files.engine.CategoryGrouping.groupByFolder(merged, storageRoot.absolutePath), state.sortOption) else state.categoryGroups
            )
        }
    }

    fun undoBatch(batchId: String) {
        viewModelScope.launch {
            val res = deleteEngine.restoreBatch(batchId)
            MediaStoreSync.rescanRestoredPaths(getApplication(), res.restoredPaths)
            refreshTrash()
            val state = _uiState.value
            if (state.activeCategory != null) {
                openCategory(state.activeCategory)
            } else {
                loadFolder(File(state.currentDirPath))
            }
            refreshTodayByOrigin()
            refreshStorageAndCounts()
            if (res.restoredPaths.isNotEmpty()) {
                val n = res.restoredPaths.size
                emitSuccess(if (n == 1) "1 item restaurado" else "$n itens restaurados")
            }
        }
    }

    fun refreshTrash() {
        trashJob?.cancel()
        trashJob = viewModelScope.launch {
            // Only show the spinner when nothing was loaded yet (no flicker after optimistic updates)
            _uiState.update { it.copy(isTrashLoading = it.trashBatches.isEmpty() && !trashLoadedOnce) }
            try {
                val batches = deleteEngine.listTrashBatches()
                _uiState.update { it.copy(trashBatches = batches) }
            } catch (c: kotlinx.coroutines.CancellationException) {
                throw c
            } catch (_: Throwable) {
                _uiState.update { it.copy(trashBatches = emptyList()) }
            } finally {
                trashLoadedOnce = true
                _uiState.update { it.copy(isTrashLoading = false) }
            }
        }
    }

    fun restoreTrashBatch(batch: TrashBatch) {
        // Optimistic removal from trash list
        _uiState.update { state ->
            state.copy(trashBatches = state.trashBatches.filterNot { it.id == batch.id })
        }
        viewModelScope.launch {
            val res = deleteEngine.restoreBatch(batch.id)
            MediaStoreSync.rescanRestoredPaths(getApplication(), res.restoredPaths)
            refreshStorageAndCounts()
            refreshTrash()
            loadFolder(File(_uiState.value.currentDirPath))
            emitSnackbar(
                if (res.failedCount == 0) "Lote restaurado com sucesso"
                else "Restaurados ${res.restoredPaths.size} · Falhas: ${res.failedCount}"
            )
        }
    }

    private fun refreshStorageAndCounts() {
        viewModelScope.launch {
            val info = FileRepository.getStorageInfo(storageRoot)
            _uiState.update { it.copy(storageInfo = info) }
        }
        viewModelScope.launch {
            val counts = FileRepository.loadCategoryCounts(getApplication(), storageRoot)
            _uiState.update { it.copy(categoryCounts = counts) }
        }
    }

    fun deleteTrashBatchPermanently(batch: TrashBatch) {
        _uiState.update { state ->
            state.copy(trashBatches = state.trashBatches.filterNot { it.id == batch.id })
        }
        viewModelScope.launch {
            deleteEngine.permanentlyDeleteBatch(batch.id)
            refreshTrash()
            val n = batch.itemCount
            emitSuccess((if (n == 1) "1 item excluído" else "$n itens excluídos") + " (${batch.formattedSize})")
        }
    }

    fun emptyTrash() {
        val before = _uiState.value
        val n = before.trashItemCount
        val bytes = before.trashTotalBytes
        if (before.trashBatches.isEmpty()) return
        _uiState.update { it.copy(trashBatches = emptyList(), isTrashLoading = false) }
        pendingEmptyReport = n to bytes
        viewModelScope.launch {
            deleteEngine.emptyTrash()
            refreshTrash()
            emitSuccess((if (n == 1) "1 item excluído" else "$n itens excluídos") + " (${com.botan.files.util.Formatters.formatSize(bytes)})")
        }
    }

    fun createFolder(name: String) {
        val currentDir = File(_uiState.value.currentDirPath)
        viewModelScope.launch {
            val ok = FileRepository.createFolder(currentDir, name)
            if (ok) {
                loadFolder(currentDir)
                updatePinned(com.botan.files.engine.PinnedFoldersLogic.add(pinnedStore.load(), File(currentDir, name.trim()).absolutePath))
                emitSuccess("Pasta criada e adicionada aos atalhos")
            } else {
                emitSnackbar("Não foi possível criar a pasta")
            }
        }
    }

    fun renameItem(item: FileItem, newName: String) {
        viewModelScope.launch {
            val ok = FileRepository.renameFile(File(item.path), newName)
            clearSelection()
            if (ok) {
                val state = _uiState.value
                if (state.activeCategory != null) openCategory(state.activeCategory)
                else loadFolder(File(state.currentDirPath))
                emitSnackbar("Renomeado para $newName")
            } else {
                emitSnackbar("Não foi possível renomear")
            }
        }
    }

    fun startClipboard(isMove: Boolean) {
        val items = getSelectedFileItems()
        if (items.isEmpty()) return
        _uiState.update {
            it.copy(
                clipboard = ClipboardState(items = items, isMove = isMove),
                selectedPaths = emptySet()
            )
        }
        emitSnackbar(
            if (isMove) "${items.size} item(ns) pronto(s) para mover — abra a pasta destino"
            else "${items.size} item(ns) copiado(s) — abra a pasta destino"
        )
    }

    fun cancelClipboard() {
        _uiState.update { it.copy(clipboard = null) }
    }

    fun pasteClipboardHere() {
        val clip = _uiState.value.clipboard ?: return
        val destDir = File(_uiState.value.currentDirPath)
        _uiState.update { it.copy(clipboard = null) }
        viewModelScope.launch {
            val files = clip.items.map { File(it.path) }
            val movedCount = FileRepository.copyOrMoveFiles(files, destDir, isMove = clip.isMove)
            loadFolder(destDir)
            val verb = if (clip.isMove) "movido(s)" else "copiado(s)"
            emitSnackbar("$movedCount item(ns) $verb")
        }
    }

    private fun persistSettings(transform: (AppSettings) -> AppSettings) {
        val next = transform(_uiState.value.settings)
        settingsStore.save(next)
        _uiState.update { it.copy(settings = next) }
    }

    fun updateThemeMode(mode: AppThemeMode) {
        persistSettings { it.copy(themeMode = mode) }
    }

    fun updateListStyle(style: ListStyle) {
        persistSettings { it.copy(listStyle = style) }
    }

    fun updateConfirmBeforeTrash(confirm: Boolean) {
        persistSettings { it.copy(confirmBeforeTrash = confirm, instantDelete = !confirm) }
    }

    fun updateInstantDelete(enabled: Boolean) {
        persistSettings { it.copy(instantDelete = enabled, confirmBeforeTrash = !enabled) }
    }

    fun updateDirectDelete(enabled: Boolean) {
        persistSettings { it.copy(directDelete = enabled) }
    }

    fun updateShowHidden(enabled: Boolean) {
        persistSettings { it.copy(showHidden = enabled) }
        if (_uiState.value.activeCategory == null) {
            loadFolder(File(_uiState.value.currentDirPath))
        }
    }

    fun updateTrashAutoClean(policy: TrashAutoClean) {
        persistSettings { it.copy(trashAutoClean = policy) }
        if (policy.days > 0) {
            viewModelScope.launch {
                val purged = deleteEngine.purgeExpiredTrash(policy.days)
                if (purged > 0) refreshTrash()
            }
        }
    }

    fun updateAutoCheckUpdates(enabled: Boolean) {
        persistSettings { it.copy(autoCheckUpdates = enabled) }
    }

    fun refreshThumbnailCacheSize() {
        viewModelScope.launch(Dispatchers.IO) {
            val cacheDir = File(getApplication<Application>().cacheDir, "coil_thumb_cache")
            val bytes = dirSizeBytes(cacheDir)
            _uiState.update { it.copy(thumbnailCacheBytes = bytes) }
        }
    }

    @OptIn(coil.annotation.ExperimentalCoilApi::class)
    fun clearThumbnailCache() {
        viewModelScope.launch(Dispatchers.IO) {
            val app = getApplication<Application>()
            runCatching {
                coil.Coil.imageLoader(app).memoryCache?.clear()
                coil.Coil.imageLoader(app).diskCache?.clear()
            }
            val cacheDir = File(app.cacheDir, "coil_thumb_cache")
            runCatching { cacheDir.deleteRecursively() }
            _uiState.update { it.copy(thumbnailCacheBytes = 0L) }
            emitSuccess("Cache de miniaturas limpo")
        }
    }

    private fun dirSizeBytes(dir: File): Long {
        if (!dir.exists()) return 0L
        var sum = 0L
        dir.walkTopDown().forEach { f ->
            if (f.isFile) sum += f.length().coerceAtLeast(0L)
        }
        return sum
    }

    fun checkForUpdates(manual: Boolean) {
        if (!BuildConfig.ENABLE_IN_APP_UPDATE) return
        if (_uiState.value.updateState is UpdateUiState.Downloading) return
        if (manual) {
            _uiState.update { it.copy(updateState = UpdateUiState.Checking) }
        }
        viewModelScope.launch {
            when (val res = AppUpdater.checkForUpdate(BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME)) {
                is UpdateCheckResult.Available -> {
                    _uiState.update { it.copy(updateState = UpdateUiState.Available(res.info)) }
                }
                is UpdateCheckResult.UpToDate -> {
                    if (manual) {
                        _uiState.update { it.copy(updateState = UpdateUiState.UpToDate(BuildConfig.VERSION_NAME)) }
                    }
                }
                is UpdateCheckResult.Error -> {
                    if (manual) {
                        _uiState.update { it.copy(updateState = UpdateUiState.Error(res.message)) }
                    }
                }
            }
        }
    }

    fun startUpdateDownload() {
        if (!BuildConfig.ENABLE_IN_APP_UPDATE) return
        val current = _uiState.value.updateState
        val info = (current as? UpdateUiState.Available)?.info ?: return
        updateDownloadJob?.cancel()
        updateDownloadJob = viewModelScope.launch {
            _uiState.update { it.copy(updateState = UpdateUiState.Downloading(info, 0L, -1L)) }
            val res = AppUpdater.downloadApk(getApplication(), info) { downloaded, total ->
                _uiState.update {
                    it.copy(updateState = UpdateUiState.Downloading(info, downloaded, total))
                }
            }
            when (res) {
                is DownloadResult.Success -> {
                    val app = getApplication<Application>()
                    if (AppUpdater.canInstallPackages(app)) {
                        _uiState.update { it.copy(updateState = UpdateUiState.Idle) }
                        if (!AppUpdater.launchApkInstaller(app, res.apkFile)) {
                            emitSnackbar("Não foi possível abrir o instalador do Android")
                        }
                    } else {
                        _uiState.update {
                            it.copy(updateState = UpdateUiState.NeedsInstallPermission(info, res.apkFile))
                        }
                    }
                }
                is DownloadResult.Error -> {
                    _uiState.update { it.copy(updateState = UpdateUiState.Error(res.message)) }
                    emitSnackbar(res.message)
                }
            }
        }
    }

    fun cancelUpdateDownload() {
        updateDownloadJob?.cancel()
        updateDownloadJob = null
        _uiState.update { it.copy(updateState = UpdateUiState.Idle) }
    }

    fun openInstallPermissionSettings() {
        AppUpdater.openUnknownAppSourcesSettings(getApplication())
    }

    fun retryInstallDownloadedApk() {
        val state = _uiState.value.updateState as? UpdateUiState.NeedsInstallPermission ?: return
        val app = getApplication<Application>()
        if (AppUpdater.canInstallPackages(app)) {
            _uiState.update { it.copy(updateState = UpdateUiState.Idle) }
            if (!AppUpdater.launchApkInstaller(app, state.apkFile)) {
                emitSnackbar("Não foi possível abrir o instalador do Android")
            }
        } else {
            emitSnackbar("Ative \"Permitir desta fonte\" para o Botan Files nas configurações")
        }
    }

    fun dismissUpdateDialog() {
        _uiState.update { it.copy(updateState = UpdateUiState.Idle) }
    }

    private fun emitSnackbar(message: String) {
        _snackbarEvents.tryEmit(SnackbarEvent(message = message))
    }

    private fun emitSuccess(message: String) {
        _snackbarEvents.tryEmit(SnackbarEvent(message = message, success = true))
    }

    companion object {
        private const val LARGE_PURGE_BYTES = 50L * 1024L * 1024L
    }
}
