package com.botan.files

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.botan.files.model.AppTab
import com.botan.files.ui.components.PermissionScreen
import com.botan.files.ui.components.SettingsSheet
import com.botan.files.ui.components.UpdateDialog
import com.botan.files.model.AppThemeMode
import com.botan.files.ui.theme.resolveIsLightTheme
import com.botan.files.ui.screens.FilesScreen
import com.botan.files.ui.screens.HomeScreen
import com.botan.files.ui.screens.TrashScreen
import com.botan.files.ui.theme.BotanColors
import com.botan.files.ui.theme.BotanFilesTheme
import com.botan.files.ui.viewmodel.MainViewModel
import com.botan.files.util.FileOpener
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private val legacyPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.onPermissionChanged(hasAllFilesPermission())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(0xFF0B0F17.toInt()),
            navigationBarStyle = SystemBarStyle.dark(0xFF0B0F17.toInt())
        )

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val isLight = resolveIsLightTheme(state.settings.themeMode)
            val isBotan = state.settings.themeMode == AppThemeMode.BOTAN
            LaunchedEffect(isLight, isBotan) {
                if (isBotan) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(0xFF0E102B.toInt()),
                        navigationBarStyle = SystemBarStyle.dark(0xFF0E102B.toInt())
                    )
                } else if (isLight) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(0xFFF5F7FA.toInt(), 0xFFF5F7FA.toInt()),
                        navigationBarStyle = SystemBarStyle.light(0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt())
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(0xFF0B0F17.toInt()),
                        navigationBarStyle = SystemBarStyle.dark(0xFF0B0F17.toInt())
                    )
                }
            }
            BotanFilesTheme(themeMode = state.settings.themeMode) {
                BotanRootApp(
                    viewModel = viewModel,
                    checkPermission = ::hasAllFilesPermission,
                    requestPermission = ::requestAllFilesPermission
                )
            }
        }
    }

    private fun hasAllFilesPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun requestAllFilesPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val intent = Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:$packageName")
            )
            runCatching { startActivity(intent) }.onFailure {
                runCatching {
                    startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                }
            }
        } else {
            legacyPermLauncher.launch(
                arrayOf(
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                )
            )
        }
    }
}

@Composable
private fun BotanRootApp(
    viewModel: MainViewModel,
    checkPermission: () -> Boolean,
    requestPermission: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showSettings by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onPermissionChanged(checkPermission())
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.onPermissionChanged(checkPermission())
    }

    // Collect snackbar events with 5s auto-dismiss for Undo
    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { event ->
            snackbarHostState.currentSnackbarData?.dismiss()
            val dismissJob = launch {
                delay(if (event.undoBatchId != null) 5000L else 2800L)
                snackbarHostState.currentSnackbarData?.dismiss()
            }
            val result = snackbarHostState.showSnackbar(
                message = if (event.success) "✓" + event.message else event.message,
                actionLabel = event.actionLabel,
                duration = SnackbarDuration.Indefinite
            )
            dismissJob.cancel()
            if (result == SnackbarResult.ActionPerformed && event.undoBatchId != null) {
                viewModel.undoBatch(event.undoBatchId)
            }
        }
    }

    if (!state.hasPermission) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(BotanColors.BgGraphite)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            PermissionScreen(onGrantClick = requestPermission)
        }
        return
    }

    BackHandler(enabled = state.currentTab != AppTab.HOME || state.isSelectionMode || state.isSearchOpen || state.categorySubfolderPath != null) {
        if (!viewModel.navigateUp()) {
            if (state.currentTab != AppTab.HOME) {
                viewModel.selectTab(AppTab.HOME)
            }
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(BotanColors.BgGraphite)
            .statusBarsPadding(),
        containerColor = BotanColors.BgGraphite,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                val raw = data.visuals.message
                val success = raw.startsWith("✓")
                val text = if (success) raw.removePrefix("✓") else raw
                Snackbar(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    action = data.visuals.actionLabel?.let { label ->
                        {
                            Text(
                                text = label,
                                color = BotanColors.AccentBlueLight,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { data.performAction() }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    containerColor = BotanColors.SurfaceElevated,
                    contentColor = BotanColors.TextPrimary,
                    actionContentColor = BotanColors.AccentBlueLight
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (success) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = Color(0xFF22C55E),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(text, color = BotanColors.TextPrimary)
                    }
                }
            }
        },
        bottomBar = {
            BotanBottomBar(
                currentTab = state.currentTab,
                trashCount = state.trashItemCount,
                onSelectTab = viewModel::selectTab
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (state.currentTab) {
                AppTab.HOME -> HomeScreen(
                    storageInfo = state.storageInfo,
                    categoryCounts = state.categoryCounts,
                    todayGroups = state.todayGroups,
                    isTodayLoading = state.isTodayLoading,
                    trashItemCount = state.trashItemCount,
                    pinnedFolders = state.pinnedFolders,
                    onOpenPinned = viewModel::openPinnedFolder,
                    onRemovePinned = viewModel::unpinFolder,
                    onOpenSettings = {
                        viewModel.refreshThumbnailCacheSize()
                        showSettings = true
                    },
                    onOpenStorage = { viewModel.openFolder(viewModel.storageRoot) },
                    onOpenCategory = viewModel::openCategory,
                    onOpenQuickFolder = viewModel::openQuickFolder,
                    onOpenTrash = { viewModel.selectTab(AppTab.TRASH) },
                    onRefreshToday = viewModel::refreshTodayByOrigin,
                    onCleanToday = viewModel::deleteTodayFilesInstant,
                    onOpenFile = { path -> FileOpener.openFile(context, File(path)) }
                )

                AppTab.FILES -> FilesScreen(
                    storageRootPath = state.storageRootPath,
                    currentDirPath = state.currentDirPath,
                    activeCategory = state.activeCategory,
                    files = state.displayedFiles,
                    isLoading = state.isFolderLoading,
                    searchQuery = state.searchQuery,
                    isSearchOpen = state.isSearchOpen,
                    sortOption = state.sortOption,
                    viewMode = state.viewMode,
                    listStyle = state.settings.listStyle,
                    selectedPaths = state.selectedPaths,
                    selectedCategoryFolders = state.selectedCategoryFolders,
                    clipboard = state.clipboard,
                    instantDeleteEnabled = !state.settings.confirmBeforeTrash,
                    onToggleCategoryFolderSelect = viewModel::toggleCategoryFolderSelection,
                    onDeleteSelectedCategoryFolders = viewModel::deleteSelectedCategoryFolders,
                    folderMissing = state.missingFolderPath != null && state.activeCategory == null,
                    categoryFoldersMode = state.categoryFoldersMode,
                    categorySubfolderPath = state.categorySubfolderPath,
                    categoryGroups = state.categoryGroups,
                    isCurrentFolderPinned = state.pinnedFolders.any { it.path == state.currentDirPath },
                    onTogglePin = viewModel::togglePinCurrentFolder,
                    onCategoryFoldersModeChange = viewModel::setCategoryFoldersMode,
                    onOpenCategorySubfolder = viewModel::openCategorySubfolder,
                    onNavigateUp = { viewModel.navigateUp() },
                    onOpenFolder = { dir -> viewModel.openFolder(dir, switchToFilesTab = false) },
                    onOpenFile = { item -> FileOpener.openFile(context, File(item.path)) },
                    onToggleSearch = viewModel::toggleSearch,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onToggleViewMode = viewModel::toggleViewMode,
                    onSortChange = viewModel::setSortOption,
                    onToggleSelect = viewModel::toggleSelection,
                    onSelectAll = viewModel::selectAllVisible,
                    onClearSelection = viewModel::clearSelection,
                    onDeleteSelected = {
                        viewModel.deleteItemsInstant(viewModel.getSelectedFileItems())
                    },
                    onCopySelected = { viewModel.startClipboard(isMove = false) },
                    onMoveSelected = { viewModel.startClipboard(isMove = true) },
                    onPasteHere = viewModel::pasteClipboardHere,
                    onCancelClipboard = viewModel::cancelClipboard,
                    onCreateFolder = viewModel::createFolder,
                    onRenameItem = viewModel::renameItem,
                    onShareSelected = {
                        val files = viewModel.getSelectedFileItems().map { File(it.path) }
                        FileOpener.shareFiles(context, files)
                        viewModel.clearSelection()
                    }
                )

                AppTab.TRASH -> TrashScreen(
                    batches = state.trashBatches,
                    isLoading = state.isTrashLoading,
                    totalItemCount = state.trashItemCount,
                    totalBytes = state.trashTotalBytes,
                    onRefresh = viewModel::refreshTrash,
                    onRestoreBatch = viewModel::restoreTrashBatch,
                    onDeleteBatchPermanently = viewModel::deleteTrashBatchPermanently,
                    onEmptyTrash = viewModel::emptyTrash,
                    purgeInProgress = state.purgeInProgress
                )
            }
        }
    }

    if (showSettings) {
        SettingsSheet(
            settings = state.settings,
            thumbnailCacheBytes = state.thumbnailCacheBytes,
            updateState = state.updateState,
            onThemeModeChange = viewModel::updateThemeMode,
            onListStyleChange = viewModel::updateListStyle,
            onShowHiddenChange = viewModel::updateShowHidden,
            onConfirmBeforeTrashChange = viewModel::updateConfirmBeforeTrash,
            onDirectDeleteChange = viewModel::updateDirectDelete,
            onTrashAutoCleanChange = viewModel::updateTrashAutoClean,
            onClearThumbnailCache = viewModel::clearThumbnailCache,
            onAutoCheckUpdatesChange = viewModel::updateAutoCheckUpdates,
            onCheckUpdatesNow = { viewModel.checkForUpdates(manual = true) },
            onDismiss = { showSettings = false }
        )
    }

    if (BuildConfig.ENABLE_IN_APP_UPDATE) {
        UpdateDialog(
            state = state.updateState,
            onStartDownload = viewModel::startUpdateDownload,
            onCancelDownload = viewModel::cancelUpdateDownload,
            onOpenInstallPermission = viewModel::openInstallPermissionSettings,
            onRetryInstall = viewModel::retryInstallDownloadedApk,
            onDismiss = viewModel::dismissUpdateDialog
        )
    }
}

@Composable
private fun BotanBottomBar(
    currentTab: AppTab,
    trashCount: Int,
    onSelectTab: (AppTab) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(BotanColors.SurfaceCard)
            .navigationBarsPadding()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(BotanColors.BorderSubtle)
                .padding(top = 1.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomNavTab(
                label = AppTab.HOME.label,
                icon = Icons.Rounded.Home,
                selected = currentTab == AppTab.HOME,
                badgeCount = 0,
                onClick = { onSelectTab(AppTab.HOME) }
            )
            BottomNavTab(
                label = AppTab.FILES.label,
                icon = Icons.Rounded.Folder,
                selected = currentTab == AppTab.FILES,
                badgeCount = 0,
                onClick = { onSelectTab(AppTab.FILES) }
            )
            BottomNavTab(
                label = AppTab.TRASH.label,
                icon = Icons.Rounded.DeleteOutline,
                selected = currentTab == AppTab.TRASH,
                badgeCount = trashCount,
                onClick = { onSelectTab(AppTab.TRASH) }
            )
        }
    }
}

@Composable
private fun BottomNavTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    badgeCount: Int,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) BotanColors.AccentBlueTint else Color.Transparent)
            .border(
                width = 1.dp,
                color = if (selected) BotanColors.AccentBlue.copy(alpha = 0.25f) else Color.Transparent,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) BotanColors.AccentBlueLight else BotanColors.TextMuted,
            modifier = Modifier.size(21.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) BotanColors.AccentBlueLight else BotanColors.TextSecondary
        )
        if (badgeCount > 0) {
            Spacer(Modifier.width(5.dp))
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(BotanColors.DangerRed)
                    .padding(horizontal = 6.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White
                )
            }
        }
    }
}
