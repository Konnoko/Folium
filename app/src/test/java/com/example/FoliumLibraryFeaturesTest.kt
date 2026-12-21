package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.FoliumFolderManager
import com.example.data.model.AppLanguage
import com.example.data.model.BookEntity
import com.example.data.model.DocumentFormat
import com.example.data.model.LibrarySection
import com.example.data.model.ReaderPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FoliumLibraryFeaturesTest {

    @Test
    fun `defaults show onboarding once and enable startup Folium scan`() {
        val prefs = ReaderPreferences()
        assertFalse(prefs.hasCompletedOnboarding)
        assertFalse(prefs.hasSeenSelectionAdjustGuide)
        assertTrue(prefs.autoScanFoliumFolder)
        assertTrue(prefs.showReaderOcrButton)
    }

    @Test
    fun `interactive guide documents Start and End selection controls in EN and ES`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val enFile = File(context.cacheDir, "test_guide_en.epub")
        val esFile = File(context.cacheDir, "test_guide_es.epub")
        try {
            com.example.reader.StarterDocumentsGenerator.createFoliumShowcaseEpub(enFile, AppLanguage.EN)
            com.example.reader.StarterDocumentsGenerator.createFoliumShowcaseEpub(esFile, AppLanguage.ES)

            val enCh1 = java.util.zip.ZipFile(enFile).use { zip ->
                zip.getInputStream(zip.getEntry("OEBPS/chapter1.xhtml")).bufferedReader().readText()
            }
            val esCh1 = java.util.zip.ZipFile(esFile).use { zip ->
                zip.getInputStream(zip.getEntry("OEBPS/chapter1.xhtml")).bufferedReader().readText()
            }

            assertTrue(enCh1.contains("How Start and End work"))
            assertTrue(enCh1.contains("AMOLED") || java.util.zip.ZipFile(enFile).use { zip ->
                zip.getInputStream(zip.getEntry("OEBPS/chapter3.xhtml")).bufferedReader().readText().contains("AMOLED")
            })
            assertTrue(esCh1.contains("Cómo funcionan Inicio y Fin"))
        } finally {
            enFile.delete()
            esFile.delete()
        }
    }

    @Test
    fun `app language auto-detects spanish and falls back to english`() {
        val original = Locale.getDefault()
        try {
            assertEquals(AppLanguage.EN, AppLanguage.fromId("fr"))
            assertEquals(AppLanguage.ES, AppLanguage.fromId("es"))
            assertEquals(AppLanguage.EN, AppLanguage.fromId("en"))

            Locale.setDefault(Locale.ENGLISH)
            assertEquals(AppLanguage.EN, AppLanguage.deviceDefault())

            Locale.setDefault(Locale.FRENCH)
            assertEquals(AppLanguage.EN, AppLanguage.deviceDefault())

            Locale.setDefault(Locale("es", "ES"))
            assertEquals(AppLanguage.ES, AppLanguage.deviceDefault())
        } finally {
            Locale.setDefault(original)
        }
    }

    @Test
    fun `library section supports moving any format between books and manga`() {
        val pdfInManga = BookEntity(
            title = "Akira Artbook",
            author = "Katsuhiro Otomo",
            format = DocumentFormat.PDF.name,
            librarySection = LibrarySection.MANGA.id,
            localPath = "/tmp/akira.pdf"
        )
        assertEquals(LibrarySection.MANGA, pdfInManga.section)

        val cbzInBooks = BookEntity(
            title = "Illustrated Anthology",
            author = "Various",
            format = DocumentFormat.CBZ.name,
            librarySection = LibrarySection.BOOKS.id,
            localPath = "/tmp/anthology.cbz"
        )
        assertEquals(LibrarySection.BOOKS, cbzInBooks.section)
        assertEquals(LibrarySection.BOOKS, LibrarySection.fromId("unknown"))
    }

    @Test
    fun `folium folder workspace creation backup and discovery infer correct sections`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = FoliumFolderManager(context)
        val root = manager.ensureFoliumWorkspaceCreated()

        assertTrue(root.exists() && root.isDirectory)
        assertEquals("Folium", root.name)
        assertTrue(File(root, "Libros").isDirectory)
        assertTrue(File(root, "Manga").isDirectory)
        assertTrue(File(root, "README_Folium.txt").isFile)

        val droppedPdf = File(File(root, "Libros"), "sample_novel.pdf").apply {
            writeText("%PDF-1.4\n")
        }
        val droppedMangaPdf = File(File(root, "Manga"), "sample_oneshot.pdf").apply {
            writeText("%PDF-1.4\n")
        }
        try {
            val discovered = manager.discoverFiles(null)
            val novel = discovered.firstOrNull { it.displayName == "sample_novel.pdf" }
            val mangaPdf = discovered.firstOrNull { it.displayName == "sample_oneshot.pdf" }

            assertEquals(LibrarySection.BOOKS, novel?.suggestedSection)
            assertEquals(LibrarySection.MANGA, mangaPdf?.suggestedSection)

            manager.writeLibraryBackup(emptyList(), emptyList(), null)
            val backupFile = File(root, "folium_biblioteca.json")
            assertTrue(backupFile.isFile)
            assertTrue(backupFile.readText().contains("\"app\": \"Folium\""))
        } finally {
            droppedPdf.delete()
            droppedMangaPdf.delete()
        }
    }

    @Test
    fun `deep subfolders with identical filenames are discovered without collision and folder path is preserved`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = FoliumFolderManager(context)
        val root = manager.ensureFoliumWorkspaceCreated()

        val deepMangaA = File(root, "Manga/Berserk/Arc 1/Vol 01/Cap 01.cbz").apply {
            parentFile?.mkdirs()
            writeBytes(byteArrayOf(0x50, 0x4B, 0x03, 0x04))
        }
        val deepMangaB = File(root, "Manga/Naruto/Arc 1/Vol 01/Cap 01.cbz").apply {
            parentFile?.mkdirs()
            writeBytes(byteArrayOf(0x50, 0x4B, 0x03, 0x04))
        }
        val deepBook = File(root, "Libros/SciFi/Asimov/Foundation/Book1.epub").apply {
            parentFile?.mkdirs()
            writeBytes(byteArrayOf(0x50, 0x4B, 0x03, 0x04))
        }

        try {
            val discovered = manager.discoverFiles(null)
            val matches = discovered.filter { it.displayName == "Cap 01.cbz" }
            assertEquals(2, matches.size)
            assertTrue(matches.all { it.suggestedSection == LibrarySection.MANGA })
            assertTrue(matches[0].sourceKey != matches[1].sourceKey)

            val book = discovered.firstOrNull { it.displayName == "Book1.epub" }
            assertEquals(LibrarySection.BOOKS, book?.suggestedSection)

            val customTreeUri = "content://com.android.externalstorage.documents/tree/primary%3AMis%20Libros"
            assertEquals("Mis Libros", manager.resolveFolderDisplayPath(customTreeUri))

            val existingFoliumTreeUri = "content://com.android.externalstorage.documents/tree/primary%3ADocuments%2FFolium"
            assertEquals("Documents/Folium", manager.resolveFolderDisplayPath(existingFoliumTreeUri))
        } finally {
            File(root, "Manga/Berserk").deleteRecursively()
            File(root, "Manga/Naruto").deleteRecursively()
            File(root, "Libros/SciFi").deleteRecursively()
        }
    }
}
