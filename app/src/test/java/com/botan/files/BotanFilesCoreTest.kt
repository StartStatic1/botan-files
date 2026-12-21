package com.botan.files

import com.botan.files.engine.FileRepository
import com.botan.files.engine.InstantDeleteEngine
import com.botan.files.engine.MediaStoreSync
import com.botan.files.model.SortOption
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class BotanFilesCoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun test1_instantDelete100Files_createsManifestAndListsInTrash() = runTest {
        val storageRoot = tempFolder.newFolder("storage1")
        val screenshots = File(storageRoot, "Pictures/Screenshots").apply { mkdirs() }
        val files = (1..100).map { idx ->
            File(screenshots, "shot_$idx.png").apply { writeText("img-data-$idx") }
        }

        val engine = InstantDeleteEngine(storageRoot)
        val result = engine.moveToTrash(files, sourceLabel = "Screenshots")

        assertNotNull(result.batchId)
        assertEquals(100, result.movedPaths.size)
        assertTrue(result.failedPaths.isEmpty())
        assertTrue(screenshots.listFiles().orEmpty().isEmpty())

        val batchDir = File(engine.trashRoot, result.batchId!!)
        assertTrue(File(batchDir, InstantDeleteEngine.MANIFEST_NAME).exists())

        val batches = engine.listTrashBatches()
        assertEquals(1, batches.size)
        assertEquals(100, batches.first().itemCount)
        assertEquals("Screenshots", batches.first().sourceLabel)
        assertFalse(batches.first().isLegacy)
        assertNotNull(batches.first().previewImagePath)
    }

    @Test
    fun test2_deleteEntireFolder_movesAndRestoresPerfectly() = runTest {
        val storageRoot = tempFolder.newFolder("storage2")
        val screenshots = File(storageRoot, "Pictures/Screenshots").apply { mkdirs() }
        File(screenshots, "a.jpg").writeText("photo-a")
        val sub = File(screenshots, "sub").apply { mkdirs() }
        File(sub, "b.jpg").writeText("photo-b")

        val engine = InstantDeleteEngine(storageRoot)
        val del = engine.moveToTrash(listOf(screenshots))

        assertNotNull(del.batchId)
        assertFalse(screenshots.exists())

        val batches = engine.listTrashBatches()
        assertEquals(1, batches.size)
        assertEquals(1, batches.first().itemCount)
        assertTrue(batches.first().items.first().isDirectory)

        val restored = engine.restoreBatch(del.batchId!!)
        assertEquals(1, restored.restoredPaths.size)
        assertEquals(0, restored.failedCount)
        assertTrue(File(screenshots, "a.jpg").exists())
        assertTrue(File(sub, "b.jpg").exists())
        assertTrue(engine.listTrashBatches().isEmpty())
    }

    @Test
    fun test3_undoBatch_restoresAllOriginalPathsAndCleansTrash() = runTest {
        val storageRoot = tempFolder.newFolder("storage3")
        val download = File(storageRoot, "Download").apply { mkdirs() }
        val files = (1..25).map { idx ->
            File(download, "doc_$idx.pdf").apply { writeText("pdf-$idx") }
        }

        val engine = InstantDeleteEngine(storageRoot)
        val del = engine.moveToTrash(files)
        assertNotNull(del.batchId)
        assertEquals(0, download.listFiles()?.size ?: 0)

        val restore = engine.restoreBatch(del.batchId!!)
        assertEquals(25, restore.restoredPaths.size)
        assertEquals(0, restore.failedCount)
        assertEquals(25, download.listFiles()?.size ?: 0)
        assertTrue(engine.listTrashBatches().isEmpty())
    }

    @Test
    fun test4_directDelete_removesPermanentlyWithNoLeftovers() = runTest {
        val storageRoot = tempFolder.newFolder("storage4")
        val dir = File(storageRoot, "Temp").apply { mkdirs() }
        val files = (1..15).map { idx ->
            File(dir, "tmp_$idx.bin").apply { writeText("payload-$idx") }
        }

        val engine = InstantDeleteEngine(storageRoot)
        val result = engine.deleteDirect(files)

        assertEquals(15, result.deletedPaths.size)
        assertTrue(result.failedPaths.isEmpty())
        assertEquals(0, dir.listFiles()?.size ?: 0)
        assertTrue(engine.listTrashBatches().isEmpty())
        var remainingPurges = engine.trashRoot.listFiles()?.filter { it.name.startsWith(".purge-") }.orEmpty()
        engine.awaitPurgesIdle()
        remainingPurges = engine.trashRoot.listFiles()?.filter { it.name.startsWith(".purge-") }.orEmpty()
        assertTrue(remainingPurges.isEmpty())
    }

    @Test
    fun test5_legacyTrashWithoutManifestAndLooseFile_listsAndRestoresSafely() = runTest {
        val storageRoot = tempFolder.newFolder("storage5")
        val engine = InstantDeleteEngine(storageRoot)
        val trash = engine.trashRoot.apply { mkdirs() }

        // Legacy lote-* folder without .manifest.json
        val legacyBatch = File(trash, "lote-1700000000000").apply { mkdirs() }
        File(legacyBatch, "Screenshot_01.png").writeText("old-shot-1")
        File(legacyBatch, "Screenshot_02.png").writeText("old-shot-2")

        // Loose file directly inside .botan-trash
        File(trash, "loose_note.txt").writeText("hello")

        val batches = engine.listTrashBatches()
        assertEquals(2, batches.size)
        assertTrue(batches.all { it.isLegacy })

        val legacyDirBatch = batches.first { it.id == "lote-1700000000000" }
        assertEquals(2, legacyDirBatch.itemCount)
        assertNotNull(legacyDirBatch.previewImagePath)

        val restoreRes = engine.restoreBatch(legacyDirBatch.id)
        assertEquals(2, restoreRes.restoredPaths.size)
        assertTrue(File(storageRoot, "Restaurados/Screenshot_01.png").exists())
        assertTrue(File(storageRoot, "Restaurados/Screenshot_02.png").exists())
    }

    @Test
    fun test6_inMemorySearchSortEmptyFolderAndTodayScan() = runTest {
        val storageRoot = tempFolder.newFolder("storage6")
        val emptyDir = File(storageRoot, "EmptyFolder").apply { mkdirs() }
        val emptyItems = FileRepository.listFolder(emptyDir, showHidden = false, sortOption = SortOption.NAME_ASC)
        assertTrue(emptyItems.isEmpty())

        val dl = File(storageRoot, "Download").apply { mkdirs() }
        File(dl, "SubFolder").mkdirs()
        File(dl, "zebra.txt").writeText("12345")
        File(dl, "alpha.jpg").writeText("1234567890")
        File(dl, ".hidden_file").writeText("secret")

        val listed = FileRepository.listFolder(dl, showHidden = false, sortOption = SortOption.NAME_ASC)
        assertEquals(3, listed.size)
        // Folder must always come first
        assertEquals("SubFolder", listed.first().name)

        // In-memory search
        val searched = FileRepository.filterAndSort(listed, "alp", SortOption.NAME_ASC)
        assertEquals(1, searched.size)
        assertEquals("alpha.jpg", searched.first().name)

        // Sort by size desc (folder still first, then largest file)
        val bySize = FileRepository.filterAndSort(listed, "", SortOption.SIZE_DESC)
        assertEquals("SubFolder", bySize[0].name)
        assertEquals("alpha.jpg", bySize[1].name)
        assertEquals("zebra.txt", bySize[2].name)

        // Today by origin scan completes cleanly with bounded timeout
        val groups = FileRepository.scanTodayByOrigin(storageRoot, timeoutMs = 4000L)
        assertEquals(1, groups.size)
        assertEquals("Downloads", groups.first().label)
        assertEquals(2, groups.first().files.size)
    }

    @Test
    fun test7_emptyTrashReturnsInstantlyAndListingSeesEmptyTrashWithoutWaitingPurge() = runTest {
        val storageRoot = tempFolder.newFolder("storage7")
        val shots = File(storageRoot, "DCIM/Screenshots").apply { mkdirs() }
        repeat(2300) { i -> File(shots, "Screenshot_$i.png").writeText("data-$i") }

        val engine = InstantDeleteEngine(storageRoot)
        val del = engine.moveToTrash(listOf(shots), sourceLabel = "Screenshots")
        assertNotNull(del.batchId)
        assertFalse(shots.exists())
        val listed = engine.listTrashBatches()
        assertEquals(1, listed.size)
        assertEquals(1, listed.first().itemCount)
        assertTrue(listed.first().items.first().isDirectory)

        val t0 = System.nanoTime()
        val renamed = engine.emptyTrash()
        val elapsedMs = (System.nanoTime() - t0) / 1_000_000
        assertEquals(1, renamed)
        assertTrue(engine.listTrashBatches().isEmpty())
        assertTrue("emptyTrash took " + elapsedMs + "ms", elapsedMs < 2000)

        engine.awaitPurgesIdle()
        val leftovers = engine.trashRoot.listFiles()?.filter { it.name != ".nomedia" }.orEmpty()
        assertTrue(leftovers.isEmpty())
    }

    @Test
    fun test8_purgeSingleBatchIsInstantAndRestoreStillWorksForOtherBatches() = runTest {
        val storageRoot = tempFolder.newFolder("storage8")
        val a = File(storageRoot, "a.txt").apply { writeText("a") }
        val b = File(storageRoot, "b.txt").apply { writeText("b") }
        val engine = InstantDeleteEngine(storageRoot)
        val da = engine.moveToTrash(listOf(a))
        val db = engine.moveToTrash(listOf(b))
        assertEquals(2, engine.listTrashBatches().size)

        assertTrue(engine.permanentlyDeleteBatch(da.batchId!!))
        val remaining = engine.listTrashBatches()
        assertEquals(1, remaining.size)
        assertEquals(db.batchId, remaining.first().id)

        val restored = engine.restoreBatch(db.batchId!!)
        assertEquals(1, restored.restoredPaths.size)
        assertTrue(b.exists())
        assertTrue(engine.listTrashBatches().isEmpty())
        engine.awaitPurgesIdle()
    }

    @Test
    fun test9_directDeleteReturnsBeforePhysicalPurgeAndCleansUp() = runTest {
        val storageRoot = tempFolder.newFolder("storage9")
        val dir = File(storageRoot, "Big").apply { mkdirs() }
        repeat(500) { i -> File(dir, "f$i.bin").writeText("x") }
        val engine = InstantDeleteEngine(storageRoot)
        val res = engine.deleteDirect(listOf(dir))
        assertEquals(1, res.deletedPaths.size)
        assertFalse(dir.exists())
        assertTrue(engine.listTrashBatches().isEmpty())
        engine.awaitPurgesIdle()
        val leftovers = engine.trashRoot.listFiles()?.filter { it.name != ".nomedia" }.orEmpty()
        assertTrue(leftovers.isEmpty())
    }

    @Test
    fun test10_listingNonexistentFolderReturnsEmptyWithoutCrash() = runTest {
        val storageRoot = tempFolder.newFolder("storage10")
        val missing = File(storageRoot, "DCIM/Screenshots")
        assertFalse(missing.exists())
        val items = FileRepository.listFolder(missing, showHidden = false, sortOption = SortOption.NAME_ASC)
        assertTrue(items.isEmpty())
        val asFile = File(storageRoot, "plain.txt").apply { writeText("p") }
        assertTrue(FileRepository.listFolder(asFile, showHidden = false, sortOption = SortOption.DATE_DESC).isEmpty())
        assertTrue(FileRepository.filterAndSort(items, "abc", SortOption.SIZE_DESC).isEmpty())
    }

    @Test
    fun test11_mediaStoreLikeEscapeEscapesWildcards() {
        val bs = 92.toChar().toString()
        val input = "a" + bs + "b%c_d"
        val expected = "a" + bs + bs + "b" + bs + "%c" + bs + "_d"
        assertEquals(expected, MediaStoreSync.escapeLike(input))
    }
}
