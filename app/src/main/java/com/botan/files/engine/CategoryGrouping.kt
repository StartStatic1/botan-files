package com.botan.files.engine

import com.botan.files.model.FileItem
import com.botan.files.model.SortOption
import com.botan.files.util.Formatters
import java.io.File

/** A folder that contains files of a given category (e.g. "WhatsApp Images" inside Imagens). */
data class CategoryFolderGroup(
    val folderPath: String,
    val name: String,
    val relativePath: String,
    val count: Int,
    val totalBytes: Long,
    val formattedSize: String,
    val latestModified: Long,
    val cover: FileItem?,
    val showRelativePath: Boolean
) {
    val subtitle: String
        get() = (if (count == 1) "1 item" else "$count itens") + " · " + formattedSize
}

object CategoryGrouping {

    /**
     * Groups category files by their parent directory.
     * Order: most items first, then most recently modified, then name.
     * Cover: most recent file in the folder (used as thumbnail for images/videos).
     */
    fun groupByFolder(items: List<FileItem>, storageRootPath: String): List<CategoryFolderGroup> {
        if (items.isEmpty()) return emptyList()
        val root = storageRootPath.trimEnd('/')
        val byFolder = LinkedHashMap<String, MutableList<FileItem>>()
        for (item in items) {
            if (item.isDirectory) continue
            val parent = File(item.path).parent ?: continue
            byFolder.getOrPut(parent) { mutableListOf() }.add(item)
        }
        val nameCounts = HashMap<String, Int>()
        for (folder in byFolder.keys) {
            val n = File(folder).name.ifBlank { "Interno" }
            nameCounts[n] = (nameCounts[n] ?: 0) + 1
        }
        val groups = byFolder.map { (folder, list) ->
            val cover = list.maxByOrNull { it.lastModified }
            val total = list.sumOf { it.sizeBytes.coerceAtLeast(0L) }
            val name = File(folder).name.ifBlank { "Interno" }
            val relative = when {
                folder == root -> "Interno"
                folder.startsWith("$root/") -> "Interno/" + folder.removePrefix("$root/")
                else -> folder
            }
            CategoryFolderGroup(
                folderPath = folder,
                name = name,
                relativePath = relative,
                count = list.size,
                totalBytes = total,
                formattedSize = Formatters.formatSize(total),
                latestModified = cover?.lastModified ?: 0L,
                cover = cover,
                showRelativePath = (nameCounts[name] ?: 0) > 1
            )
        }
        return groups.sortedWith(
            compareByDescending<CategoryFolderGroup> { it.count }
                .thenByDescending { it.latestModified }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        )
    }

    fun filesInFolder(items: List<FileItem>, folderPath: String): List<FileItem> =
        items.filter { !it.isDirectory && File(it.path).parent == folderPath }
}

/** Sorts category subfolders according to the chosen sort option. */
fun sortCategoryFolders(
    groups: List<CategoryFolderGroup>,
    sortOption: SortOption
): List<CategoryFolderGroup> {
    if (groups.size <= 1) return groups
    val byName = compareBy<CategoryFolderGroup, String>(String.CASE_INSENSITIVE_ORDER) { it.name }
    return when (sortOption) {
        SortOption.NAME_ASC -> groups.sortedWith(byName)
        SortOption.NAME_DESC -> groups.sortedWith(compareByDescending(String.CASE_INSENSITIVE_ORDER) { it.name })
        SortOption.DATE_DESC -> groups.sortedWith(compareByDescending<CategoryFolderGroup> { it.latestModified }.then(byName))
        SortOption.DATE_ASC -> groups.sortedWith(compareBy<CategoryFolderGroup> { it.latestModified }.then(byName))
        SortOption.SIZE_DESC -> groups.sortedWith(compareByDescending<CategoryFolderGroup> { it.totalBytes }.then(byName))
        SortOption.SIZE_ASC -> groups.sortedWith(compareBy<CategoryFolderGroup> { it.totalBytes }.then(byName))
        SortOption.COUNT_DESC -> groups.sortedWith(compareByDescending<CategoryFolderGroup> { it.count }.then(byName))
        SortOption.COUNT_ASC -> groups.sortedWith(compareBy<CategoryFolderGroup> { it.count }.then(byName))
    }
}
