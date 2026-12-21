package com.botan.files.engine

import android.content.Context
import com.botan.files.model.CategoryFilter
import com.botan.files.model.SortOption
import com.botan.files.model.ViewMode

data class ViewPref(
    val viewMode: ViewMode,
    val sortOption: SortOption
)

/**
 * Per-location view preferences (grid/list + sort). Pure logic, testable without Android.
 * Keys:
 *  - "cat:<CATEGORY>:folders"            category screen in Pastas view
 *  - "cat:<CATEGORY>:all"                category screen in Todos view
 *  - "cat:<CATEGORY>:folder:<folderPath>" subfolder inside a category
 *  - "dir:<dirPath>"                     normal folder in storage
 */
object ViewPrefsLogic {
    fun categoryFoldersKey(category: CategoryFilter) = "cat:${category.name}:folders"
    fun categoryAllKey(category: CategoryFilter) = "cat:${category.name}:all"
    fun categorySubfolderKey(category: CategoryFilter, folderPath: String) = "cat:${category.name}:folder:$folderPath"
    fun dirKey(dirPath: String) = "dir:$dirPath"

    fun locationKey(
        activeCategory: CategoryFilter?,
        categoryFoldersMode: Boolean,
        categorySubfolderPath: String?,
        currentDirPath: String
    ): String {
        if (activeCategory == null) return dirKey(currentDirPath)
        if (categorySubfolderPath != null) return categorySubfolderKey(activeCategory, categorySubfolderPath)
        val grouped = activeCategory != CategoryFilter.DOWNLOADS && categoryFoldersMode
        return if (grouped) categoryFoldersKey(activeCategory) else categoryAllKey(activeCategory)
    }

    /** Default when the location was never customized. */
    fun defaultFor(key: String): ViewPref {
        val visual = key.startsWith("cat:IMAGES:") || key.startsWith("cat:VIDEOS:")
        return ViewPref(
            viewMode = if (visual) ViewMode.GRID else ViewMode.LIST,
            sortOption = SortOption.NAME_ASC
        )
    }

    fun encode(pref: ViewPref): String = (if (pref.viewMode == ViewMode.GRID) "G" else "L") + "|" + pref.sortOption.name

    fun decode(raw: String?): ViewPref? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split('|')
        if (parts.size != 2) return null
        val mode = when (parts[0]) {
            "G" -> ViewMode.GRID
            "L" -> ViewMode.LIST
            else -> return null
        }
        val sort = runCatching { SortOption.valueOf(parts[1]) }.getOrNull() ?: SortOption.NAME_ASC
        return ViewPref(mode, sort)
    }

    fun get(map: Map<String, String>, key: String): ViewPref = decode(map[key]) ?: defaultFor(key)

    /** Returns a NEW map with only [key] changed. */
    fun put(map: Map<String, String>, key: String, pref: ViewPref): Map<String, String> =
        HashMap(map).apply { put(key, encode(pref)) }
}

class ViewPrefsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("botan_view_prefs", Context.MODE_PRIVATE)

    private fun all(): Map<String, String> =
        prefs.all.mapNotNull { (k, v) -> (v as? String)?.let { k to it } }.toMap()

    fun get(key: String): ViewPref = ViewPrefsLogic.get(all(), key)

    fun save(key: String, pref: ViewPref) {
        prefs.edit().putString(key, ViewPrefsLogic.encode(pref)).apply()
    }
}
