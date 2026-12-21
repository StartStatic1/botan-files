package com.botan.files.engine

import android.content.Context
import android.media.MediaScannerConnection
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Keeps the Android MediaStore (and therefore the Gallery/Photos app) in sync with file operations.
 * Renaming a folder does NOT remove the MediaStore rows of the files that were inside it,
 * so after moving/deleting we explicitly delete those rows by path prefix.
 */
object MediaStoreSync {

    private val uris by lazy {
        listOf(
            MediaStore.Files.getContentUri("external"),
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        )
    }

    /** Removes MediaStore rows for each path and everything below it (folder contents). */
    suspend fun removePathsFromMediaStore(context: Context, paths: Collection<String>): Int =
        withContext(Dispatchers.IO) {
            if (paths.isEmpty()) return@withContext 0
            val resolver = context.contentResolver
            val data = MediaStore.MediaColumns.DATA
            var removed = 0
            for (raw in paths) {
                val path = raw.trimEnd('/')
                if (path.isEmpty()) continue
                val selection = "$data = ? OR $data LIKE ? ESCAPE '\\'"
                val args = arrayOf(path, escapeLike(path) + "/%")
                for (uri in uris) {
                    runCatching { resolver.delete(uri, selection, args) }
                        .getOrNull()
                        ?.let { if (it > 0) removed += it }
                }
            }
            removed
        }

    /**
     * Startup cleanup: removes MediaStore rows whose file no longer exists on disk
     * (ghost entries left by v1.0.0 when a whole folder was renamed into the trash).
     * Runs in background; only rows with a non-empty DATA path that does not exist are removed.
     */
    suspend fun removeStaleRows(context: Context): Int = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val uri = MediaStore.Files.getContentUri("external")
        val staleIds = ArrayList<Long>()
        runCatching {
            resolver.query(
                uri,
                arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DATA),
                null,
                null,
                null
            )?.use { c ->
                val idCol = c.getColumnIndex(MediaStore.MediaColumns._ID)
                val dataCol = c.getColumnIndex(MediaStore.MediaColumns.DATA)
                if (idCol < 0 || dataCol < 0) return@use
                while (c.moveToNext()) {
                    val path = c.getString(dataCol) ?: continue
                    if (path.isBlank()) continue
                    if (!File(path).exists()) staleIds.add(c.getLong(idCol))
                }
            }
        }
        var removed = 0
        staleIds.chunked(400).forEach { chunk ->
            val placeholders = chunk.joinToString(",") { "?" }
            runCatching {
                resolver.delete(
                    uri,
                    MediaStore.MediaColumns._ID + " IN (" + placeholders + ")",
                    chunk.map { it.toString() }.toTypedArray()
                )
            }.getOrNull()?.let { removed += it }
        }
        removed
    }

    /**
     * Re-indexes restored paths so they show up again in the Gallery.
     * Directories are expanded (bounded) because scanFile on a directory does not index its children reliably.
     */
    suspend fun rescanRestoredPaths(context: Context, paths: Collection<String>, maxFiles: Int = 20000) =
        withContext(Dispatchers.IO) {
            if (paths.isEmpty()) return@withContext
            val toScan = LinkedHashSet<String>()
            val parents = LinkedHashSet<String>()
            for (p in paths) {
                val f = File(p)
                f.parentFile?.let { parents.add(it.absolutePath) }
                if (f.isDirectory) {
                    toScan.add(f.absolutePath)
                    collectFiles(f, toScan, maxFiles, 0)
                } else {
                    toScan.add(f.absolutePath)
                }
            }
            toScan.addAll(parents)
            toScan.chunked(500).forEach { chunk ->
                runCatching {
                    MediaScannerConnection.scanFile(context.applicationContext, chunk.toTypedArray(), null, null)
                }
            }
        }

    private fun collectFiles(dir: File, out: MutableSet<String>, max: Int, depth: Int) {
        if (depth > 8 || out.size >= max) return
        val children = dir.listFiles() ?: return
        for (c in children) {
            if (out.size >= max) return
            out.add(c.absolutePath)
            if (c.isDirectory) collectFiles(c, out, max, depth + 1)
        }
    }

    fun escapeLike(value: String): String =
        value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
}
