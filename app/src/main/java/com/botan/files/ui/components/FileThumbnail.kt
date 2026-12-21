package com.botan.files.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import com.botan.files.model.FileCategory
import com.botan.files.model.FileItem
import com.botan.files.ui.theme.BotanColors
import com.botan.files.util.ApkIconLoader
import java.io.File

@Composable
fun FileThumbnail(
    item: FileItem,
    size: Dp = 46.dp,
    cornerRadius: Dp = 12.dp,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(cornerRadius)
    val context = LocalContext.current

    when (item.category) {
        FileCategory.IMAGE, FileCategory.VIDEO -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(shape)
                    .background(BotanColors.SurfaceElevated)
                    .border(1.dp, BotanColors.BorderSubtle, shape),
                contentAlignment = Alignment.Center
            ) {
                val request = remember(item.path, item.lastModified) {
                    ImageRequest.Builder(context)
                        .data(File(item.path))
                        .size(256)
                        .apply {
                            if (item.category == FileCategory.VIDEO) {
                                videoFrameMillis(1000L)
                            }
                        }
                        .crossfade(120)
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = item.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (item.category == FileCategory.VIDEO) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.62f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        FileCategory.APK -> {
            var apkBitmap by remember(item.path) { mutableStateOf<ImageBitmap?>(ApkIconLoader.getCached(item.path)) }
            LaunchedEffect(item.path) {
                if (apkBitmap == null) {
                    apkBitmap = ApkIconLoader.load(context, item.path)
                }
            }
            Box(
                modifier = modifier
                    .size(size)
                    .clip(shape)
                    .background(BotanColors.CatApk.copy(alpha = 0.14f))
                    .border(1.dp, BotanColors.CatApk.copy(alpha = 0.25f), shape),
                contentAlignment = Alignment.Center
            ) {
                val bmp = apkBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = item.name,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(6.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Android,
                        contentDescription = null,
                        tint = BotanColors.CatApk,
                        modifier = Modifier.size(size * 0.52f)
                    )
                }
            }
        }

        else -> {
            val (icon, tint) = categoryVisual(item.category)
            Box(
                modifier = modifier
                    .size(size)
                    .clip(shape)
                    .background(tint.copy(alpha = 0.14f))
                    .border(1.dp, tint.copy(alpha = 0.22f), shape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(size * 0.52f)
                )
            }
        }
    }
}

fun categoryVisual(category: FileCategory): Pair<ImageVector, Color> = when (category) {
    FileCategory.FOLDER -> Icons.Rounded.Folder to BotanColors.CatFolder
    FileCategory.IMAGE -> Icons.Rounded.Image to BotanColors.CatImage
    FileCategory.VIDEO -> Icons.Rounded.VideoFile to BotanColors.CatVideo
    FileCategory.AUDIO -> Icons.Rounded.AudioFile to BotanColors.CatAudio
    FileCategory.DOCUMENT -> Icons.Rounded.Description to BotanColors.CatDocument
    FileCategory.APK -> Icons.Rounded.Android to BotanColors.CatApk
    FileCategory.ARCHIVE -> Icons.Rounded.FolderZip to BotanColors.CatArchive
    FileCategory.OTHER -> Icons.Rounded.InsertDriveFile to BotanColors.CatOther
}


/**
 * Classic PC golden/yellow folder icon (matches desktop-style file explorers).
 * Shows subtle paper edge when [hasItems] is true.
 */
@Composable
fun ClassicFolderIcon(
    size: Dp = 42.dp,
    hasItems: Boolean = true,
    modifier: Modifier = Modifier
) {
    androidx.compose.foundation.Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val corner = androidx.compose.ui.geometry.CornerRadius(w * 0.09f, w * 0.09f)

        // Back tab
        val tabPath = androidx.compose.ui.graphics.Path().apply {
            val topY = h * 0.14f
            val bodyTopY = h * 0.27f
            val tabEndX = w * 0.44f
            val tabSlopeX = w * 0.52f
            val r = w * 0.08f
            moveTo(r, topY)
            lineTo(tabEndX, topY)
            lineTo(tabSlopeX, bodyTopY)
            lineTo(w - r, bodyTopY)
            quadraticTo(w, bodyTopY, w, bodyTopY + r)
            lineTo(w, h * 0.86f - r)
            quadraticTo(w, h * 0.86f, w - r, h * 0.86f)
            lineTo(r, h * 0.86f)
            quadraticTo(0f, h * 0.86f, 0f, h * 0.86f - r)
            lineTo(0f, topY + r)
            quadraticTo(0f, topY, r, topY)
            close()
        }
        drawPath(tabPath, color = BotanColors.ClassicFolderBack)

        // Optional subtle white sheet peeking inside for non-empty folders
        if (hasItems) {
            drawRoundRect(
                color = Color(0xFFFAFAF9),
                topLeft = androidx.compose.ui.geometry.Offset(w * 0.10f, h * 0.25f),
                size = androidx.compose.ui.geometry.Size(w * 0.80f, h * 0.14f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.03f, w * 0.03f)
            )
        }

        // Front golden body
        drawRoundRect(
            color = BotanColors.ClassicFolderFront,
            topLeft = androidx.compose.ui.geometry.Offset(0f, h * 0.30f),
            size = androidx.compose.ui.geometry.Size(w, h * 0.58f),
            cornerRadius = corner
        )

        // Subtle top highlight line on front face
        drawRoundRect(
            color = BotanColors.ClassicFolderHighlight,
            topLeft = androidx.compose.ui.geometry.Offset(w * 0.04f, h * 0.31f),
            size = androidx.compose.ui.geometry.Size(w * 0.92f, h * 0.05f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.02f, w * 0.02f)
        )
    }
}
