package com.botan.files.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.botan.files.R
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.botan.files.BuildConfig
import com.botan.files.ui.theme.BotanColors
import com.botan.files.update.UpdateUiState
import com.botan.files.util.Formatters

@Composable
fun UpdateDialog(
    state: UpdateUiState,
    onStartDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onOpenInstallPermission: () -> Unit,
    onRetryInstall: () -> Unit,
    onDismiss: () -> Unit
) {
    when (state) {
        is UpdateUiState.Available -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = BotanColors.SurfaceCard,
                titleContentColor = BotanColors.TextPrimary,
                textContentColor = BotanColors.TextSecondary,
                shape = RoundedCornerShape(20.dp),
                icon = {
                    Image(
                        painter = painterResource(R.drawable.botan_mascot_icon),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                },
                title = {
                    Column {
                        Text(
                            text = "Nova atualização disponível",
                            style = MaterialTheme.typography.titleLarge,
                            color = BotanColors.TextPrimary
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "v${state.info.versionName} (atual: v${BuildConfig.VERSION_NAME})",
                            style = MaterialTheme.typography.bodySmall,
                            color = BotanColors.AccentBlueLight,
                            fontWeight = FontWeight.Medium
                        )
                    }
                },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val notes = state.info.releaseNotes.ifBlank {
                            "Melhorias de desempenho, estabilidade e novos recursos."
                        }
                        Text(
                            text = notes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = BotanColors.TextSecondary
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = onStartDownload,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BotanColors.AccentBlue,
                            contentColor = BotanColors.OnAccent
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Baixar e instalar")
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) {
                        Text("Depois", color = BotanColors.TextSecondary)
                    }
                }
            )
        }

        is UpdateUiState.Downloading -> {
            AlertDialog(
                onDismissRequest = {},
                containerColor = BotanColors.SurfaceCard,
                titleContentColor = BotanColors.TextPrimary,
                textContentColor = BotanColors.TextSecondary,
                shape = RoundedCornerShape(20.dp),
                title = {
                    Text(
                        text = "Baixando v${state.info.versionName}...",
                        style = MaterialTheme.typography.titleMedium,
                        color = BotanColors.TextPrimary
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val progress = state.progress
                        if (progress != null) {
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.fillMaxWidth(),
                                color = BotanColors.AccentBlue,
                                trackColor = BotanColors.SurfaceElevated
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = BotanColors.AccentBlue,
                                trackColor = BotanColors.SurfaceElevated
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val sizeLabel = if (state.totalBytes > 0L) {
                                "${Formatters.formatSize(state.downloadedBytes)} / ${Formatters.formatSize(state.totalBytes)}"
                            } else {
                                Formatters.formatSize(state.downloadedBytes)
                            }
                            Text(
                                text = sizeLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = BotanColors.TextSecondary
                            )
                            if (progress != null) {
                                Text(
                                    text = "${(progress * 100).toInt()}%",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BotanColors.AccentBlueLight,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = onCancelDownload) {
                        Text("Cancelar", color = BotanColors.DangerRed)
                    }
                }
            )
        }

        is UpdateUiState.NeedsInstallPermission -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = BotanColors.SurfaceCard,
                titleContentColor = BotanColors.TextPrimary,
                textContentColor = BotanColors.TextSecondary,
                shape = RoundedCornerShape(20.dp),
                title = {
                    Text(
                        text = "Autorizar instalação",
                        style = MaterialTheme.typography.titleLarge,
                        color = BotanColors.TextPrimary
                    )
                },
                text = {
                    Text(
                        text = "O download da versão ${state.info.versionName} foi concluído!\n\nPara instalar pelo próprio app, ative \"Permitir desta fonte\" para o Botan Files nas configurações do Android e depois toque em \"Instalar\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BotanColors.TextSecondary
                    )
                },
                confirmButton = {
                    Button(
                        onClick = onOpenInstallPermission,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BotanColors.AccentBlue,
                            contentColor = BotanColors.OnAccent
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Abrir configurações")
                    }
                },
                dismissButton = {
                    TextButton(onClick = onRetryInstall) {
                        Text("Já permiti, instalar", color = BotanColors.AccentBlueLight)
                    }
                }
            )
        }

        else -> Unit
    }
}
