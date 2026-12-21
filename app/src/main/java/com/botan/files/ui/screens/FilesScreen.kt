package com.botan.files.ui.screens

import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.botan.files.model.CategoryFilter
import com.botan.files.model.ClipboardState
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import com.botan.files.engine.CategoryFolderDeleter
import com.botan.files.model.FileItem
import com.botan.files.model.ListStyle
import com.botan.files.ui.components.ClassicFolderIcon
import com.botan.files.util.Formatters
import com.botan.files.model.SortOption
import com.botan.files.model.ViewMode
import com.botan.files.ui.components.FileThumbnail
import com.botan.files.ui.theme.BotanColors
import java.io.File

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun FilesScreen(
    storageRootPath: String,
    currentDirPath: String,
    activeCategory: CategoryFilter?,
    files: List<FileItem>,
    isLoading: Boolean,
    searchQuery: String,
    isSearchOpen: Boolean,
    sortOption: SortOption,
    viewMode: ViewMode,
    listStyle: ListStyle = ListStyle.MODERN,
    selectedPaths: Set<String>,
    selectedCategoryFolders: Set<String> = emptySet(),
    clipboard: ClipboardState?,
    instantDeleteEnabled: Boolean,
    folderMissing: Boolean = false,
    categoryFoldersMode: Boolean = true,
    categorySubfolderPath: String? = null,
    categoryGroups: List<com.botan.files.engine.CategoryFolderGroup> = emptyList(),
    isCurrentFolderPinned: Boolean = false,
    onTogglePin: () -> Unit = {},
    onCategoryFoldersModeChange: (Boolean) -> Unit = {},
    onOpenCategorySubfolder: (String) -> Unit = {},
    onToggleCategoryFolderSelect: (String) -> Unit = {},
    onDeleteSelectedCategoryFolders: (permanent: Boolean) -> Unit = {},
    onNavigateUp: () -> Unit,
    onOpenFolder: (File) -> Unit,
    onOpenFile: (FileItem) -> Unit,
    onToggleSearch: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleViewMode: () -> Unit,
    onSortChange: (SortOption) -> Unit,
    onToggleSelect: (String) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onDeleteSelected: () -> Unit,
    onCopySelected: () -> Unit,
    onMoveSelected: () -> Unit,
    onPasteHere: () -> Unit,
    onCancelClipboard: () -> Unit,
    onCreateFolder: (String) -> Unit,
    onRenameItem: (FileItem, String) -> Unit,
    onShareSelected: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val isCategoryFolderSelection = selectedCategoryFolders.isNotEmpty()
    val isSelectionMode = selectedPaths.isNotEmpty() || isCategoryFolderSelection
    val activeSelectedCount = if (isCategoryFolderSelection) selectedCategoryFolders.size else selectedPaths.size
    var showSortSheet by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<FileItem?>(null) }
    var showConfirmDeleteDialog by remember { mutableStateOf(false) }
    var pendingCategoryDeletePermanent by remember { mutableStateOf<Boolean?>(null) }

    val canGoUp = activeCategory != null || currentDirPath != storageRootPath
    val showingFolders = activeCategory != null && activeCategory != CategoryFilter.DOWNLOADS &&
        categoryFoldersMode && categorySubfolderPath == null
    val headerTitle = when {
        activeCategory != null && categorySubfolderPath != null -> File(categorySubfolderPath).name.ifBlank { activeCategory.title }
        activeCategory != null -> activeCategory.title
        currentDirPath == storageRootPath -> "Armazenamento"
        else -> File(currentDirPath).name.ifBlank { "Arquivos" }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BotanColors.BgGraphite)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar
            FilesTopBar(
                title = headerTitle,
                canGoUp = canGoUp,
                isCategory = activeCategory != null,
                isSelectionMode = isSelectionMode,
                selectedCount = activeSelectedCount,
                isSearchOpen = isSearchOpen,
                searchQuery = searchQuery,
                viewMode = viewMode,
                onNavigateUp = onNavigateUp,
                onToggleSearch = onToggleSearch,
                onSearchQueryChange = onSearchQueryChange,
                onToggleViewMode = onToggleViewMode,
                onOpenSort = { showSortSheet = true },
                onOpenNewFolder = { showNewFolderDialog = true },
                onSelectAll = onSelectAll,
                onClearSelection = onClearSelection,
                showPin = activeCategory == null && currentDirPath != storageRootPath,
                isPinned = isCurrentFolderPinned,
                onTogglePin = onTogglePin
            )

            // Clickable Breadcrumb bar (folder browsing only)
            if (activeCategory == null) {
                BreadcrumbBar(
                    storageRootPath = storageRootPath,
                    currentDirPath = currentDirPath,
                    onJumpTo = onOpenFolder
                )
            } else if (activeCategory != CategoryFilter.DOWNLOADS) {
                CategoryModeBar(
                    categoryTitle = activeCategory.title,
                    subfolderName = categorySubfolderPath?.let { File(it).name },
                    foldersMode = categoryFoldersMode,
                    onModeChange = onCategoryFoldersModeChange,
                    onBackToFolders = onNavigateUp
                )
            }

            // Clipboard Banner
            if (clipboard != null && activeCategory == null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(BotanColors.AccentBlueTint)
                        .border(1.dp, BotanColors.AccentBlue.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentPaste,
                            contentDescription = null,
                            tint = BotanColors.AccentBlueLight,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (clipboard.isMove) "Mover ${clipboard.items.size} item(ns) aqui"
                            else "Colar ${clipboard.items.size} item(ns) aqui",
                            style = MaterialTheme.typography.labelMedium,
                            color = BotanColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Colar",
                            style = MaterialTheme.typography.labelMedium,
                            color = BotanColors.AccentBlueLight,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(BotanColors.AccentBlue.copy(alpha = 0.22f))
                                .clickable(onClick = onPasteHere)
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                        Text(
                            text = "Cancelar",
                            style = MaterialTheme.typography.labelMedium,
                            color = BotanColors.TextSecondary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onCancelClipboard)
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Main content area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when {
                    isLoading && files.isEmpty() && categoryGroups.isEmpty() -> {
                        DelayedLoadingIndicator(
                            label = activeCategory?.let { "Carregando ${it.title}..." } ?: "Carregando pasta...",
                            immediate = activeCategory != null
                        )
                    }

                    showingFolders -> {
                        val visibleGroups = if (searchQuery.isBlank()) categoryGroups else categoryGroups.filter {
                            it.name.contains(searchQuery.trim(), ignoreCase = true)
                        }
                        if (visibleGroups.isEmpty()) {
                            EmptyFolderView(isSearching = searchQuery.isNotBlank())
                        } else {
                            CategoryFoldersGrid(
                                groups = visibleGroups,
                                category = activeCategory!!,
                                viewMode = viewMode,
                                listStyle = listStyle,
                                selectedFolders = selectedCategoryFolders,
                                isSelectionMode = isCategoryFolderSelection,
                                onOpen = onOpenCategorySubfolder,
                                onToggleSelect = { path ->
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onToggleCategoryFolderSelect(path)
                                }
                            )
                        }
                    }

                    files.isEmpty() -> {
                        EmptyFolderView(
                            isSearching = searchQuery.isNotBlank(),
                            folderMissing = folderMissing
                        )
                    }

                    viewMode == ViewMode.LIST -> {
                        val isClassic = listStyle == ListStyle.CLASSIC_PC
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(if (isClassic) BotanColors.ClassicListBg else Color.Transparent),
                            contentPadding = PaddingValues(
                                start = if (isClassic) 0.dp else 14.dp,
                                end = if (isClassic) 0.dp else 14.dp,
                                top = if (isClassic) 0.dp else 6.dp,
                                bottom = if (isSelectionMode) 96.dp else 18.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(if (isClassic) 0.dp else 6.dp)
                        ) {
                            items(files, key = { it.path }) { item ->
                                val selected = item.path in selectedPaths
                                if (isClassic) {
                                    ClassicFileListRow(
                                        item = item,
                                        selected = selected,
                                        isSelectionMode = isSelectionMode,
                                        modifier = Modifier.animateItem(),
                                        onClick = {
                                            if (isSelectionMode) {
                                                onToggleSelect(item.path)
                                            } else if (item.isDirectory) {
                                                onOpenFolder(File(item.path))
                                            } else {
                                                onOpenFile(item)
                                            }
                                        },
                                        onLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onToggleSelect(item.path)
                                        }
                                    )
                                } else {
                                    FileListRow(
                                        item = item,
                                        selected = selected,
                                        isSelectionMode = isSelectionMode,
                                        modifier = Modifier.animateItem(),
                                        onClick = {
                                            if (isSelectionMode) {
                                                onToggleSelect(item.path)
                                            } else if (item.isDirectory) {
                                                onOpenFolder(File(item.path))
                                            } else {
                                                onOpenFile(item)
                                            }
                                        },
                                        onLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onToggleSelect(item.path)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 14.dp,
                                end = 14.dp,
                                top = 8.dp,
                                bottom = if (isSelectionMode) 96.dp else 18.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(files, key = { it.path }) { item ->
                                val selected = item.path in selectedPaths
                                FileGridCard(
                                    item = item,
                                    selected = selected,
                                    isSelectionMode = isSelectionMode,
                                    modifier = Modifier.animateItem(),
                                    onClick = {
                                        if (isSelectionMode) {
                                            onToggleSelect(item.path)
                                        } else if (item.isDirectory) {
                                            onOpenFolder(File(item.path))
                                        } else {
                                            onOpenFile(item)
                                        }
                                    },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onToggleSelect(item.path)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Fixed Bottom Selection Action Bar
        AnimatedVisibility(
            visible = isSelectionMode,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            if (isCategoryFolderSelection) {
                CategoryFolderSelectionBar(
                    onMoveToTrash = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        pendingCategoryDeletePermanent = false
                    },
                    onDeletePermanently = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        pendingCategoryDeletePermanent = true
                    }
                )
            } else {
                val singleSelected = if (selectedPaths.size == 1) {
                    files.firstOrNull { it.path in selectedPaths }
                } else null

                SelectionActionBar(
                    canRename = singleSelected != null,
                    onDelete = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (instantDeleteEnabled) {
                            onDeleteSelected()
                        } else {
                            showConfirmDeleteDialog = true
                        }
                    },
                    onMove = onMoveSelected,
                    onCopy = onCopySelected,
                    onRename = { singleSelected?.let { renameTarget = it } },
                    onShare = onShareSelected
                )
            }
        }
    }

    // Confirm Category Folder Batch Delete Dialog
    val pendingPermanent = pendingCategoryDeletePermanent
    if (pendingPermanent != null) {
        val summary = CategoryFolderDeleter.summarizeSelection(categoryGroups, selectedCategoryFolders)
        val folderWord = if (summary.folderCount == 1) "1 pasta" else "${summary.folderCount} pastas"
        val fileWord = if (summary.fileCount == 1) "1 arquivo" else "${summary.fileCount} arquivos"
        val sizePart = if (summary.totalBytes > 0L) " · ${Formatters.formatSize(summary.totalBytes)}" else ""
        AlertDialog(
            onDismissRequest = { pendingCategoryDeletePermanent = null },
            containerColor = BotanColors.SurfaceCard,
            shape = RoundedCornerShape(20.dp),
            title = {
                Text(
                    text = if (pendingPermanent) "Excluir permanentemente?" else "Mover para a Lixeira?",
                    color = BotanColors.TextPrimary
                )
            },
            text = {
                Text(
                    text = if (pendingPermanent) {
                        "Excluir definitivamente $folderWord ($fileWord$sizePart)? Esta ação não pode ser desfeita.\n\nPastas que ficarem vazias também serão removidas."
                    } else {
                        "Mover $folderWord ($fileWord$sizePart) para a Lixeira?\n\nPastas que ficarem vazias também serão removidas."
                    },
                    color = BotanColors.TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val isPerm = pendingPermanent
                        pendingCategoryDeletePermanent = null
                        onDeleteSelectedCategoryFolders(isPerm)
                    }
                ) {
                    Text(
                        text = if (pendingPermanent) "Excluir" else "Mover para Lixeira",
                        color = if (pendingPermanent) BotanColors.DangerRed else BotanColors.AccentBlueLight,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingCategoryDeletePermanent = null }) {
                    Text("Cancelar", color = BotanColors.TextSecondary)
                }
            }
        )
    }

    // Sort ModalBottomSheet
    if (showSortSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSortSheet = false },
            sheetState = sheetState,
            containerColor = BotanColors.SurfaceCard,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = "Ordenar por",
                    style = MaterialTheme.typography.titleLarge,
                    color = BotanColors.TextPrimary
                )
                Spacer(Modifier.height(14.dp))
                for (option in SortOption.entries) {
                    val active = option == sortOption
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) BotanColors.AccentBlueTint else Color.Transparent)
                            .clickable {
                                onSortChange(option)
                                showSortSheet = false
                            }
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (active) BotanColors.AccentBlueLight else BotanColors.TextPrimary
                        )
                        if (active) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = BotanColors.AccentBlueLight,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // New Folder Dialog
    if (showNewFolderDialog) {
        var folderName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            containerColor = BotanColors.SurfaceCard,
            title = { Text("Nova pasta", color = BotanColors.TextPrimary) },
            text = {
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    singleLine = true,
                    placeholder = { Text("Nome da pasta", color = BotanColors.TextMuted) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BotanColors.AccentBlue,
                        unfocusedBorderColor = BotanColors.BorderSubtle,
                        focusedTextColor = BotanColors.TextPrimary,
                        unfocusedTextColor = BotanColors.TextPrimary
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (folderName.isNotBlank()) {
                            onCreateFolder(folderName.trim())
                            showNewFolderDialog = false
                        }
                    }
                ) {
                    Text("Criar", color = BotanColors.AccentBlueLight)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) {
                    Text("Cancelar", color = BotanColors.TextSecondary)
                }
            }
        )
    }

    // Rename Dialog
    val itemToRename = renameTarget
    if (itemToRename != null) {
        var newName by remember(itemToRename.path) { mutableStateOf(itemToRename.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = BotanColors.SurfaceCard,
            title = { Text("Renomear", color = BotanColors.TextPrimary) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BotanColors.AccentBlue,
                        unfocusedBorderColor = BotanColors.BorderSubtle,
                        focusedTextColor = BotanColors.TextPrimary,
                        unfocusedTextColor = BotanColors.TextPrimary
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newName.isNotBlank() && newName.trim() != itemToRename.name) {
                            onRenameItem(itemToRename, newName.trim())
                        }
                        renameTarget = null
                    }
                ) {
                    Text("Salvar", color = BotanColors.AccentBlueLight)
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text("Cancelar", color = BotanColors.TextSecondary)
                }
            }
        )
    }

    // Optional confirmation dialog ONLY when user turned OFF instant delete in settings
    if (showConfirmDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDeleteDialog = false },
            containerColor = BotanColors.SurfaceCard,
            title = { Text("Excluir ${selectedPaths.size} item(ns)?", color = BotanColors.TextPrimary) },
            text = {
                Text(
                    "Os itens selecionados serão removidos agora.",
                    color = BotanColors.TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirmDeleteDialog = false
                        onDeleteSelected()
                    }
                ) {
                    Text("Excluir", color = BotanColors.DangerRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDeleteDialog = false }) {
                    Text("Cancelar", color = BotanColors.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun FilesTopBar(
    title: String,
    canGoUp: Boolean,
    isCategory: Boolean,
    isSelectionMode: Boolean,
    selectedCount: Int,
    isSearchOpen: Boolean,
    searchQuery: String,
    viewMode: ViewMode,
    onNavigateUp: () -> Unit,
    onToggleSearch: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleViewMode: () -> Unit,
    onOpenSort: () -> Unit,
    onOpenNewFolder: () -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    showPin: Boolean = false,
    isPinned: Boolean = false,
    onTogglePin: () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        when {
            isSelectionMode -> {
                IconButton(onClick = onClearSelection) {
                    Icon(Icons.Rounded.Close, contentDescription = "Cancelar seleção", tint = BotanColors.TextPrimary)
                }
                Text(
                    text = "$selectedCount selecionado(s)",
                    style = MaterialTheme.typography.titleMedium,
                    color = BotanColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onSelectAll) {
                    Icon(Icons.Rounded.SelectAll, contentDescription = "Selecionar tudo", tint = BotanColors.AccentBlueLight)
                }
            }

            isSearchOpen -> {
                IconButton(onClick = { onToggleSearch(false) }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Fechar busca", tint = BotanColors.TextPrimary)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(BotanColors.SurfaceCard)
                        .border(1.dp, BotanColors.BorderSubtle, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "Buscar nesta pasta...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = BotanColors.TextMuted
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = BotanColors.TextPrimary),
                        cursorBrush = SolidColor(BotanColors.AccentBlueLight),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Limpar", tint = BotanColors.TextSecondary)
                    }
                }
            }

            else -> {
                if (canGoUp) {
                    IconButton(onClick = onNavigateUp) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar", tint = BotanColors.TextPrimary)
                    }
                } else {
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = BotanColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { onToggleSearch(true) }) {
                    Icon(Icons.Rounded.Search, contentDescription = "Buscar", tint = BotanColors.TextSecondary)
                }
                IconButton(onClick = onToggleViewMode) {
                    Icon(
                        imageVector = if (viewMode == ViewMode.LIST) Icons.Rounded.GridView else Icons.AutoMirrored.Rounded.ViewList,
                        contentDescription = "Alternar visualização",
                        tint = BotanColors.TextSecondary
                    )
                }
                IconButton(onClick = onOpenSort) {
                    Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Ordenar", tint = BotanColors.TextSecondary)
                }
                if (showPin) {
                    IconButton(onClick = onTogglePin) {
                        Icon(
                            imageVector = if (isPinned) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            contentDescription = if (isPinned) "Remover dos atalhos" else "Fixar nos atalhos",
                            tint = if (isPinned) BotanColors.CatDocument else BotanColors.TextSecondary
                        )
                    }
                }
                if (!isCategory) {
                    IconButton(onClick = onOpenNewFolder) {
                        Icon(Icons.Rounded.CreateNewFolder, contentDescription = "Nova pasta", tint = BotanColors.TextSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun BreadcrumbBar(
    storageRootPath: String,
    currentDirPath: String,
    onJumpTo: (File) -> Unit
) {
    val scrollState = rememberScrollState()
    val segments = remember(storageRootPath, currentDirPath) {
        val list = mutableListOf("Interno" to File(storageRootPath))
        if (currentDirPath.startsWith(storageRootPath) && currentDirPath != storageRootPath) {
            val rel = currentDirPath.removePrefix(storageRootPath).trimStart('/')
            var acc = File(storageRootPath)
            for (part in rel.split('/').filter { it.isNotBlank() }) {
                acc = File(acc, part)
                list.add(part to acc)
            }
        }
        list
    }

    LaunchedEffect(currentDirPath) {
        scrollState.animateScrollTo(scrollState.maxValue)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        segments.forEachIndexed { index, (label, file) ->
            val isLast = index == segments.lastIndex
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (isLast) BotanColors.AccentBlueLight else BotanColors.TextSecondary,
                fontWeight = if (isLast) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isLast) BotanColors.AccentBlueTint else Color.Transparent)
                    .clickable { onJumpTo(file) }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
            if (!isLast) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = BotanColors.TextMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileListRow(
    item: FileItem,
    selected: Boolean,
    isSelectionMode: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) BotanColors.AccentBlueTint else BotanColors.SurfaceCard)
            .border(
                width = 1.dp,
                color = if (selected) BotanColors.AccentBlue.copy(alpha = 0.55f) else BotanColors.BorderSubtle,
                shape = RoundedCornerShape(14.dp)
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        FileThumbnail(item = item, size = 46.dp, cornerRadius = 12.dp)

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleMedium,
                color = BotanColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = BotanColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (isSelectionMode) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (selected) BotanColors.AccentBlue else Color.Transparent)
                    .border(
                        width = 1.5.dp,
                        color = if (selected) BotanColors.AccentBlue else BotanColors.TextMuted,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = BotanColors.OnAccent,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        } else if (item.isDirectory) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = BotanColors.TextMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileGridCard(
    item: FileItem,
    selected: Boolean,
    isSelectionMode: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) BotanColors.AccentBlueTint else BotanColors.SurfaceCard)
            .border(
                width = 1.dp,
                color = if (selected) BotanColors.AccentBlue.copy(alpha = 0.6f) else BotanColors.BorderSubtle,
                shape = RoundedCornerShape(14.dp)
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
            contentAlignment = Alignment.Center
        ) {
            FileThumbnail(
                item = item,
                size = 88.dp,
                cornerRadius = 11.dp,
                modifier = Modifier.fillMaxSize()
            )
            if (isSelectionMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(if (selected) BotanColors.AccentBlue else Color.Black.copy(alpha = 0.55f))
                        .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = BotanColors.OnAccent,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = item.name,
            style = MaterialTheme.typography.labelMedium,
            color = BotanColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = item.formattedSize,
            style = MaterialTheme.typography.labelSmall,
            color = BotanColors.TextMuted,
            maxLines = 1
        )
    }
}

@Composable
private fun SelectionActionBar(
    canRename: Boolean,
    onDelete: () -> Unit,
    onMove: () -> Unit,
    onCopy: () -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(BotanColors.SurfaceElevated)
            .border(1.dp, BotanColors.BorderSubtle, RoundedCornerShape(18.dp))
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        ActionBarItem(
            label = "Excluir",
            icon = Icons.Rounded.Delete,
            tint = BotanColors.DangerRed,
            highlight = true,
            onClick = onDelete
        )
        ActionBarItem(
            label = "Mover",
            icon = Icons.Rounded.ContentCut,
            tint = BotanColors.TextPrimary,
            onClick = onMove
        )
        ActionBarItem(
            label = "Copiar",
            icon = Icons.Rounded.ContentCopy,
            tint = BotanColors.TextPrimary,
            onClick = onCopy
        )
        ActionBarItem(
            label = "Renomear",
            icon = Icons.Rounded.DriveFileRenameOutline,
            tint = if (canRename) BotanColors.TextPrimary else BotanColors.TextMuted,
            enabled = canRename,
            onClick = onRename
        )
        ActionBarItem(
            label = "Enviar",
            icon = Icons.Rounded.Share,
            tint = BotanColors.TextPrimary,
            onClick = onShare
        )
    }
}

@Composable
private fun ActionBarItem(
    label: String,
    icon: ImageVector,
    tint: Color,
    enabled: Boolean = true,
    highlight: Boolean = false,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (highlight) BotanColors.DangerRedTint else Color.Transparent)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
            if (highlight) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint
        )
    }
}

@Composable
private fun EmptyFolderView(isSearching: Boolean, folderMissing: Boolean = false) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(BotanColors.SurfaceCard)
                .border(1.dp, BotanColors.BorderSubtle, RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isSearching) Icons.Rounded.Search else Icons.Rounded.FolderOpen,
                contentDescription = null,
                tint = BotanColors.TextMuted,
                modifier = Modifier.size(30.dp)
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = when {
                isSearching -> "Nenhum resultado encontrado"
                folderMissing -> "Esta pasta está vazia"
                else -> "Pasta vazia"
            },
            style = MaterialTheme.typography.titleMedium,
            color = BotanColors.TextPrimary
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = when {
                isSearching -> "Tente buscar por outro nome."
                folderMissing -> "Pasta vazia · nenhum arquivo encontrado (a pasta não existe mais neste aparelho)."
                else -> "Não há arquivos ou subpastas aqui no momento."
            },
            style = MaterialTheme.typography.bodySmall,
            color = BotanColors.TextMuted
        )
    }
}


@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ClassicFileListRow(
    item: FileItem,
    selected: Boolean,
    isSelectionMode: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (selected) BotanColors.AccentBlueTint else Color.Transparent)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick
                )
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (item.isDirectory) {
                ClassicFolderIcon(
                    size = 42.dp,
                    hasItems = item.childCount != 0
                )
            } else {
                FileThumbnail(item = item, size = 40.dp, cornerRadius = 8.dp)
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = BotanColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (item.isDirectory) Formatters.formatItemCount(item.childCount) else item.formattedSize,
                        style = MaterialTheme.typography.bodySmall,
                        color = BotanColors.TextSecondary,
                        maxLines = 1
                    )
                    Text(
                        text = Formatters.formatClassicDate(item.lastModified),
                        style = MaterialTheme.typography.bodySmall,
                        color = BotanColors.TextSecondary,
                        maxLines = 1
                    )
                }
            }

            if (isSelectionMode) {
                SelectionCheckCircle(selected = selected)
            }
        }
        HorizontalDivider(
            color = BotanColors.DividerSubtle,
            thickness = 0.8.dp
        )
    }
}

@Composable
private fun SelectionCheckCircle(selected: Boolean) {
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(if (selected) BotanColors.AccentBlue else Color.Transparent)
            .border(
                width = 1.5.dp,
                color = if (selected) BotanColors.AccentBlue else BotanColors.TextMuted,
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = BotanColors.OnAccent,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun CategoryFolderSelectionBar(
    onMoveToTrash: () -> Unit,
    onDeletePermanently: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(BotanColors.SurfaceElevated)
            .border(1.dp, BotanColors.BorderSubtle, RoundedCornerShape(18.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        ActionBarItem(
            icon = Icons.Rounded.DeleteOutline,
            label = "Mover para Lixeira",
            tint = BotanColors.AccentBlueLight,
            onClick = onMoveToTrash
        )
        ActionBarItem(
            icon = Icons.Rounded.DeleteForever,
            label = "Excluir permanentemente",
            tint = BotanColors.DangerRed,
            onClick = onDeletePermanently
        )
    }
}

@Composable
private fun DelayedLoadingIndicator(
    label: String = "Carregando...",
    immediate: Boolean = false
) {
    var visible by remember { mutableStateOf(immediate) }
    LaunchedEffect(immediate) {
        if (!immediate) {
            kotlinx.coroutines.delay(90L)
            visible = true
        }
    }
    if (visible) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator(
                    color = BotanColors.AccentBlue,
                    trackColor = BotanColors.SurfaceElevated,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(34.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = BotanColors.TextSecondary
                )
            }
        }
    }
}

@Composable
private fun CategoryModeBar(
    categoryTitle: String,
    subfolderName: String?,
    foldersMode: Boolean,
    onModeChange: (Boolean) -> Unit,
    onBackToFolders: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = categoryTitle,
                style = MaterialTheme.typography.labelMedium,
                color = if (subfolderName == null) BotanColors.AccentBlueLight else BotanColors.TextSecondary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = subfolderName != null, onClick = onBackToFolders)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
            if (subfolderName != null) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = BotanColors.TextMuted,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = subfolderName,
                    style = MaterialTheme.typography.labelMedium,
                    color = BotanColors.AccentBlueLight,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }
        }
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(BotanColors.SurfaceCard)
                .border(1.dp, BotanColors.BorderSubtle, RoundedCornerShape(12.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            SegmentChip("Pastas", selected = foldersMode) { onModeChange(true) }
            SegmentChip("Todos", selected = !foldersMode) { onModeChange(false) }
        }
    }
}

@Composable
private fun SegmentChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = if (selected) BotanColors.OnAccent else BotanColors.TextSecondary,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) BotanColors.AccentBlue else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CategoryFoldersGrid(
    groups: List<com.botan.files.engine.CategoryFolderGroup>,
    category: CategoryFilter,
    viewMode: ViewMode,
    listStyle: ListStyle,
    selectedFolders: Set<String>,
    isSelectionMode: Boolean,
    onOpen: (String) -> Unit,
    onToggleSelect: (String) -> Unit
) {
    val visualCovers = category == CategoryFilter.IMAGES || category == CategoryFilter.VIDEOS
    val isClassic = listStyle == ListStyle.CLASSIC_PC

    if (viewMode == ViewMode.LIST) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(if (isClassic) BotanColors.ClassicListBg else Color.Transparent),
            contentPadding = PaddingValues(
                start = if (isClassic) 0.dp else 14.dp,
                end = if (isClassic) 0.dp else 14.dp,
                top = if (isClassic) 0.dp else 6.dp,
                bottom = if (isSelectionMode) 96.dp else 18.dp
            ),
            verticalArrangement = Arrangement.spacedBy(if (isClassic) 0.dp else 6.dp)
        ) {
            items(groups, key = { it.folderPath }) { group ->
                val selected = group.folderPath in selectedFolders
                val cover = group.cover
                if (isClassic) {
                    Column(modifier = Modifier.fillMaxWidth().animateItem()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (selected) BotanColors.AccentBlueTint else Color.Transparent)
                                .combinedClickable(
                                    onClick = {
                                        if (isSelectionMode) onToggleSelect(group.folderPath)
                                        else onOpen(group.folderPath)
                                    },
                                    onLongClick = { onToggleSelect(group.folderPath) }
                                )
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            ClassicFolderIcon(size = 42.dp, hasItems = group.count > 0)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = group.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = BotanColors.TextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(3.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = Formatters.formatItemCount(group.count) +
                                            if (group.formattedSize.isNotBlank()) " · ${group.formattedSize}" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BotanColors.TextSecondary,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = Formatters.formatClassicDate(group.latestModified),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BotanColors.TextSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                            if (isSelectionMode) {
                                SelectionCheckCircle(selected = selected)
                            }
                        }
                        HorizontalDivider(color = BotanColors.DividerSubtle, thickness = 0.8.dp)
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) BotanColors.AccentBlueTint else BotanColors.SurfaceCard)
                            .border(
                                width = 1.dp,
                                color = if (selected) BotanColors.AccentBlue.copy(alpha = 0.55f) else BotanColors.BorderSubtle,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .combinedClickable(
                                onClick = {
                                    if (isSelectionMode) onToggleSelect(group.folderPath)
                                    else onOpen(group.folderPath)
                                },
                                onLongClick = { onToggleSelect(group.folderPath) }
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (visualCovers && cover != null) {
                            FileThumbnail(item = cover, size = 52.dp, cornerRadius = 12.dp)
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(BotanColors.CatFolder.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Folder,
                                    contentDescription = null,
                                    tint = BotanColors.CatFolder,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = group.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = BotanColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (group.showRelativePath) group.subtitle + " · " + group.relativePath else group.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = BotanColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isSelectionMode) {
                            SelectionCheckCircle(selected = selected)
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = BotanColors.TextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 14.dp,
            end = 14.dp,
            top = 6.dp,
            bottom = if (isSelectionMode) 96.dp else 18.dp
        ),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(groups, key = { it.folderPath }) { group ->
            val selected = group.folderPath in selectedFolders
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (selected) BotanColors.AccentBlueTint else BotanColors.SurfaceCard)
                    .border(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) BotanColors.AccentBlue else BotanColors.BorderSubtle,
                        shape = RoundedCornerShape(16.dp)
                    )
                    .combinedClickable(
                        onClick = {
                            if (isSelectionMode) onToggleSelect(group.folderPath)
                            else onOpen(group.folderPath)
                        },
                        onLongClick = { onToggleSelect(group.folderPath) }
                    )
                    .padding(10.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    val cover = group.cover
                    if (visualCovers && cover != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1.35f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(BotanColors.SurfaceElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            FileThumbnail(
                                item = cover,
                                size = 160.dp,
                                cornerRadius = 12.dp,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    } else if (isClassic) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1.9f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(BotanColors.SurfaceElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            ClassicFolderIcon(size = 48.dp, hasItems = group.count > 0)
                        }
                    } else {
                        val tint = when (category) {
                            CategoryFilter.AUDIO -> BotanColors.CatAudio
                            CategoryFilter.DOCUMENTS -> BotanColors.CatDocument
                            CategoryFilter.APKS -> BotanColors.CatApk
                            else -> BotanColors.CatFolder
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1.9f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(tint.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Folder,
                                contentDescription = null,
                                tint = tint,
                                modifier = Modifier.size(44.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = group.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = BotanColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = group.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = BotanColors.TextSecondary,
                        maxLines = 1
                    )
                    if (group.showRelativePath) {
                        Text(
                            text = group.relativePath,
                            style = MaterialTheme.typography.labelSmall,
                            color = BotanColors.TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (isSelectionMode) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                    ) {
                        SelectionCheckCircle(selected = selected)
                    }
                }
            }
        }
    }
}
