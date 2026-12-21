package com.botan.files.engine

import com.botan.files.model.FileCategory
import com.botan.files.model.TrashBatch
import com.botan.files.model.TrashItemEntry
import com.botan.files.util.Formatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.Executors

data class DeleteBatchResult(
    val batchId: String?,
    val movedPaths: Set<String>,
    val failedPaths: Set<String>
)

data class DirectDeleteResult(
    val deletedPaths: Set<String>,
    val failedPaths: Set<String>
)

data class RestoreResult(
    val restoredPaths: List<String>,
    val failedCount: Int
)

/**
 * v1.0.1: two completely separate queues.
 *  - moveDispatcher: fast metadata operations (renameTo, manifest write, rename to .purge-*). Milliseconds.
 *  - purgeDispatcher: slow physical deleteRecursively() of .purge-* folders. NEVER blocks the move queue.
 *  - listTrashBatches runs on Dispatchers.IO and never touches either queue.
 */
class InstantDeleteEngine(
    private val storageRoot: File
) {
    private fun singleThread(name: String) = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, name).apply { isDaemon = true }
    }.asCoroutineDispatcher()

    private val moveDispatcher = singleThread("botan-move-queue")
    private val purgeDispatcher = singleThread("botan-purge-queue")
    private val purgeScope = CoroutineScope(SupervisorJob() + purgeDispatcher)
    private val purgeMutex = Mutex()
    private val pendingPurges = java.util.concurrent.atomic.AtomicInteger(0)
    private val _purgeInProgress = kotlinx.coroutines.flow.MutableStateFlow(false)
    /** True while physical deletion of .purge-* folders is running in background. */
    val purgeInProgress: kotlinx.coroutines.flow.StateFlow<Boolean> = _purgeInProgress
    private val _purgeCompleted = kotlinx.coroutines.flow.MutableSharedFlow<Long>(extraBufferCapacity = 32)
    /** Emits the bytes freed each time a background purge finishes. */
    val purgeCompleted: kotlinx.coroutines.flow.SharedFlow<Long> = _purgeCompleted

    val trashRoot: File
        get() = File(storageRoot, TRASH_DIR_NAME)

    private fun ensureTrashRoot(): File {
        val dir = trashRoot
        if (!dir.exists()) {
            dir.mkdirs()
        }
        val nomedia = File(dir, ".nomedia")
        if (!nomedia.exists()) {
            runCatching { nomedia.createNewFile() }
        }
        return dir
    }

    private fun newPurgeName(): String =
        "$PURGE_PREFIX${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(6)}"

    /** Renames [entry] to a .purge-* name inside .botan-trash (instant). Returns the purge target or null. */
    private fun renameToPurge(entry: File): File? {
        if (!entry.exists()) return null
        val target = File(trashRoot, newPurgeName())
        return if (entry.renameTo(target)) target else null
    }

    /** Schedules physical deletion of .purge-* targets on the dedicated purge queue (non-blocking for callers). */
    private fun schedulePurge(targets: List<File>) {
        if (targets.isEmpty()) return
        pendingPurges.incrementAndGet()
        _purgeInProgress.value = true
        purgeScope.launch {
            var freed = 0L
            try {
                purgeMutex.withLock {
                    for (t in targets) {
                        freed += sizeOnDisk(t)
                        runCatching { t.deleteRecursively() }
                    }
                }
            } finally {
                if (pendingPurges.decrementAndGet() <= 0) {
                    pendingPurges.set(0)
                    _purgeInProgress.value = false
                }
                _purgeCompleted.tryEmit(freed)
            }
        }
    }

    private fun sizeOnDisk(file: File): Long {
        if (!file.exists()) return 0L
        if (file.isFile) return file.length().coerceAtLeast(0L)
        var sum = 0L
        runCatching {
            file.walkTopDown().forEach { if (it.isFile) sum += it.length().coerceAtLeast(0L) }
        }
        return sum
    }

    /** For tests: waits until all scheduled purges finished. */
    suspend fun awaitPurgesIdle() = withContext(purgeDispatcher) {
        purgeMutex.withLock { }
    }

    suspend fun moveToTrash(
        files: List<File>,
        sourceLabel: String? = null
    ): DeleteBatchResult = withContext(moveDispatcher) {
        if (files.isEmpty()) {
            return@withContext DeleteBatchResult(null, emptySet(), emptySet())
        }
        val root = ensureTrashRoot()
        val now = System.currentTimeMillis()
        val shortId = UUID.randomUUID().toString().take(6)
        val batchId = "lote-$now-$shortId"
        val batchDir = File(root, batchId)
        if (!batchDir.mkdirs()) {
            return@withContext DeleteBatchResult(null, emptySet(), files.map { it.absolutePath }.toSet())
        }

        val movedPaths = LinkedHashSet<String>()
        val failedPaths = LinkedHashSet<String>()
        val manifestItems = JSONArray()
        val usedNames = HashSet<String>()

        for (file in files) {
            if (!file.exists()) {
                movedPaths.add(file.absolutePath)
                continue
            }
            val isDir = file.isDirectory
            // Never walk a big directory tree here: for folders store -1 and resolve lazily (bounded) only when listing.
            val sizeBefore = if (isDir) -1L else file.length().coerceAtLeast(0L)
            val trashedName = uniqueTrashedName(file.name, usedNames)
            val target = File(batchDir, trashedName)

            val moved = moveFast(file, target)
            if (moved) {
                movedPaths.add(file.absolutePath)
                manifestItems.put(
                    JSONObject().apply {
                        put("trashedName", trashedName)
                        put("originalPath", file.absolutePath)
                        put("name", file.name)
                        put("isDirectory", isDir)
                        put("sizeBytes", sizeBefore)
                    }
                )
            } else {
                failedPaths.add(file.absolutePath)
            }
        }

        if (manifestItems.length() == 0) {
            // Nothing moved: drop the empty batch folder instantly.
            val p = renameToPurge(batchDir)
            if (p != null) schedulePurge(listOf(p)) else runCatching { batchDir.delete() }
            return@withContext DeleteBatchResult(null, movedPaths, failedPaths)
        }

        val resolvedSource = sourceLabel ?: inferSourceLabel(files)
        val manifest = JSONObject().apply {
            put("version", 2)
            put("createdAt", now)
            put("sourceLabel", resolvedSource)
            put("items", manifestItems)
        }
        runCatching {
            File(batchDir, MANIFEST_NAME).writeText(manifest.toString())
        }

        DeleteBatchResult(batchId, movedPaths, failedPaths)
    }

    /** Direct delete: renames into .purge-* on the move queue, physical deletion happens on the purge queue. */
    suspend fun deleteDirect(files: List<File>): DirectDeleteResult = withContext(moveDispatcher) {
        if (files.isEmpty()) return@withContext DirectDeleteResult(emptySet(), emptySet())
        val root = ensureTrashRoot()
        val purgeDir = File(root, newPurgeName())
        purgeDir.mkdirs()

        val deletedPaths = LinkedHashSet<String>()
        val failedPaths = LinkedHashSet<String>()
        val usedNames = HashSet<String>()

        for (file in files) {
            if (!file.exists()) {
                deletedPaths.add(file.absolutePath)
                continue
            }
            val target = File(purgeDir, uniqueTrashedName(file.name, usedNames))
            if (file.renameTo(target)) {
                deletedPaths.add(file.absolutePath)
            } else {
                if (file.deleteRecursively()) deletedPaths.add(file.absolutePath) else failedPaths.add(file.absolutePath)
            }
        }

        schedulePurge(listOf(purgeDir))
        DirectDeleteResult(deletedPaths, failedPaths)
    }

    /** Runs on Dispatchers.IO (never on the move/purge queues). Reads only top-level entries + manifest. */
    suspend fun listTrashBatches(): List<TrashBatch> = withContext(Dispatchers.IO) {
        val root = trashRoot
        if (!root.exists() || !root.isDirectory) return@withContext emptyList()
        val children = root.listFiles() ?: return@withContext emptyList()

        val batches = mutableListOf<TrashBatch>()
        for (entry in children) {
            val name = entry.name
            if (name.startsWith(".")) {
                // .nomedia, .purge-*, hidden leftovers: never listed
                if (name != LEGACY_MANIFEST_NAME) continue
            }

            if (entry.isDirectory) {
                val batch = parseDirectoryBatch(entry)
                if (batch != null) batches.add(batch)
            } else {
                val size = entry.length().coerceAtLeast(0L)
                val item = TrashItemEntry(
                    trashedPath = entry.absolutePath,
                    originalPath = File(File(storageRoot, RESTORED_FALLBACK_DIR), entry.name).absolutePath,
                    name = entry.name,
                    isDirectory = false,
                    sizeBytes = size
                )
                val preview = if (isMediaPreviewable(entry.name)) entry.absolutePath else null
                batches.add(
                    TrashBatch(
                        id = entry.name,
                        batchPath = entry.absolutePath,
                        createdAt = entry.lastModified(),
                        formattedDate = Formatters.formatBatchDate(entry.lastModified()),
                        items = listOf(item),
                        totalBytes = size,
                        formattedSize = Formatters.formatSize(size),
                        sourceLabel = "Arquivo avulso",
                        previewImagePath = preview,
                        isLegacy = true
                    )
                )
            }
        }
        batches.sortByDescending { it.createdAt }
        batches
    }

    suspend fun restoreBatch(batchId: String): RestoreResult = withContext(moveDispatcher) {
        if (batchId.startsWith(".") || batchId.contains('/') || batchId.contains("..")) {
            return@withContext RestoreResult(emptyList(), 0)
        }
        val entry = File(trashRoot, batchId)
        if (!entry.exists()) return@withContext RestoreResult(emptyList(), 0)

        val restored = mutableListOf<String>()
        var failed = 0

        if (entry.isFile) {
            val fallbackDir = File(storageRoot, RESTORED_FALLBACK_DIR).apply { mkdirs() }
            val dest = resolveCollision(File(fallbackDir, entry.name))
            if (moveFast(entry, dest)) restored.add(dest.absolutePath) else failed++
            return@withContext RestoreResult(restored, failed)
        }

        val parsed = parseDirectoryBatch(entry, forListing = false)
        if (parsed == null) {
            val p = renameToPurge(entry)
            if (p != null) schedulePurge(listOf(p))
            return@withContext RestoreResult(emptyList(), 0)
        }

        for (item in parsed.items) {
            val trashedFile = File(item.trashedPath)
            if (!trashedFile.exists()) continue

            val intendedDest = File(item.originalPath)
            intendedDest.parentFile?.mkdirs()
            val finalDest = resolveCollision(intendedDest)

            if (moveFast(trashedFile, finalDest)) restored.add(finalDest.absolutePath) else failed++
        }

        if (failed == 0) {
            // Leftovers (manifest) go to purge queue instead of blocking here.
            val p = renameToPurge(entry)
            if (p != null) schedulePurge(listOf(p))
        }
        RestoreResult(restored, failed)
    }

    /** Instant: renames the batch to .purge-* (ms) and schedules physical deletion in background. */
    suspend fun permanentlyDeleteBatch(batchId: String): Boolean = withContext(moveDispatcher) {
        if (batchId.startsWith(".") || batchId.contains('/') || batchId.contains("..")) return@withContext false
        val entry = File(trashRoot, batchId)
        if (!entry.exists()) return@withContext true
        val p = renameToPurge(entry)
        if (p != null) {
            schedulePurge(listOf(p))
            true
        } else {
            false
        }
    }

    /** Instant: renames every visible trash entry to .purge-* and schedules physical deletion in background. */
    suspend fun emptyTrash(): Int = withContext(moveDispatcher) {
        val root = trashRoot
        if (!root.exists()) return@withContext 0
        val children = root.listFiles() ?: return@withContext 0
        val purges = mutableListOf<File>()
        for (child in children) {
            if (child.name.startsWith(".")) continue
            val p = renameToPurge(child)
            if (p != null) purges.add(p)
        }
        schedulePurge(purges)
        purges.size
    }

    /**
     * Silently removes trash batches older than [maxAgeDays] days (called on startup when auto-clean is enabled).
     * Returns the number of expired batches removed.
     */
    suspend fun purgeExpiredTrash(maxAgeDays: Int, nowMillis: Long = System.currentTimeMillis()): Int =
        withContext(moveDispatcher) {
            if (maxAgeDays <= 0) return@withContext 0
            val cutoff = nowMillis - maxAgeDays.toLong() * 24L * 60L * 60L * 1000L
            val batches = listTrashBatches()
            val expired = batches.filter { it.createdAt in 1L until cutoff }
            if (expired.isEmpty()) return@withContext 0
            val purges = mutableListOf<File>()
            for (batch in expired) {
                val target = File(batch.batchPath)
                if (!target.exists()) continue
                val p = renameToPurge(target)
                if (p != null) purges.add(p)
            }
            if (purges.isNotEmpty()) schedulePurge(purges)
            purges.size
        }

    /** Startup: physically removes .purge-* leftovers from interrupted purges, on the purge queue only. */
    suspend fun cleanupStalePurges() {
        val root = trashRoot
        if (!root.exists()) return
        val stale = (root.listFiles() ?: return).filter { it.name.startsWith(PURGE_PREFIX) }
        schedulePurge(stale)
    }

    private fun parseDirectoryBatch(dir: File, forListing: Boolean = true): TrashBatch? {
        val manifestFile = File(dir, MANIFEST_NAME).takeIf { it.exists() }
            ?: File(dir, LEGACY_MANIFEST_NAME).takeIf { it.exists() }

        if (manifestFile != null) {
            val parsed = parseManifestFile(dir, manifestFile)
            if (parsed != null && parsed.items.isNotEmpty()) {
                return parsed
            }
        }

        // Legacy fallback: folder without manifest. Only ONE level is inspected, capped, with a time budget.
        val children = dir.listFiles()?.filter {
            it.name != MANIFEST_NAME && it.name != LEGACY_MANIFEST_NAME && it.name != ".nomedia"
        } ?: emptyList()

        if (children.isEmpty()) {
            if (!forListing) return null
            // Empty leftover batch folder -> hide instantly via rename, purge in background
            val p = renameToPurge(dir)
            if (p != null) schedulePurge(listOf(p))
            return null
        }

        val fallbackParent = File(storageRoot, RESTORED_FALLBACK_DIR)
        var totalBytes = 0L
        var previewPath: String? = null
        val deadline = System.currentTimeMillis() + 400L
        val entries = children.take(MAX_LEGACY_ITEMS).mapIndexed { index, child ->
            val size = when {
                child.isFile -> child.length().coerceAtLeast(0L)
                index < 50 && System.currentTimeMillis() < deadline -> boundedDirSize(child)
                else -> 0L
            }
            totalBytes += size
            if (previewPath == null) previewPath = findPreviewImage(child)
            TrashItemEntry(
                trashedPath = child.absolutePath,
                originalPath = File(fallbackParent, child.name).absolutePath,
                name = child.name,
                isDirectory = child.isDirectory,
                sizeBytes = size
            )
        }

        val createdAt = extractTimestampFromBatchName(dir.name) ?: dir.lastModified()
        return TrashBatch(
            id = dir.name,
            batchPath = dir.absolutePath,
            createdAt = createdAt,
            formattedDate = Formatters.formatBatchDate(createdAt),
            items = entries,
            totalBytes = totalBytes,
            formattedSize = Formatters.formatSize(totalBytes),
            sourceLabel = "Lote anterior",
            previewImagePath = previewPath,
            isLegacy = true
        )
    }

    private fun parseManifestFile(dir: File, manifestFile: File): TrashBatch? {
        return runCatching {
            val json = JSONObject(manifestFile.readText())
            val createdAt = json.optLong("createdAt", dir.lastModified())
            val sourceLabel = json.optString("sourceLabel", "").ifBlank { "Armazenamento" }
            val itemsArray = json.optJSONArray("items")
                ?: json.optJSONArray("entries")
                ?: return@runCatching null

            val items = mutableListOf<TrashItemEntry>()
            var totalBytes = 0L
            var previewPath: String? = null
            val deadline = System.currentTimeMillis() + 400L

            for (i in 0 until itemsArray.length()) {
                val obj = itemsArray.optJSONObject(i) ?: continue
                val trashedName = obj.optString("trashedName")
                    .ifBlank { obj.optString("trashed") }
                    .ifBlank { obj.optString("name") }
                if (trashedName.isBlank()) continue

                val trashedFile = File(dir, trashedName)
                if (!trashedFile.exists()) continue

                val originalPath = obj.optString("originalPath")
                    .ifBlank { obj.optString("original") }
                    .ifBlank { obj.optString("from") }
                    .ifBlank { File(File(storageRoot, RESTORED_FALLBACK_DIR), trashedName).absolutePath }

                val displayName = obj.optString("name").ifBlank { File(originalPath).name }
                val isDir = obj.optBoolean("isDirectory", trashedFile.isDirectory)
                val stored = obj.optLong("sizeBytes", -1L)
                val size = when {
                    stored >= 0L -> stored
                    !isDir -> trashedFile.length().coerceAtLeast(0L)
                    System.currentTimeMillis() < deadline -> boundedDirSize(trashedFile)
                    else -> 0L
                }
                totalBytes += size
                if (previewPath == null) previewPath = findPreviewImage(trashedFile)
                items.add(
                    TrashItemEntry(
                        trashedPath = trashedFile.absolutePath,
                        originalPath = originalPath,
                        name = displayName,
                        isDirectory = isDir,
                        sizeBytes = size
                    )
                )
            }

            if (items.isEmpty()) return@runCatching null

            TrashBatch(
                id = dir.name,
                batchPath = dir.absolutePath,
                createdAt = createdAt,
                formattedDate = Formatters.formatBatchDate(createdAt),
                items = items,
                totalBytes = totalBytes,
                formattedSize = Formatters.formatSize(totalBytes),
                sourceLabel = sourceLabel,
                previewImagePath = previewPath,
                isLegacy = false
            )
        }.getOrNull()
    }

    private fun moveFast(src: File, dst: File): Boolean {
        if (src.renameTo(dst)) return true
        return runCatching {
            if (src.isDirectory) {
                src.copyRecursively(dst, overwrite = true) && src.deleteRecursively()
            } else {
                src.copyTo(dst, overwrite = true)
                src.delete()
            }
        }.getOrDefault(false)
    }

    /** Size of a directory summing only its direct files (one level), capped. Never recursive. */
    private fun boundedDirSize(dir: File): Long {
        val children = dir.listFiles() ?: return 0L
        var sum = 0L
        var n = 0
        for (c in children) {
            if (++n > 5000) break
            if (c.isFile) sum += c.length().coerceAtLeast(0L)
        }
        return sum
    }

    private fun findPreviewImage(file: File): String? {
        if (file.isFile) {
            return if (isMediaPreviewable(file.name)) file.absolutePath else null
        }
        val children = file.listFiles() ?: return null
        var n = 0
        for (child in children) {
            if (++n > 200) break
            if (child.isFile && isMediaPreviewable(child.name)) return child.absolutePath
        }
        return null
    }

    private fun isMediaPreviewable(name: String): Boolean {
        val ext = name.substringAfterLast('.', "")
        val cat = FileCategory.fromExtension(ext, isDirectory = false)
        return cat == FileCategory.IMAGE || cat == FileCategory.VIDEO
    }

    private fun uniqueTrashedName(baseName: String, used: MutableSet<String>): String {
        val safe = baseName.ifBlank { "item" }
        if (used.add(safe)) return safe
        val dot = safe.lastIndexOf('.')
        val stem = if (dot > 0) safe.substring(0, dot) else safe
        val ext = if (dot > 0) safe.substring(dot) else ""
        var i = 1
        while (true) {
            val candidate = "$stem ($i)$ext"
            if (used.add(candidate)) return candidate
            i++
        }
    }

    private fun resolveCollision(target: File): File {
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

    private fun inferSourceLabel(files: List<File>): String {
        val parents = files.mapNotNull { it.parentFile?.name }.distinct()
        return when {
            parents.size == 1 -> parents.first()
            parents.size > 1 -> "Múltiplas pastas"
            else -> "Armazenamento"
        }
    }

    private fun extractTimestampFromBatchName(name: String): Long? {
        val parts = name.split('-')
        if (parts.size >= 2) return parts[1].toLongOrNull()
        return null
    }

    companion object {
        const val TRASH_DIR_NAME = ".botan-trash"
        const val MANIFEST_NAME = ".manifest.json"
        const val LEGACY_MANIFEST_NAME = "manifest.json"
        const val RESTORED_FALLBACK_DIR = "Restaurados"
        const val PURGE_PREFIX = ".purge-"
        private const val MAX_LEGACY_ITEMS = 5000
    }
}
