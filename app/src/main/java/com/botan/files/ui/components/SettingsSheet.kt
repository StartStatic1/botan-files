package com.botan.files.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.botan.files.BuildConfig
import com.botan.files.model.AppSettings
import com.botan.files.model.AppThemeMode
import com.botan.files.model.ListStyle
import com.botan.files.model.TrashAutoClean
import com.botan.files.ui.theme.BotanColors
import com.botan.files.update.UpdateUiState
import com.botan.files.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    settings: AppSettings,
    thumbnailCacheBytes: Long,
    updateState: UpdateUiState,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onListStyleChange: (ListStyle) -> Unit,
    onShowHiddenChange: (Boolean) -> Unit,
    onConfirmBeforeTrashChange: (Boolean) -> Unit,
    onDirectDeleteChange: (Boolean) -> Unit,
    onTrashAutoCleanChange: (TrashAutoClean) -> Unit,
    onClearThumbnailCache: () -> Unit,
    onAutoCheckUpdatesChange: (Boolean) -> Unit,
    onCheckUpdatesNow: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = BotanColors.SurfaceCard,
        contentColor = BotanColors.TextPrimary,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column {
                Text(
                    text = "Configurações",
                    style = MaterialTheme.typography.titleLarge,
                    color = BotanColors.TextPrimary
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Botan Files v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.bodySmall,
                    color = BotanColors.TextMuted
                )
            }

            // 1. Aparência
            SettingsSection(title = "Aparência") {
                SegmentedOptionRow(
                    title = "Tema",
                    subtitle = "Escuro, Claro, Sistema ou Botan (noturno ciano e rosa)",
                    options = AppThemeMode.entries.map { it to it.label },
                    selected = settings.themeMode,
                    onSelect = onThemeModeChange
                )
                HorizontalDivider(color = BotanColors.BorderSubtle, thickness = 1.dp)
                SegmentedOptionRow(
                    title = "Estilo da lista",
                    subtitle = "Moderno em cartões ou Clássico estilo PC com pastinhas amarelas",
                    options = ListStyle.entries.map { it to it.label },
                    selected = settings.listStyle,
                    onSelect = onListStyleChange
                )
            }

            // 2. Arquivos e pastas
            SettingsSection(title = "Arquivos e pastas") {
                SettingToggleRow(
                    title = "Mostrar arquivos ocultos",
                    subtitle = "Exibir arquivos e pastas iniciados com ponto (.)",
                    checked = settings.showHidden,
                    onCheckedChange = onShowHiddenChange
                )
                HorizontalDivider(color = BotanColors.BorderSubtle, thickness = 1.dp)
                SettingToggleRow(
                    title = "Confirmar antes de mover para a Lixeira",
                    subtitle = "Pede confirmação antes de apagar; desligado remove na hora com Desfazer (5s)",
                    checked = settings.confirmBeforeTrash,
                    onCheckedChange = onConfirmBeforeTrashChange
                )
                HorizontalDivider(color = BotanColors.BorderSubtle, thickness = 1.dp)
                SettingToggleRow(
                    title = "Excluir direto (sem lixeira)",
                    subtitle = "Apaga arquivos definitivamente em vez de mover para a Lixeira Botan",
                    checked = settings.directDelete,
                    onCheckedChange = onDirectDeleteChange,
                    dangerAccent = true
                )
            }

            // 3. Lixeira
            SettingsSection(title = "Lixeira") {
                SegmentedOptionRow(
                    title = "Limpeza automática",
                    subtitle = "Remove automaticamente itens antigos da Lixeira ao abrir o app",
                    options = TrashAutoClean.entries.map { it to it.label },
                    selected = settings.trashAutoClean,
                    onSelect = onTrashAutoCleanChange
                )
            }

            // 4. Armazenamento
            SettingsSection(title = "Armazenamento") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onClearThumbnailCache)
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(BotanColors.AccentBlueTint),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CleaningServices,
                            contentDescription = null,
                            tint = BotanColors.AccentBlueLight,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Limpar cache de miniaturas",
                            style = MaterialTheme.typography.titleMedium,
                            color = BotanColors.TextPrimary
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Espaço ocupado: ${Formatters.formatSize(thumbnailCacheBytes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = BotanColors.TextSecondary
                        )
                    }
                    Text(
                        text = "Limpar",
                        style = MaterialTheme.typography.labelMedium,
                        color = BotanColors.AccentBlueLight,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(BotanColors.AccentBlueTint)
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }

            // 5. Atualizações (apenas na distribuição direta) / Sobre (Google Play)
            if (BuildConfig.ENABLE_IN_APP_UPDATE) {
            SettingsSection(title = "Atualizações") {
                SettingToggleRow(
                    title = "Verificar atualizações ao abrir",
                    subtitle = "Avisa automaticamente quando houver nova versão do Botan Files",
                    checked = settings.autoCheckUpdates,
                    onCheckedChange = onAutoCheckUpdatesChange
                )
                HorizontalDivider(color = BotanColors.BorderSubtle, thickness = 1.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Versão atual: v${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.titleMedium,
                                color = BotanColors.TextPrimary
                            )
                            val statusText = when (updateState) {
                                is UpdateUiState.Checking -> "Verificando atualizações..."
                                is UpdateUiState.UpToDate -> "Você já está na versão mais recente"
                                is UpdateUiState.Available -> "Nova versão disponível: v${updateState.info.versionName}"
                                is UpdateUiState.Error -> updateState.message
                                else -> "Atualização direta pelo app, sem precisar baixar manualmente"
                            }
                            val statusColor = when (updateState) {
                                is UpdateUiState.UpToDate -> Color(0xFF16A34A)
                                is UpdateUiState.Available -> BotanColors.AccentBlueLight
                                is UpdateUiState.Error -> BotanColors.DangerRed
                                else -> BotanColors.TextSecondary
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.bodySmall,
                                color = statusColor
                            )
                        }
                    }

                    Button(
                        onClick = onCheckUpdatesNow,
                        enabled = updateState !is UpdateUiState.Checking && updateState !is UpdateUiState.Downloading,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BotanColors.AccentBlue,
                            contentColor = BotanColors.OnAccent
                        )
                    ) {
                        if (updateState is UpdateUiState.Checking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Verificando...")
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.SystemUpdate,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Verificar atualizações agora")
                        }
                    }
                }
            }
            } else {
                SettingsSection(title = "Sobre") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Botan Files",
                            style = MaterialTheme.typography.titleMedium,
                            color = BotanColors.TextPrimary
                        )
                        Text(
                            text = "Versão atual: v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.bodySmall,
                            color = BotanColors.TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = BotanColors.AccentBlueLight,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 4.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(BotanColors.BgGraphite)
                .border(1.dp, BotanColors.BorderSubtle, RoundedCornerShape(16.dp))
        ) {
            content()
        }
    }
}

@Composable
private fun <T> SegmentedOptionRow(
    title: String,
    subtitle: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = BotanColors.TextPrimary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = BotanColors.TextSecondary
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(BotanColors.SurfaceCard)
                .border(1.dp, BotanColors.BorderSubtle, RoundedCornerShape(12.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEach { (value, label) ->
                val isSelected = value == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (isSelected) BotanColors.AccentBlue else Color.Transparent)
                        .clickable { onSelect(value) }
                        .padding(vertical = 8.dp, horizontal = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) BotanColors.OnAccent else BotanColors.TextSecondary,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    dangerAccent: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = BotanColors.TextPrimary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = BotanColors.TextSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = if (dangerAccent) BotanColors.DangerRed else BotanColors.AccentBlue,
                uncheckedThumbColor = BotanColors.TextSecondary,
                uncheckedTrackColor = BotanColors.SurfaceElevated,
                uncheckedBorderColor = BotanColors.BorderSubtle
            )
        )
    }
}
