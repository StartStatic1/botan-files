package com.botan.files

import com.botan.files.engine.CategoryFolderDeleter
import com.botan.files.engine.CategoryFolderGroup
import com.botan.files.engine.InstantDeleteEngine
import com.botan.files.engine.SettingsPrefsLogic
import com.botan.files.model.AppSettings
import com.botan.files.model.AppThemeMode
import com.botan.files.model.FileCategory
import com.botan.files.model.FileItem
import com.botan.files.model.ListStyle
import com.botan.files.model.TrashAutoClean
import com.botan.files.update.UpdateInfo
import com.botan.files.update.UpdateParser
import com.botan.files.util.Formatters
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

class BotanFilesV120Test {

    @get:Rule
    val tempFolder = TemporaryFolder()

    // --- 1. Remote Updater parser & version comparison ---

    @Test
    fun updateParser_parsesValidUpdateJson() {
        val json = """
            {
              "versionCode": 15,
              "versionName": "1.2.1",
              "apkUrl": "https://github.com/StartStatic1/botan-files/releases/download/v1.2.1/BotanFiles-v1.2.1.apk",
              "sha256": "abcdef0123456789",
              "releaseNotes": "Correções e melhorias"
            }
        """.trimIndent()

        val info = UpdateParser.parseUpdateJson(json)
        assertNotNull(info)
        assertEquals(15, info!!.versionCode)
        assertEquals("1.2.1", info.versionName)
        assertEquals("https://github.com/StartStatic1/botan-files/releases/download/v1.2.1/BotanFiles-v1.2.1.apk", info.apkUrl)
        assertEquals("abcdef0123456789", info.sha256)
        assertEquals("Correções e melhorias", info.releaseNotes)
    }

    @Test
    fun updateParser_rejectsInvalidOrIncompleteJson() {
        assertNull(UpdateParser.parseUpdateJson("not json"))
        assertNull(UpdateParser.parseUpdateJson("""{"versionCode": 15}"""))
        assertNull(UpdateParser.parseUpdateJson("""{"versionCode": 15, "versionName": "1.2.1"}"""))
    }

    @Test
    fun updateParser_parsesGithubReleaseFallback() {
        val json = """
            {
              "tag_name": "v1.3.0",
              "body": "Novidades da versão\\nversionCode: 16\\nsha256: 0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
              "assets": [
                { "name": "checksums.txt", "browser_download_url": "https://example.com/checksums.txt" },
                { "name": "BotanFiles-v1.3.0.apk", "browser_download_url": "https://example.com/BotanFiles-v1.3.0.apk" }
              ]
            }
        """.trimIndent()

        val info = UpdateParser.parseGithubReleaseJson(json)
        assertNotNull(info)
        assertEquals(16, info!!.versionCode)
        assertEquals("1.3.0", info.versionName)
        assertEquals("https://example.com/BotanFiles-v1.3.0.apk", info.apkUrl)
        assertEquals("0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef", info.sha256)
    }

    @Test
    fun updateParser_comparesVersionCodeAndSemver() {
        val newer = UpdateInfo(15, "1.2.1", "https://x/a.apk", null, "")
        val same = UpdateInfo(14, "1.2.0", "https://x/a.apk", null, "")
        val older = UpdateInfo(13, "1.1.1", "https://x/a.apk", null, "")
        val semverOnlyNewer = UpdateInfo(0, "1.10.0", "https://x/a.apk", null, "")
        val semverOnlySame = UpdateInfo(0, "1.2.0", "https://x/a.apk", null, "")

        assertTrue(UpdateParser.isUpdateAvailable(newer, 14, "1.2.0"))
        assertFalse(UpdateParser.isUpdateAvailable(same, 14, "1.2.0"))
        assertFalse(UpdateParser.isUpdateAvailable(older, 14, "1.2.0"))
        assertTrue(UpdateParser.isUpdateAvailable(semverOnlyNewer, 14, "1.2.0"))
        assertFalse(UpdateParser.isUpdateAvailable(semverOnlySame, 14, "1.2.0"))
    }

    // --- 2. Settings Preferences ---

    @Test
    fun settingsPrefs_roundTripAndDefaults() {
        val defaults = SettingsPrefsLogic.fromMap(emptyMap())
        assertEquals(AppThemeMode.DARK, defaults.themeMode)
        assertEquals(ListStyle.MODERN, defaults.listStyle)
        assertFalse(defaults.showHidden)
        assertFalse(defaults.confirmBeforeTrash)
        assertEquals(TrashAutoClean.OFF, defaults.trashAutoClean)
        assertTrue(defaults.autoCheckUpdates)

        val custom = AppSettings(
            instantDelete = false,
            directDelete = true,
            showHidden = true,
            themeMode = AppThemeMode.LIGHT,
            listStyle = ListStyle.CLASSIC_PC,
            confirmBeforeTrash = true,
            trashAutoClean = TrashAutoClean.DAYS_30,
            autoCheckUpdates = false
        )
        val restored = SettingsPrefsLogic.fromMap(SettingsPrefsLogic.toMap(custom))
        assertEquals(custom, restored)

        // Legacy compatibility: instant_delete=false implies confirmBeforeTrash=true
        val legacy = SettingsPrefsLogic.fromMap(mapOf(SettingsPrefsLogic.KEY_INSTANT_DELETE to false))
        assertTrue(legacy.confirmBeforeTrash)
        assertFalse(legacy.instantDelete)
    }

    // --- 3. Category Folder Batch Deletion & Empty Dir Pruning ---

    private fun fakeFile(path: String, size: Long) = FileItem(
        path = path,
        name = File(path).name,
        isDirectory = false,
        sizeBytes = size,
        lastModified = 1000L,
        extension = "jpg",
        category = FileCategory.IMAGE,
        formattedSize = Formatters.formatSize(size),
        formattedDate = "Hoje",
        subtitle = ""
    )

    @Test
    fun categoryFolderDeleter_collectsFilesAndSummarizesSelection() {
        val f1 = fakeFile("/root/DCIM/Camera/a.jpg", 1000L)
        val f2 = fakeFile("/root/DCIM/Camera/b.jpg", 2000L)
        val f3 = fakeFile("/root/Pictures/WhatsApp/c.jpg", 5000L)
        val f4 = fakeFile("/root/Pictures/Other/d.jpg", 9000L)

        val selected = setOf("/root/DCIM/Camera", "/root/Pictures/WhatsApp")
        val collected = CategoryFolderDeleter.collectFilesForFolders(listOf(f1, f2, f3, f4), selected)
        assertEquals(listOf(f1, f2, f3), collected)

        val groups = listOf(
            CategoryFolderGroup("/root/DCIM/Camera", "Camera", "Interno/DCIM/Camera", 2, 3000L, "2,9 KB", 1000L, f1, false),
            CategoryFolderGroup("/root/Pictures/WhatsApp", "WhatsApp", "Interno/Pictures/WhatsApp", 1, 5000L, "4,9 KB", 1000L, f3, false),
            CategoryFolderGroup("/root/Pictures/Other", "Other", "Interno/Pictures/Other", 1, 9000L, "8,8 KB", 1000L, f4, false)
        )
        val summary = CategoryFolderDeleter.summarizeSelection(groups, selected)
        assertEquals(2, summary.folderCount)
        assertEquals(3, summary.fileCount)
        assertEquals(8000L, summary.totalBytes)
    }

    @Test
    fun categoryFolderDeleter_prunesOnlyEmptySubdirectories() {
        val root = tempFolder.newFolder("storage")
        val emptyDir = File(root, "Pictures/EmptyAlbum").apply { mkdirs() }
        val nonEmptyDir = File(root, "Pictures/MixedAlbum").apply { mkdirs() }
        File(nonEmptyDir, "notes.txt").writeText("keep me")

        val pruned = CategoryFolderDeleter.pruneEmptyDirectories(
            folderPaths = setOf(emptyDir.absolutePath, nonEmptyDir.absolutePath, root.absolutePath),
            storageRoot = root
        )

        assertEquals(listOf(emptyDir.absolutePath), pruned)
        assertFalse(emptyDir.exists())
        assertTrue(nonEmptyDir.exists())
        assertTrue(root.exists())
    }

    // --- 4. Trash Auto-Clean ---

    @Test
    fun instantDeleteEngine_purgesExpiredTrashBatches() = runTest {
        val root = tempFolder.newFolder("storage_trash")
        val engine = InstantDeleteEngine(root)
        val f1 = File(root, "old.txt").apply { writeText("old") }
        val f2 = File(root, "recent.txt").apply { writeText("recent") }

        val res1 = engine.moveToTrash(listOf(f1), sourceLabel = "Test")
        val res2 = engine.moveToTrash(listOf(f2), sourceLabel = "Test")
        assertNotNull(res1.batchId)
        assertNotNull(res2.batchId)

        // Backdate batch 1's manifest createdAt by 10 days
        val trashRoot = File(root, InstantDeleteEngine.TRASH_DIR_NAME)
        val batch1Dir = File(trashRoot, res1.batchId!!)
        val manifest1 = File(batch1Dir, InstantDeleteEngine.MANIFEST_NAME)
        val tenDaysAgo = System.currentTimeMillis() - 10L * 24L * 60L * 60L * 1000L
        manifest1.writeText(
            manifest1.readText().replace(Regex(""""createdAt"\s*:\s*\d+"""), """"createdAt": $tenDaysAgo""")
        )

        val purged = engine.purgeExpiredTrash(maxAgeDays = 7)
        engine.awaitPurgesIdle()
        assertEquals(1, purged)

        val remaining = engine.listTrashBatches()
        assertEquals(1, remaining.size)
        assertEquals(res2.batchId, remaining.first().id)
    }

    // --- 5. Classic PC Formatters ---

    @Test
    fun formatters_classicDateAndItemCount() {
        assertEquals("0 itens", Formatters.formatItemCount(0))
        assertEquals("1 item", Formatters.formatItemCount(1))
        assertEquals("24 itens", Formatters.formatItemCount(24))

        val millis = LocalDate.of(2026, 12, 21)
            .atTime(12, 0)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        val formatted = Formatters.formatClassicDate(millis)
        assertTrue("Expected pt-BR classic date, got: $formatted", formatted.contains("21") && formatted.contains("2026") && formatted.lowercase().contains("dez"))
    }
}
