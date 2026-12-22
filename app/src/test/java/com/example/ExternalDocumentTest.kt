package com.example

import android.content.Context
import android.graphics.Bitmap
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.FolioDatabase
import com.example.data.local.FolioRepository
import com.example.data.local.FoliumFolderManager
import com.example.data.local.PreferencesRepository
import com.example.data.model.BookEntity
import com.example.data.model.DocumentFormat
import com.example.data.model.LibrarySection
import com.example.reader.ExternalDocumentBridge
import com.example.reader.ExternalPreviewDoc
import com.example.ui.library.MangaSeriesGrouper
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExternalDocumentTest {

    private lateinit var context: Context
    private lateinit var database: FolioDatabase
    private lateinit var prefs: PreferencesRepository
    private lateinit var repository: FolioRepository
    private lateinit var folderManager: FoliumFolderManager
    private lateinit var externalDownloadsDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, FolioDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = PreferencesRepository(context)
        repository = FolioRepository(context, database.folioDao(), prefs)
        folderManager = FoliumFolderManager(context)
        externalDownloadsDir = File(context.cacheDir, "fake_downloads_${System.nanoTime()}").apply {
            mkdirs()
        }
    }

    @After
    fun tearDown() {
        database.close()
        externalDownloadsDir.deleteRecursively()
        val foliumRoot = folderManager.getAppFoliumFolder()
        File(foliumRoot, "Manga/VagabondTest").deleteRecursively()
        File(foliumRoot, "Manga/NewMangaTest.cbz").delete()
        File(foliumRoot, "Manga/NewMangaTest_2.cbz").delete()
        File(foliumRoot, "Libros/MyRenamedBook.pdf").delete()
        File(foliumRoot, "Libros/EmptyFolderOnly").deleteRecursively()
    }

    private fun createTinyCbz(target: File) {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val imgBytes = ByteArrayOutputStream().use { out ->
            bmp.compress(Bitmap.CompressFormat.JPEG, 80, out)
            out.toByteArray()
        }
        bmp.recycle()
        ZipOutputStream(FileOutputStream(target)).use { zip ->
            zip.putNextEntry(ZipEntry("001.jpg"))
            zip.write(imgBytes)
            zip.closeEntry()
        }
    }

    @Test
    fun `sanitize and clean display base name remove illegal chars and extension`() {
        assertEquals(
            "Berserk Vol 01",
            ExternalDocumentBridge.cleanDisplayBaseName("Berserk Vol 01.CBZ", DocumentFormat.CBZ)
        )
        assertEquals(
            "etc passwd secret",
            ExternalDocumentBridge.sanitizeFileBaseName("../etc/passwd:secret*?")
        )
        assertEquals(
            "Documento",
            ExternalDocumentBridge.sanitizeFileBaseName("///...***")
        )
    }

    @Test
    fun `saveSingleFileToFolium copies only single file dedupes collisions and ignores siblings`() {
        val selectedFile = File(externalDownloadsDir, "raw_download.cbz").also(::createTinyCbz)
        val unwantedSibling = File(externalDownloadsDir, "do_not_import_me.cbz").also(::createTinyCbz)

        val first = folderManager.saveSingleFileToFolium(
            sourceFile = selectedFile,
            renamedBaseName = "NewMangaTest",
            format = DocumentFormat.CBZ,
            section = LibrarySection.MANGA,
            seriesFolderName = null,
            treeUriString = null
        )
        assertEquals("NewMangaTest.cbz", first.savedFile.name)
        assertTrue(first.savedFile.exists())

        val second = folderManager.saveSingleFileToFolium(
            sourceFile = selectedFile,
            renamedBaseName = "NewMangaTest",
            format = DocumentFormat.CBZ,
            section = LibrarySection.MANGA,
            seriesFolderName = null,
            treeUriString = null
        )
        assertEquals("NewMangaTest_2.cbz", second.savedFile.name)
        assertTrue(second.savedFile.exists())

        val mangaRoot = File(folderManager.getAppFoliumFolder(), "Manga")
        assertFalse(File(mangaRoot, unwantedSibling.name).exists())
        assertTrue(unwantedSibling.exists())
    }

    @Test
    fun `listMangaFolderNames lists only direct subfolders under Folium Manga`() {
        val root = folderManager.ensureFoliumWorkspaceCreated()
        File(root, "Manga/VagabondTest").mkdirs()
        File(root, "Libros/EmptyFolderOnly").mkdirs()

        val folders = folderManager.listMangaFolderNames(null)
        assertTrue(folders.contains("VagabondTest"))
        assertFalse(folders.contains("EmptyFolderOnly"))
    }

    @Test
    fun `saveExternalDocumentToFolium attaches renamed chapter to existing manga series and groups properly`() = runBlocking {
        // Existing manga entry in Room
        database.folioDao().insertBook(
            BookEntity(
                title = "VagabondTest — Cap 1",
                author = "Takehiko Inoue",
                format = DocumentFormat.CBZ.name,
                librarySection = LibrarySection.MANGA.id,
                localPath = File(folderManager.getAppFoliumFolder(), "Manga/VagabondTest/cap1.cbz").absolutePath,
                totalUnits = 10
            )
        )

        val targets = repository.getExistingMangaSeriesTargets()
        assertTrue(targets.any { it.displayName == "VagabondTest" && it.chapterCount == 1 })

        val tempCbz = File(externalDownloadsDir, "download_999.cbz").also(::createTinyCbz)
        val previewDoc = ExternalPreviewDoc(
            token = "tok_test_1",
            tempFile = tempCbz,
            displayName = "download_999.cbz",
            format = DocumentFormat.CBZ
        )

        val savedResult = repository.saveExternalDocumentToFolium(
            previewDoc = previewDoc,
            renamedBaseName = "Cap 2",
            targetSection = LibrarySection.MANGA,
            attachToSeriesName = "VagabondTest"
        )
        assertTrue(savedResult.isSuccess)
        val savedBook = savedResult.getOrThrow()

        assertEquals(LibrarySection.MANGA, savedBook.section)
        assertEquals("VagabondTest — Cap 2", savedBook.title)

        val parsed = MangaSeriesGrouper.parseMangaTitle(savedBook.title)
        assertEquals("VagabondTest", parsed.seriesTitle)

        val expectedFile = File(folderManager.getAppFoliumFolder(), "Manga/VagabondTest/Cap 2.cbz")
        assertTrue(expectedFile.exists())

        // Also verify sibling files in source folder are never added to Room
        assertEquals(2, database.folioDao().getAllBooks().size)
    }
}
