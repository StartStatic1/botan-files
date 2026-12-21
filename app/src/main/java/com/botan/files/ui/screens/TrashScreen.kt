package com.botan.files.ui.screens

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderDelete
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.botan.files.model.TrashBatch
import com.botan.files.ui.theme.BotanColors
import com.botan.files.util.Formatters
import java.io.File

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrashScreen(
    batches: List<TrashBatch>,
    isLoading: Boolean,
    totalItemCount: Int,
    totalBytes: Long,
    onRefresh: () -> Unit,
    onRestoreBatch: (TrashBatch) -> Unit,
    onDeleteBatchPermanently: (TrashBatch) -> Unit,
    onEmptyTrash: () -> Unit,
    purgeInProgress: Boolean = false
) {
    var showEmptyConfirm by remember { mutableStateOf(false) }
    var confirmCount by remember { mutableStateOf(0) }
    var confirmBytes by remember { mutableStateOf(0L) }
    var purgeDoneVisible by remember { mutableStateOf(false) }
    var wasPurging by remember { mutableStateOf(false) }
    LaunchedEffect(purgeInProgress) {
        if (purgeInProgress) {
            wasPurging = true
            purgeDoneVisible = false
        } else if (wasPurging) {
            wasPurging = false
            purgeDoneVisible = true
            kotlinx.coroutines.delay(2500L)
            purgeDoneVisible = false
        }
    }
    LaunchedEffect(batches.isEmpty()) {
        if (batches.isEmpty()) showEmptyConfirm = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BotanColors.BgGraphite)
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Lixeira Botan",
                    style = MaterialTheme.typography.titleLarge,
                    color = BotanColors.TextPrimary
                )
                Text(
                    text = if (totalItemCount == 0) "Limpa"
                    else "$totalItemCount item(ns) · ${Formatters.formatSize(totalBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = BotanColors.TextSecondary
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onRefresh) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Atualizar lixeira",
                        tint = BotanColors.TextSecondary
                    )
                }
                if (batches.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(BotanColors.DangerRedTint)
                            .border(1.dp, BotanColors.DangerRed.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                            .clickable {
                                if (batches.isNotEmpty()) {
                                    confirmCount = totalItemCount
                                    confirmBytes = totalBytes
                                    showEmptyConfirm = true
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteForever,
                            contentDescription = null,
                            tint = BotanColors.DangerRed,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Esvaziar",
                            style = MaterialTheme.typography.labelMedium,
                            color = BotanColors.DangerRed,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        PurgeStatusChip(running = purgeInProgress, doneVisible = purgeDoneVisible)

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when {
                isLoading && batches.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            color = BotanColors.AccentBlueLight,
                            strokeWidth = 2.5.dp
                        )
                    }
                }

                batches.isEmpty() -> {
                    EmptyTrashView()
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(batches, key = { it.id }) { batch ->
                            TrashBatchCard(
                                batch = batch,
                                modifier = Modifier.animateItem(),
                                onRestore = { onRestoreBatch(batch) },
                                onDeleteForever = { onDeleteBatchPermanently(batch) }
                            )
                        }
                        item(key = "trash_spacer") {
                            Spacer(Modifier.height(16.dp))
                        }
                    }
                }
            }
        }
    }

    if (showEmptyConfirm && batches.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { showEmptyConfirm = false },
            containerColor = BotanColors.SurfaceCard,
            title = { Text("Esvaziar Lixeira?", color = BotanColors.TextPrimary) },
            text = {
                Text(
                    "Todos os $confirmCount itens (${Formatters.formatSize(confirmBytes)}) serão apagados definitivamente e não poderão ser recuperados.",
                    color = BotanColors.TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showEmptyConfirm = false
                        onEmptyTrash()
                    }
                ) {
                    Text("Apagar tudo", color = BotanColors.DangerRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEmptyConfirm = false }) {
                    Text("Cancelar", color = BotanColors.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun TrashBatchCard(
    batch: TrashBatch,
    modifier: Modifier = Modifier,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit
) {
    val context = LocalContext.current
    val previewTitle = when {
        batch.items.size == 1 -> batch.items.first().name
        batch.items.size > 1 -> "${batch.items.first().name} e mais ${batch.items.size - 1}"
        else -> batch.id
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(BotanColors.SurfaceCard)
            .border(1.dp, BotanColors.BorderSubtle, RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(BotanColors.SurfaceElevated)
                    .border(1.dp, BotanColors.BorderSubtle, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                val preview = batch.previewImagePath
                if (preview != null) {
                    val req = remember(preview) {
                        ImageRequest.Builder(context)
                            .data(File(preview))
                            .size(192)
                            .crossfade(120)
                            .build()
                    }
                    AsyncImage(
                        model = req,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.FolderDelete,
                        contentDescription = null,
                        tint = BotanColors.TextSecondary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = previewTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = BotanColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "${batch.sourceLabel} · ${batch.itemCount} item(ns) · ${batch.formattedSize}",
                    style = MaterialTheme.typography.bodySmall,
                    color = BotanColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = batch.formattedDate,
                    style = MaterialTheme.typography.labelSmall,
                    color = BotanColors.TextMuted
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(BotanColors.AccentBlueTint)
                    .border(1.dp, BotanColors.AccentBlue.copy(alpha = 0.3f), RoundedCornerShape(11.dp))
                    .clickable(onClick = onRestore)
                    .padding(vertical = 9.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Restore,
                    contentDescription = null,
                    tint = BotanColors.AccentBlueLight,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Restaurar",
                    style = MaterialTheme.typography.labelMedium,
                    color = BotanColors.AccentBlueLight,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(BotanColors.SurfaceElevated)
                    .border(1.dp, BotanColors.BorderSubtle, RoundedCornerShape(11.dp))
                    .clickable(onClick = onDeleteForever)
                    .padding(vertical = 9.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteForever,
                    contentDescription = null,
                    tint = BotanColors.DangerRed,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Apagar de vez",
                    style = MaterialTheme.typography.labelMedium,
                    color = BotanColors.DangerRed,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun EmptyTrashView() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(BotanColors.SurfaceCard)
                .border(1.dp, BotanColors.BorderSubtle, RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = null,
                tint = BotanColors.TextMuted,
                modifier = Modifier.size(32.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "A Lixeira está vazia",
            style = MaterialTheme.typography.titleMedium,
            color = BotanColors.TextPrimary
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Itens excluídos com o Modo Instantâneo aparecem aqui em lotes para você restaurar ou apagar definitivamente.",
            style = MaterialTheme.typography.bodySmall,
            color = BotanColors.TextMuted,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun PurgeStatusChip(running: Boolean, doneVisible: Boolean) {
    androidx.compose.animation.AnimatedVisibility(visible = running || doneVisible) {
        Row(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(BotanColors.SurfaceCard)
                .border(1.dp, BotanColors.BorderSubtle, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (running) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = BotanColors.AccentBlueLight
                )
                Text(
                    text = "Liberando espaço em segundo plano...",
                    style = MaterialTheme.typography.labelMedium,
                    color = BotanColors.TextSecondary
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = SuccessGreen,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Espaço liberado",
                    style = MaterialTheme.typography.labelMedium,
                    color = SuccessGreen
                )
            }
        }
    }
}

internal val SuccessGreen = androidx.compose.ui.graphics.Color(0xFF22C55E)
