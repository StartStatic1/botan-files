package com.botan.files.engine

import com.botan.files.model.FileItem
import java.io.File

data class CategoryFolderSelectionSummary(
    val folderCount: Int,
    val fileCount: Int,
    val totalBytes: Long
)

/**
 * Pure, testable logic for batch-deleting folders from the Categories "Pastas" view
 * and pruning any physical directories that become empty afterwards.
 */
object CategoryFolderDeleter {

    fun collectFilesForFolders(
        allFiles: List<FileItem>,
        selectedFolderPaths: Set<String>
    ): List<FileItem> {
        if (allFiles.isEmpty() || selectedFolderPaths.isEmpty()) return emptyList()
        return allFiles.filter { item ->
            !item.isDirectory && File(item.path).parent?.let { it in selectedFolderPaths } == true
        }
    }

    fun summarizeSelection(
        groups: List<CategoryFolderGroup>,
        selectedFolderPaths: Set<String>
    ): CategoryFolderSelectionSummary {
        if (selectedFolderPaths.isEmpty()) {
            return CategoryFolderSelectionSummary(0, 0, 0L)
        }
        val selected = groups.filter { it.folderPath in selectedFolderPaths }
        return CategoryFolderSelectionSummary(
            folderCount = selected.size,
            fileCount = selected.sumOf { it.count },
            totalBytes = selected.sumOf { it.totalBytes.coerceAtLeast(0L) }
        )
    }

    /**
     * Deletes any directory in [folderPaths] that still exists, is strictly inside [storageRoot],
     * and has zero remaining entries after its category files were moved/deleted.
     * Returns the list of pruned directory paths.
     */
    fun pruneEmptyDirectories(
        folderPaths: Set<String>,
        storageRoot: File
    ): List<String> {
        if (folderPaths.isEmpty()) return emptyList()
        val rootCanonical = runCatching { storageRoot.canonicalPath }.getOrElse { storageRoot.absolutePath }.trimEnd('/')
        val pruned = mutableListOf<String>()
        for (path in folderPaths) {
            val dir = File(path)
            if (!dir.exists() || !dir.isDirectory) continue
            val dirCanonical = runCatching { dir.canonicalPath }.getOrElse { dir.absolutePath }.trimEnd('/')
            if (dirCanonical == rootCanonical || !dirCanonical.startsWith("$rootCanonical/")) continue
            val remaining = runCatching { dir.listFiles() }.getOrNull()
            if (remaining != null && remaining.isEmpty()) {
                if (runCatching { dir.delete() }.getOrDefault(false)) {
                    pruned.add(dir.absolutePath)
                }
            }
        }
        return pruned
    }
}
