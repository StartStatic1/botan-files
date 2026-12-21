package com.botan.files.engine

import android.content.Context
import android.os.StatFs
import android.provider.MediaStore
import com.botan.files.model.CategoryCounts
import com.botan.files.model.CategoryFilter
import com.botan.files.model.FileCategory
import com.botan.files.model.FileItem
import com.botan.files.model.OriginGroup
import com.botan.files.model.SortOption
import com.botan.files.model.StorageInfo
import com.botan.files.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

object FileRepository {

    suspend fun listFolder(
        dir: File,
        showHidden: Boolean,
        sortOption: SortOption
    ): List<FileItem> = withContext(Dispatchers.IO) {
        if (!dir.exists() || !dir.isDirectory) return@withContext emptyList()
        val rawFiles = runCatching { dir.listFiles() }.getOrNull() ?: return@withContext emptyList()
        val today = LocalDate.now()

        val items = ArrayList<FileItem>(rawFiles.size)
        for (file in rawFiles) {
            val name = file.name
            if (name == InstantDeleteEngine.TRASH_DIR_NAME) continue
            if (!showHidden && name.startsWith(".")) continue
            items.add(toFileItem(file, today, showHidden))
        }
        sortItems(items, sortOption)
    }

    fun filterAndSort(
        items: List<FileItem>,
        query: String,
        sortOption: SortOption
    ): List<FileItem> {
        val trimmed = query.trim()
        val filtered = if (trimmed.isEmpty()) {
            items
        } else {
            items.filter { it.name.contains(trimmed, ignoreCase = true) }
        }
        return sortItems(filtered, sortOption)
    }

    fun sortItems(items: List<FileItem>, sortOption: SortOption): List<FileItem> {
        if (items.size <= 1) return items
        return when (sortOption) {
            SortOption.NAME_ASC -> items.sortedWith(
                compareBy<FileItem> { !it.isDirectory }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            )
            SortOption.DATE_DESC -> items.sortedWith(
                compareBy<FileItem> { !it.isDirectory }
                    .thenByDescending { it.lastModified }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            )
            SortOption.SIZE_DESC, SortOption.COUNT_DESC -> items.sortedWith(
                compareBy<FileItem> { !it.isDirectory }
                    .thenByDescending { it.sizeBytes }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            )
            SortOption.NAME_DESC -> items.sortedWith(
                compareBy<FileItem> { !it.isDirectory }
                    .thenByDescending(String.CASE_INSENSITIVE_ORDER) { it.name }
            )
            SortOption.DATE_ASC -> items.sortedWith(
                compareBy<FileItem> { !it.isDirectory }
                    .thenBy { it.lastModified }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            )
            SortOption.SIZE_ASC, SortOption.COUNT_ASC -> items.sortedWith(
                compareBy<FileItem> { !it.isDirectory }
                    .thenBy { it.sizeBytes }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            )
        }
    }

    fun toFileItem(file: File, today: LocalDate = LocalDate.now(), showHidden: Boolean = false): FileItem {
        val isDir = file.isDirectory
        val name = file.name
        val ext = if (isDir) "" else name.substringAfterLast('.', "").lowercase()
        val category = FileCategory.fromExtension(ext, isDir)
        val size = if (isDir) 0L else file.length().coerceAtLeast(0L)
        val modified = file.lastModified()
        val childCount = if (isDir) {
            runCatching {
                file.list()?.count { entry ->
                    entry != InstantDeleteEngine.TRASH_DIR_NAME && (showHidden || !entry.startsWith("."))
                } ?: 0
            }.getOrDefault(0)
        } else -1
        val formattedSize = if (isDir) Formatters.formatItemCount(childCount) else Formatters.formatSize(size)
        val formattedDate = Formatters.formatDate(modified, today)
        val subtitle = if (isDir) {
            "$formattedSize · $formattedDate"
        } else {
            "$formattedSize · $formattedDate"
        }
        return FileItem(
            path = file.absolutePath,
            name = name,
            isDirectory = isDir,
            sizeBytes = size,
            lastModified = modified,
            extension = ext,
            category = category,
            formattedSize = formattedSize,
            formattedDate = formattedDate,
            subtitle = subtitle,
            childCount = childCount
        )
    }

    suspend fun getStorageInfo(storageRoot: File): StorageInfo = withContext(Dispatchers.IO) {
        try {
            val stat = StatFs(storageRoot.absolutePath)
            val total = stat.totalBytes.coerceAtLeast(1L)
            val free = stat.availableBytes.coerceAtLeast(0L)
            val used = (total - free).coerceAtLeast(0L)
            val fraction = (used.toFloat() / total.toFloat()).coerceIn(0f, 1f)
            StorageInfo(
                usedBytes = used,
                totalBytes = total,
                freeBytes = free,
                usedFraction = fraction,
                usedPercent = (fraction * 100f).toInt().coerceIn(0, 100),
                formattedPercent = Formatters.formatPercent(fraction),
                formattedUsed = Formatters.formatSize(used),
                formattedTotal = Formatters.formatSize(total),
                formattedFree = Formatters.formatSize(free)
            )
        } catch (_: Throwable) {
            StorageInfo(0L, 1L, 0L, 0f, 0, "0,0%", "0 B", "0 B", "0 B")
        }
    }

    suspend fun scanTodayByOrigin(
        storageRoot: File,
        timeoutMs: Long = 4000L
    ): List<OriginGroup> = withContext(Dispatchers.IO) {
        val today = LocalDate.now()
        val startOfTodayMillis = today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

        val targets = listOf(
            OriginTarget(
                id = "whatsapp",
                label = "WhatsApp",
                relativePaths = listOf(
                    "Android/media/com.whatsapp/WhatsApp/Media",
                    "WhatsApp/Media"
                ),
                maxDepth = 2
            ),
            OriginTarget(
                id = "telegram",
                label = "Telegram",
                relativePaths = listOf(
                    "Pictures/Telegram",
                    "Documents/Telegram",
                    "Android/media/org.telegram.messenger/Telegram"
                ),
                maxDepth = 2
            ),
            OriginTarget(
                id = "downloads",
                label = "Downloads",
                relativePaths = listOf("Download"),
                maxDepth = 2
            ),
            OriginTarget(
                id = "camera",
                label = "Câmera",
                relativePaths = listOf("DCIM/Camera"),
                maxDepth = 1
            ),
            OriginTarget(
                id = "screenshots",
                label = "Capturas",
                relativePaths = listOf("Pictures/Screenshots", "DCIM/Screenshots"),
                maxDepth = 1
            )
        )

        val result = withTimeoutOrNull(timeoutMs) {
            val groups = mutableListOf<OriginGroup>()
            for (target in targets) {
                val collected = mutableListOf<FileItem>()
                val seenPaths = HashSet<String>()
                var inspected = 0

                for (rel in target.relativePaths) {
                    val dir = File(storageRoot, rel)
                    if (!dir.exists() || !dir.isDirectory) continue
                    collectTodayFiles(
                        dir = dir,
                        depth = 0,
                        maxDepth = target.maxDepth,
                        startOfTodayMillis = startOfTodayMillis,
                        today = today,
                        out = collected,
                        seen = seenPaths,
                        inspectedCounter = { ++inspected },
                        maxInspect = 1500
                    )
                }

                if (collected.isNotEmpty()) {
                    collected.sortByDescending { it.lastModified }
                    val totalBytes = collected.sumOf { it.sizeBytes }
                    groups.add(
                        OriginGroup(
                            id = target.id,
                            label = target.label,
                            files = collected,
                            totalBytes = totalBytes,
                            formattedSize = Formatters.formatSize(totalBytes)
                        )
                    )
                }
            }
            groups
        }
        result ?: emptyList()
    }

    private fun collectTodayFiles(
        dir: File,
        depth: Int,
        maxDepth: Int,
        startOfTodayMillis: Long,
        today: LocalDate,
        out: MutableList<FileItem>,
        seen: MutableSet<String>,
        inspectedCounter: () -> Int,
        maxInspect: Int
    ) {
        if (depth > maxDepth) return
        val children = runCatching { dir.listFiles() }.getOrNull() ?: return
        for (child in children) {
            if (inspectedCounter() > maxInspect) return
            val name = child.name
            if (name.startsWith(".") || name == "Sent" || name == "Private") continue
            if (child.isDirectory) {
                if (depth < maxDepth) {
                    collectTodayFiles(
                        dir = child,
                        depth = depth + 1,
                        maxDepth = maxDepth,
                        startOfTodayMillis = startOfTodayMillis,
                        today = today,
                        out = out,
                        seen = seen,
                        inspectedCounter = inspectedCounter,
                        maxInspect = maxInspect
                    )
                }
            } else {
                val modified = child.lastModified()
                if (modified >= startOfTodayMillis && seen.add(child.absolutePath)) {
                    out.add(toFileItem(child, today))
                }
            }
        }
    }

    suspend fun loadCategoryCounts(
        context: Context,
        storageRoot: File
    ): CategoryCounts = withContext(Dispatchers.IO) {
        val images = countMediaStore(context, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        val videos = countMediaStore(context, MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
        val audio = countMediaStore(context, MediaStore.Audio.Media.EXTERNAL_CONTENT_URI)
        val docs = countMediaStore(
            context,
            MediaStore.Files.getContentUri("external"),
            selection = "${MediaStore.Files.FileColumns.MIME_TYPE} IN ('application/pdf','text/plain','application/msword','application/vnd.openxmlformats-officedocument.wordprocessingml.document','application/vnd.ms-excel','application/vnd.openxmlformats-officedocument.spreadsheetml.sheet','application/vnd.ms-powerpoint','application/vnd.openxmlformats-officedocument.presentationml.presentation')"
        )
        val apks = countMediaStore(
            context,
            MediaStore.Files.getContentUri("external"),
            selection = "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE '%.apk'"
        )
        val downloadsDir = File(storageRoot, "Download")
        val downloads = runCatching {
            downloadsDir.listFiles()?.count { !it.name.startsWith(".") } ?: 0
        }.getOrDefault(0)

        CategoryCounts(
            images = images,
            videos = videos,
            audio = audio,
            documents = docs,
            apks = apks,
            downloads = downloads
        )
    }

    suspend fun loadCategoryFiles(
        context: Context,
        filter: CategoryFilter,
        storageRoot: File,
        sortOption: SortOption
    ): List<FileItem> = withContext(Dispatchers.IO) {
        if (filter == CategoryFilter.DOWNLOADS) {
            return@withContext listFolder(File(storageRoot, "Download"), showHidden = false, sortOption = sortOption)
        }

        val uri = when (filter) {
            CategoryFilter.IMAGES -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            CategoryFilter.VIDEOS -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            CategoryFilter.AUDIO -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            CategoryFilter.DOCUMENTS, CategoryFilter.APKS -> MediaStore.Files.getContentUri("external")
            CategoryFilter.DOWNLOADS -> MediaStore.Files.getContentUri("external")
        }

        val selection = when (filter) {
            CategoryFilter.DOCUMENTS -> "${MediaStore.Files.FileColumns.MIME_TYPE} IN ('application/pdf','text/plain','application/msword','application/vnd.openxmlformats-officedocument.wordprocessingml.document','application/vnd.ms-excel','application/vnd.openxmlformats-officedocument.spreadsheetml.sheet','application/vnd.ms-powerpoint','application/vnd.openxmlformats-officedocument.presentationml.presentation')"
            CategoryFilter.APKS -> "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE '%.apk'"
            else -> null
        }

        val projection = arrayOf(
            MediaStore.MediaColumns.DATA,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED
        )
        val today = LocalDate.now()
        val items = mutableListOf<FileItem>()

        runCatching {
            context.contentResolver.query(
                uri,
                projection,
                selection,
                null,
                "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                val dataCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                val nameCol = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                val sizeCol = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                val dateCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)

                var limit = 0
                while (cursor.moveToNext() && limit < 20000) {
                    val path = if (dataCol >= 0) cursor.getString(dataCol) else null
                    if (path.isNullOrBlank()) continue
                    if (path.contains("/${InstantDeleteEngine.TRASH_DIR_NAME}/")) continue
                    val file = File(path)
                    if (!file.exists() || file.isDirectory) continue

                    val name = (if (nameCol >= 0) cursor.getString(nameCol) else null) ?: file.name
                    val size = if (sizeCol >= 0) cursor.getLong(sizeCol).coerceAtLeast(0L) else file.length()
                    val modifiedSec = if (dateCol >= 0) cursor.getLong(dateCol) else 0L
                    val modifiedMs = if (modifiedSec > 0L) modifiedSec * 1000L else file.lastModified()
                    val ext = name.substringAfterLast('.', "").lowercase()
                    val category = FileCategory.fromExtension(ext, isDirectory = false)
                    val formattedSize = Formatters.formatSize(size)
                    val formattedDate = Formatters.formatDate(modifiedMs, today)

                    items.add(
                        FileItem(
                            path = path,
                            name = name,
                            isDirectory = false,
                            sizeBytes = size,
                            lastModified = modifiedMs,
                            extension = ext,
                            category = category,
                            formattedSize = formattedSize,
                            formattedDate = formattedDate,
                            subtitle = "$formattedSize · $formattedDate"
                        )
                    )
                    limit++
                }
            }
        }
        sortItems(items, sortOption)
    }

    suspend fun createFolder(parentDir: File, folderName: String): Boolean = withContext(Dispatchers.IO) {
        val clean = folderName.trim()
        if (clean.isEmpty() || clean.contains('/')) return@withContext false
        val target = File(parentDir, clean)
        if (target.exists()) return@withContext false
        runCatching { target.mkdirs() }.getOrDefault(false)
    }

    suspend fun renameFile(file: File, newName: String): Boolean = withContext(Dispatchers.IO) {
        val clean = newName.trim()
        if (clean.isEmpty() || clean.contains('/')) return@withContext false
        val parent = file.parentFile ?: return@withContext false
        val target = File(parent, clean)
        if (target.exists()) return@withContext false
        runCatching { file.renameTo(target) }.getOrDefault(false)
    }

    suspend fun copyOrMoveFiles(
        files: List<File>,
        destDir: File,
        isMove: Boolean
    ): Int = withContext(Dispatchers.IO) {
        if (!destDir.exists() || !destDir.isDirectory) return@withContext 0
        var succeeded = 0
        for (src in files) {
            if (!src.exists()) continue
            if (isMove && src.parentFile?.absolutePath == destDir.absolutePath) continue
            // Prevent moving a folder into itself
            if (src.isDirectory && destDir.absolutePath.startsWith(src.absolutePath + File.separator)) continue

            val target = resolveDestCollision(File(destDir, src.name))
            val ok = runCatching {
                if (isMove) {
                    if (src.renameTo(target)) true
                    else if (src.isDirectory) src.copyRecursively(target, overwrite = true) && src.deleteRecursively()
                    else {
                        src.copyTo(target, overwrite = true)
                        src.delete()
                    }
                } else {
                    if (src.isDirectory) src.copyRecursively(target, overwrite = true)
                    else {
                        src.copyTo(target, overwrite = true)
                        true
                    }
                }
            }.getOrDefault(false)
            if (ok) succeeded++
        }
        succeeded
    }

    private fun resolveDestCollision(target: File): File {
        if (!target.exists()) return target
        val parent = target.parentFile ?: return target
        val name = target.name
        val dot = name.lastIndexOf('.')
        val stem = if (dot > 0 && !target.isDirectory) name.substring(0, dot) else name
        val ext = if (dot > 0 && !target.isDirectory) name.substring(dot) else ""
        var i = 1
        while (true) {
            val candidate = File(parent, "$stem ($i)$ext")
            if (!candidate.exists()) return candidate
            i++
        }
    }

    private fun countMediaStore(
        context: Context,
        uri: android.net.Uri,
        selection: String? = null
    ): Int {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(MediaStore.MediaColumns._ID),
                selection,
                null,
                null
            )?.use { it.count } ?: 0
        }.getOrDefault(0)
    }

    private data class OriginTarget(
        val id: String,
        val label: String,
        val relativePaths: List<String>,
        val maxDepth: Int
    )
}
