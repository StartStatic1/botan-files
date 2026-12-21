package com.botan.files

import com.botan.files.engine.CategoryGrouping
import com.botan.files.engine.PinnedFoldersLogic
import com.botan.files.model.FileCategory
import com.botan.files.model.FileItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BotanFilesV110Test {

    private fun item(path: String, size: Long, modified: Long): FileItem {
        val name = path.substringAfterLast('/')
        return FileItem(
            path = path,
            name = name,
            isDirectory = false,
            sizeBytes = size,
            lastModified = modified,
            extension = name.substringAfterLast('.', ""),
            category = FileCategory.IMAGE,
            formattedSize = "",
            formattedDate = "",
            subtitle = ""
        )
    }

    @Test
    fun groupByFolder_groupsCountsSizesCoverAndOrder() {
        val root = "/storage/emulated/0"
        val items = listOf(
            item("$root/DCIM/Camera/a.jpg", 100, 10),
            item("$root/DCIM/Camera/b.jpg", 200, 50),
            item("$root/DCIM/Camera/c.jpg", 300, 20),
            item("$root/Pictures/WhatsApp/w1.jpg", 10, 5),
            item("$root/Pictures/WhatsApp/w2.jpg", 15, 6),
            item("$root/Download/d.png", 7, 99),
            item("$root/Android/media/x/WhatsApp/w3.jpg", 1, 1)
        )
        val groups = CategoryGrouping.groupByFolder(items, root)
        assertEquals(4, groups.size)
        // Most items first
        assertEquals("Camera", groups[0].name)
        assertEquals(3, groups[0].count)
        assertEquals(600L, groups[0].totalBytes)
        assertEquals("b.jpg", groups[0].cover?.name)
        assertEquals("WhatsApp", groups[1].name)
        assertEquals(2, groups[1].count)
        assertEquals(25L, groups[1].totalBytes)
        // Duplicate folder names show relative path
        assertTrue(groups.first { it.folderPath.endsWith("Pictures/WhatsApp") }.showRelativePath)
        assertTrue(groups.first { it.folderPath.endsWith("x/WhatsApp") }.showRelativePath)
        assertFalse(groups[0].showRelativePath)
        assertEquals("Interno/DCIM/Camera", groups[0].relativePath)

        val only = CategoryGrouping.filesInFolder(items, "$root/DCIM/Camera")
        assertEquals(3, only.size)
        assertTrue(CategoryGrouping.groupByFolder(emptyList(), root).isEmpty())
    }

    @Test
    fun pinnedFolders_addRemoveTogglePersistEncoding() {
        var list = emptyList<String>()
        list = PinnedFoldersLogic.add(list, "/storage/emulated/0/Minha Pasta")
        list = PinnedFoldersLogic.add(list, "/storage/emulated/0/Download/")
        // newest first
        assertEquals("/storage/emulated/0/Download", list[0])
        assertEquals(2, list.size)
        // adding again does not duplicate, moves to front
        list = PinnedFoldersLogic.add(list, "/storage/emulated/0/Minha Pasta")
        assertEquals(2, list.size)
        assertEquals("/storage/emulated/0/Minha Pasta", list[0])
        assertTrue(PinnedFoldersLogic.contains(list, "/storage/emulated/0/Download"))

        val (afterToggle, pinned) = PinnedFoldersLogic.toggle(list, "/storage/emulated/0/Download")
        assertFalse(pinned)
        assertEquals(1, afterToggle.size)
        val (again, pinned2) = PinnedFoldersLogic.toggle(afterToggle, "/storage/emulated/0/Download")
        assertTrue(pinned2)
        assertEquals(2, again.size)

        val removed = PinnedFoldersLogic.remove(again, "/storage/emulated/0/Minha Pasta")
        assertEquals(listOf("/storage/emulated/0/Download"), removed)

        val decoded = PinnedFoldersLogic.decode(PinnedFoldersLogic.encode(again))
        assertEquals(again, decoded)
        assertTrue(PinnedFoldersLogic.decode(null).isEmpty())
    }
}
