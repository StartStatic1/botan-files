package com.botan.files

import com.botan.files.engine.CategoryFolderGroup
import com.botan.files.engine.ViewPrefsLogic
import com.botan.files.engine.sortCategoryFolders
import com.botan.files.model.CategoryFilter
import com.botan.files.model.SortOption
import com.botan.files.model.ViewMode
import com.botan.files.util.Formatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.util.Locale

class BotanFilesV111Test {

    @Test
    fun viewPrefs_areStoredPerLocationAndDoNotLeak() {
        var map = emptyMap<String, String>()
        val imgFolders = ViewPrefsLogic.categoryFoldersKey(CategoryFilter.IMAGES)
        val vidFolders = ViewPrefsLogic.categoryFoldersKey(CategoryFilter.VIDEOS)
        val imgAll = ViewPrefsLogic.categoryAllKey(CategoryFilter.IMAGES)
        val imgSub = ViewPrefsLogic.categorySubfolderKey(CategoryFilter.IMAGES, "/storage/emulated/0/DCIM/Camera")
        val download = ViewPrefsLogic.dirKey("/storage/emulated/0/Download")
        val dcim = ViewPrefsLogic.dirKey("/storage/emulated/0/DCIM")

        // Defaults: grid for images/videos categories, list elsewhere
        assertEquals(ViewMode.GRID, ViewPrefsLogic.get(map, imgFolders).viewMode)
        assertEquals(ViewMode.GRID, ViewPrefsLogic.get(map, vidFolders).viewMode)
        assertEquals(ViewMode.LIST, ViewPrefsLogic.get(map, download).viewMode)
        assertEquals(ViewMode.LIST, ViewPrefsLogic.get(map, ViewPrefsLogic.categoryFoldersKey(CategoryFilter.AUDIO)).viewMode)

        map = ViewPrefsLogic.put(map, imgFolders, com.botan.files.engine.ViewPref(ViewMode.LIST, SortOption.NAME_DESC))
        assertEquals(ViewMode.LIST, ViewPrefsLogic.get(map, imgFolders).viewMode)
        assertEquals(SortOption.NAME_DESC, ViewPrefsLogic.get(map, imgFolders).sortOption)
        // Videos and other locations keep their own defaults
        assertEquals(ViewMode.GRID, ViewPrefsLogic.get(map, vidFolders).viewMode)
        assertEquals(SortOption.NAME_ASC, ViewPrefsLogic.get(map, vidFolders).sortOption)
        assertEquals(SortOption.NAME_ASC, ViewPrefsLogic.get(map, imgAll).sortOption)
        assertEquals(SortOption.NAME_ASC, ViewPrefsLogic.get(map, imgSub).sortOption)

        map = ViewPrefsLogic.put(map, download, com.botan.files.engine.ViewPref(ViewMode.GRID, SortOption.DATE_DESC))
        assertEquals(SortOption.DATE_DESC, ViewPrefsLogic.get(map, download).sortOption)
        assertEquals(SortOption.NAME_ASC, ViewPrefsLogic.get(map, dcim).sortOption)
        assertEquals(ViewMode.LIST, ViewPrefsLogic.get(map, dcim).viewMode)
        // Images folders unchanged by Download change
        assertEquals(SortOption.NAME_DESC, ViewPrefsLogic.get(map, imgFolders).sortOption)

        // location key resolution
        assertEquals(imgFolders, ViewPrefsLogic.locationKey(CategoryFilter.IMAGES, true, null, "/x"))
        assertEquals(imgAll, ViewPrefsLogic.locationKey(CategoryFilter.IMAGES, false, null, "/x"))
        assertEquals(imgSub, ViewPrefsLogic.locationKey(CategoryFilter.IMAGES, true, "/storage/emulated/0/DCIM/Camera", "/x"))
        assertEquals(download, ViewPrefsLogic.locationKey(null, true, null, "/storage/emulated/0/Download"))
        assertNotEquals(imgFolders, imgAll)
    }

    private fun g(name: String, count: Int, bytes: Long, latest: Long) = CategoryFolderGroup(
        folderPath = "/s/$name", name = name, relativePath = name, count = count, totalBytes = bytes,
        formattedSize = "", latestModified = latest, cover = null, showRelativePath = false
    )

    @Test
    fun sortCategoryFolders_byNameDateSizeCount() {
        val groups = listOf(
            g("zeta", 2, 900, 10),
            g("Alpha", 9, 100, 30),
            g("meio", 5, 500, 20)
        )
        assertEquals(listOf("Alpha", "meio", "zeta"), sortCategoryFolders(groups, SortOption.NAME_ASC).map { it.name })
        assertEquals(listOf("zeta", "meio", "Alpha"), sortCategoryFolders(groups, SortOption.NAME_DESC).map { it.name })
        assertEquals(listOf("Alpha", "meio", "zeta"), sortCategoryFolders(groups, SortOption.DATE_DESC).map { it.name })
        assertEquals(listOf("zeta", "meio", "Alpha"), sortCategoryFolders(groups, SortOption.DATE_ASC).map { it.name })
        assertEquals(listOf("zeta", "meio", "Alpha"), sortCategoryFolders(groups, SortOption.SIZE_DESC).map { it.name })
        assertEquals(listOf("Alpha", "meio", "zeta"), sortCategoryFolders(groups, SortOption.SIZE_ASC).map { it.name })
        assertEquals(listOf("Alpha", "meio", "zeta"), sortCategoryFolders(groups, SortOption.COUNT_DESC).map { it.name })
        assertEquals(listOf("zeta", "meio", "Alpha"), sortCategoryFolders(groups, SortOption.COUNT_ASC).map { it.name })
    }

    @Test
    fun percent_formatsWithOneDecimalPtBr() {
        Locale.setDefault(Locale.US) // must still use pt-BR comma
        assertEquals("94,6%", Formatters.formatPercent(0.9462f))
        assertEquals("95,0%", Formatters.formatPercent(0.95f))
        assertEquals("0,0%", Formatters.formatPercent(0f))
    }
}
