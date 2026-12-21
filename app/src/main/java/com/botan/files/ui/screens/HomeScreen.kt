package com.botan.files.ui.screens

import androidx.compose.material.icons.rounded.Star
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.botan.files.model.CategoryCounts
import com.botan.files.model.CategoryFilter
import com.botan.files.model.OriginGroup
import com.botan.files.model.StorageInfo
import com.botan.files.ui.components.FileThumbnail
import com.botan.files.ui.theme.BotanColors
import com.botan.files.util.Formatters

@Composable
fun HomeScreen(
    storageInfo: StorageInfo?,
    categoryCounts: CategoryCounts,
    todayGroups: List<OriginGroup>,
    isTodayLoading: Boolean,
    trashItemCount: Int,
    pinnedFolders: List<com.botan.files.engine.PinnedFolder> = emptyList(),
    onOpenPinned: (String) -> Unit = {},
    onRemovePinned: (String) -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenStorage: () -> Unit,
    onOpenCategory: (CategoryFilter) -> Unit,
    onOpenQuickFolder: (String) -> Unit,
    onOpenTrash: () -> Unit,
    onRefreshToday: () -> Unit,
    onCleanToday: (List<OriginGroup>) -> Unit,
    onOpenFile: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(BotanColors.BgGraphite),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        item(key = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(BotanColors.AccentBlueLight, BotanColors.AccentBlue)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Botan Files",
                            style = MaterialTheme.typography.titleLarge,
                            color = BotanColors.TextPrimary
                        )
                        Text(
                            text = "Gerenciador instantâneo",
                            style = MaterialTheme.typography.labelSmall,
                            color = BotanColors.TextMuted
                        )
                    }
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(BotanColors.SurfaceCard)
                        .border(1.dp, BotanColors.BorderSubtle, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Configurações",
                        tint = BotanColors.TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Storage Card
        item(key = "storage") {
            StorageCard(
                info = storageInfo,
                onClick = onOpenStorage
            )
        }

        // Quick Access Chips
        item(key = "quick_access") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Acesso rápido",
                    style = MaterialTheme.typography.titleMedium,
                    color = BotanColors.TextPrimary,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickChip("Downloads", Icons.Rounded.Download, BotanColors.AccentBlueLight, highlighted = true) {
                        onOpenQuickFolder("Download")
                    }
                    QuickChip("Armazenamento", Icons.Rounded.Smartphone, BotanColors.AccentBlueLight) {
                        onOpenStorage()
                    }
                    QuickChip("Câmera", Icons.Rounded.CameraAlt, BotanColors.CatImage) {
                        onOpenQuickFolder("DCIM/Camera")
                    }
                    QuickChip("Capturas", Icons.Rounded.Screenshot, BotanColors.CatVideo) {
                        onOpenQuickFolder("Screenshots")
                    }
                    QuickChip("WhatsApp", Icons.Rounded.Chat, BotanColors.CatApk) {
                        onOpenQuickFolder("WhatsApp")
                    }
                    QuickChip(
                        label = if (trashItemCount > 0) "Lixeira ($trashItemCount)" else "Lixeira",
                        icon = Icons.Rounded.DeleteOutline,
                        tint = BotanColors.DangerRed
                    ) {
                        onOpenTrash()
                    }
                }
            }
        }


        // Meus atalhos (pastas criadas ou fixadas)
        if (pinnedFolders.isNotEmpty()) {
            item(key = "my_shortcuts") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Meus atalhos",
                            style = MaterialTheme.typography.titleMedium,
                            color = BotanColors.TextPrimary
                        )
                        Text(
                            text = "Segure para remover",
                            style = MaterialTheme.typography.labelSmall,
                            color = BotanColors.TextMuted
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (pin in pinnedFolders) {
                            PinnedChip(
                                label = pin.name,
                                onClick = { onOpenPinned(pin.path) },
                                onLongClick = { onRemovePinned(pin.path) }
                            )
                        }
                    }
                }
            }
        }

        // Categories 2x3 Grid
        item(key = "categories") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Categorias",
                    style = MaterialTheme.typography.titleMedium,
                    color = BotanColors.TextPrimary,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
                CategoryGrid(
                    counts = categoryCounts,
                    onSelect = onOpenCategory
                )
            }
        }

        // Today by Origin Card
        item(key = "today_origin") {
            TodayByOriginCard(
                groups = todayGroups,
                isLoading = isTodayLoading,
                onRefresh = onRefreshToday,
                onCleanToday = { onCleanToday(todayGroups) },
                onOpenFile = onOpenFile
            )
        }

        item(key = "bottom_spacer") {
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun StorageCard(
    info: StorageInfo?,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(BotanColors.SurfaceCard)
            .border(1.dp, BotanColors.BorderSubtle, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(BotanColors.AccentBlueTint),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Smartphone,
                        contentDescription = null,
                        tint = BotanColors.AccentBlueLight,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column {
                    Text(
                        text = "Armazenamento Interno",
                        style = MaterialTheme.typography.titleMedium,
                        color = BotanColors.TextPrimary
                    )
                    Text(
                        text = if (info != null) "${info.formattedFree} disponíveis" else "Calculando...",
                        style = MaterialTheme.typography.bodySmall,
                        color = BotanColors.TextSecondary
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (info != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(BotanColors.AccentBlueTint)
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = info.formattedPercent,
                            style = MaterialTheme.typography.labelMedium,
                            color = BotanColors.AccentBlueLight,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = BotanColors.TextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // Modern gradient progress bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(BotanColors.SurfaceElevated)
        ) {
            val fraction = (info?.usedFraction ?: 0f).coerceIn(0.02f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(8.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(BotanColors.AccentBlue, BotanColors.AccentBlueLight)
                        )
                    )
            )
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (info != null) "Usado: ${info.formattedUsed}" else "Usado: —",
                style = MaterialTheme.typography.labelMedium,
                color = BotanColors.TextSecondary
            )
            Text(
                text = if (info != null) "Total: ${info.formattedTotal}" else "Total: —",
                style = MaterialTheme.typography.labelMedium,
                color = BotanColors.TextMuted
            )
        }
    }
}

private data class CategoryTileSpec(
    val filter: CategoryFilter,
    val icon: ImageVector,
    val color: Color
)

@Composable
private fun CategoryGrid(
    counts: CategoryCounts,
    onSelect: (CategoryFilter) -> Unit
) {
    val rows = listOf(
        listOf(
            CategoryTileSpec(CategoryFilter.IMAGES, Icons.Rounded.Image, BotanColors.CatImage),
            CategoryTileSpec(CategoryFilter.VIDEOS, Icons.Rounded.VideoLibrary, BotanColors.CatVideo),
            CategoryTileSpec(CategoryFilter.AUDIO, Icons.Rounded.AudioFile, BotanColors.CatAudio)
        ),
        listOf(
            CategoryTileSpec(CategoryFilter.DOCUMENTS, Icons.Rounded.Description, BotanColors.CatDocument),
            CategoryTileSpec(CategoryFilter.APKS, Icons.Rounded.Android, BotanColors.CatApk),
            CategoryTileSpec(CategoryFilter.DOWNLOADS, Icons.Rounded.Download, BotanColors.CatFolder)
        )
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (row in rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                for (spec in row) {
                    val count = counts.countFor(spec.filter)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(BotanColors.SurfaceCard)
                            .border(1.dp, BotanColors.BorderSubtle, RoundedCornerShape(16.dp))
                            .clickable { onSelect(spec.filter) }
                            .padding(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(spec.color.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = spec.icon,
                                contentDescription = null,
                                tint = spec.color,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = spec.filter.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = BotanColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "$count",
                            style = MaterialTheme.typography.bodySmall,
                            color = BotanColors.TextMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickChip(
    label: String,
    icon: ImageVector,
    tint: Color,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (highlighted) BotanColors.AccentBlueTint else BotanColors.SurfaceCard)
            .border(1.dp, if (highlighted) BotanColors.AccentBlue.copy(alpha = 0.45f) else BotanColors.BorderSubtle, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = BotanColors.TextPrimary
        )
    }
}

@Composable
private fun TodayByOriginCard(
    groups: List<OriginGroup>,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onCleanToday: () -> Unit,
    onOpenFile: (String) -> Unit
) {
    val totalCount = groups.sumOf { it.files.size }
    val totalBytes = groups.sumOf { it.totalBytes }
    val previewFiles = groups.flatMap { it.files }.sortedByDescending { it.lastModified }.take(10)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(BotanColors.SurfaceCard)
            .border(1.dp, BotanColors.BorderSubtle, RoundedCornerShape(20.dp))
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Hoje por Origem",
                    style = MaterialTheme.typography.titleMedium,
                    color = BotanColors.TextPrimary
                )
                Text(
                    text = when {
                        isLoading -> "Verificando pastas de hoje..."
                        totalCount == 0 -> "Nenhum arquivo novo hoje"
                        else -> "$totalCount arquivo(s) · ${Formatters.formatSize(totalBytes)}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = BotanColors.TextSecondary
                )
            }
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = BotanColors.AccentBlueLight
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (totalCount > 0) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(BotanColors.DangerRedTint)
                                .border(1.dp, BotanColors.DangerRed.copy(alpha = 0.28f), RoundedCornerShape(10.dp))
                                .clickable(onClick = onCleanToday)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CleaningServices,
                                contentDescription = null,
                                tint = BotanColors.DangerRed,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Limpar hoje",
                                style = MaterialTheme.typography.labelMedium,
                                color = BotanColors.DangerRed
                            )
                        }
                    }
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Atualizar",
                            tint = BotanColors.TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        if (!isLoading && groups.isEmpty()) {
            Spacer(Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(BotanColors.BgGraphite)
                    .padding(vertical = 18.dp, horizontal = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Tudo organizado — nada novo em Downloads, Câmera, Capturas, WhatsApp ou Telegram hoje.",
                    style = MaterialTheme.typography.bodySmall,
                    color = BotanColors.TextMuted
                )
            }
        } else if (groups.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))

            // Origin pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (group in groups) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(BotanColors.SurfaceElevated)
                            .border(1.dp, BotanColors.BorderSubtle, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = group.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = BotanColors.TextPrimary
                        )
                        Text(
                            text = "${group.files.size} · ${group.formattedSize}",
                            style = MaterialTheme.typography.labelSmall,
                            color = BotanColors.AccentBlueLight
                        )
                    }
                }
            }

            if (previewFiles.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(previewFiles, key = { it.path }) { item ->
                        Column(
                            modifier = Modifier
                                .width(64.dp)
                                .clickable { onOpenFile(item.path) },
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            FileThumbnail(item = item, size = 60.dp, cornerRadius = 12.dp)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = BotanColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun PinnedChip(
    label: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(BotanColors.SurfaceCard)
            .border(1.dp, BotanColors.BorderSubtle, RoundedCornerShape(14.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 13.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Star,
            contentDescription = null,
            tint = BotanColors.CatDocument,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = BotanColors.TextPrimary,
            maxLines = 1
        )
    }
}
