package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.FolioDatabase
import com.example.data.local.FolioRepository
import com.example.data.local.PreferencesRepository
import com.example.data.model.AnnotationKind
import com.example.data.model.BookEntity
import com.example.data.model.BookWithAnnotationCount
import com.example.data.model.DocumentFormat
import com.example.data.model.LibrarySection
import com.example.ui.library.LibraryDisplayItem
import com.example.ui.library.MangaSeriesGrouper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LibraryOrganizationTest {

    @Test
    fun `migration 4 to 5 preserves rows and backfills kind and book metadata`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_4_5_test_${System.nanoTime()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        val callback = object : SupportSQLiteOpenHelper.Callback(4) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL("PRAGMA foreign_keys = ON")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `books` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `author` TEXT NOT NULL,
                        `format` TEXT NOT NULL,
                        `librarySection` TEXT NOT NULL,
                        `localPath` TEXT NOT NULL,
                        `coverPath` TEXT,
                        `isFavorite` INTEGER NOT NULL,
                        `totalUnits` INTEGER NOT NULL,
                        `currentUnit` INTEGER NOT NULL,
                        `addedAt` INTEGER NOT NULL,
                        `lastOpenedAt` INTEGER NOT NULL,
                        `isStarter` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `annotations` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `bookId` INTEGER NOT NULL,
                        `unitIndex` INTEGER NOT NULL,
                        `unitLabel` TEXT NOT NULL,
                        `selectedText` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `toneId` TEXT NOT NULL,
                        `imagePath` TEXT,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        FOREIGN KEY(`bookId`) REFERENCES `books`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_annotations_bookId` ON `annotations` (`bookId`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
                db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'old_v4_hash')")
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(callback)
                .build()
        )
        val rawDb = helper.writableDatabase
        rawDb.execSQL("PRAGMA foreign_keys = ON")
        rawDb.execSQL(
            """
            INSERT INTO books (id, title, author, format, librarySection, localPath, coverPath, isFavorite, totalUnits, currentUnit, addedAt, lastOpenedAt, isStarter)
            VALUES (1, 'Dune', 'Frank Herbert', 'EPUB', 'BOOKS', '/tmp/dune.epub', NULL, 0, 10, 0, 100, 100, 0)
            """.trimIndent()
        )
        rawDb.execSQL(
            """
            INSERT INTO books (id, title, author, format, librarySection, localPath, coverPath, isFavorite, totalUnits, currentUnit, addedAt, lastOpenedAt, isStarter)
            VALUES (2, 'Akira Vol. 1', 'Katsuhiro Otomo', 'CBZ', 'MANGA', '/tmp/akira1.cbz', NULL, 0, 20, 0, 200, 200, 0)
            """.trimIndent()
        )
        rawDb.execSQL(
            "INSERT INTO annotations (id, bookId, unitIndex, unitLabel, selectedText, note, toneId, imagePath, createdAt, updatedAt) VALUES (10, 1, 2, 'Cap. 3', 'Fear is the mind-killer', 'Cita clave', 'sand', NULL, 100, 100)"
        )
        rawDb.execSQL(
            "INSERT INTO annotations (id, bookId, unitIndex, unitLabel, selectedText, note, toneId, imagePath, createdAt, updatedAt) VALUES (20, 2, 5, 'Pág. 6', 'Neo-Tokyo', '', 'sage', '/tmp/crop.jpg', 200, 200)"
        )
        helper.close()

        // Open with REAL Room so Room runs migrations up to version 6 AND onValidateSchema!
        val migratedDb = Room.databaseBuilder(context, FolioDatabase::class.java, dbName)
            .addMigrations(FolioDatabase.MIGRATION_4_5, FolioDatabase.MIGRATION_5_6)
            .allowMainThreadQueries()
            .build()
        try {
            runBlocking {
                val allAnnotations = migratedDb.folioDao().getAllAnnotationsOnce().sortedBy { it.id }
                assertEquals(2, allAnnotations.size)

                val bookNote = allAnnotations[0]
                assertEquals(10L, bookNote.id)
                assertEquals(1L, bookNote.bookId)
                assertEquals("NOTE", bookNote.kind)
                assertEquals("Dune", bookNote.bookTitle)
                assertEquals("EPUB", bookNote.bookFormat)
                assertEquals("BOOKS", bookNote.librarySection)
                assertNull(bookNote.imagePath)

                val mangaTr = allAnnotations[1]
                assertEquals(20L, mangaTr.id)
                assertEquals(2L, mangaTr.bookId)
                assertEquals("TRANSLATION", mangaTr.kind)
                assertEquals("Akira Vol. 1", mangaTr.bookTitle)
                assertEquals("CBZ", mangaTr.bookFormat)
                assertEquals("MANGA", mangaTr.librarySection)
                assertEquals("/tmp/crop.jpg", mangaTr.imagePath)

                // Confirm ON DELETE SET NULL keeps annotations intact after deleting books
                migratedDb.folioDao().deleteBookById(2L)
                val afterDelete = migratedDb.folioDao().getAnnotationById(20L)
                assertNotNull(afterDelete)
                assertNull(afterDelete!!.bookId)
                assertEquals("Akira Vol. 1", afterDelete.bookTitle)
                assertEquals("TRANSLATION", afterDelete.kind)
                assertEquals("/tmp/crop.jpg", afterDelete.imagePath)
            }
        } finally {
            migratedDb.close()
            dbFile.delete()
        }
    }

    @Test
    fun `deleting single or multiple manga chapters keeps translations, crops, and image files`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, FolioDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = FolioRepository(context, db.folioDao(), PreferencesRepository(context))

            val ch1File = File(context.cacheDir, "manga_ch1_${System.nanoTime()}.cbz").apply { writeText("ch1") }
            val ch2File = File(context.cacheDir, "manga_ch2_${System.nanoTime()}.cbz").apply { writeText("ch2") }
            val id1 = db.folioDao().insertBook(
                BookEntity(
                    title = "Vagabond — Cap. 1",
                    author = "Takehiko Inoue",
                    format = DocumentFormat.CBZ.name,
                    librarySection = LibrarySection.MANGA.id,
                    localPath = ch1File.absolutePath
                )
            )
            val id2 = db.folioDao().insertBook(
                BookEntity(
                    title = "Vagabond — Cap. 2",
                    author = "Takehiko Inoue",
                    format = DocumentFormat.CBZ.name,
                    librarySection = LibrarySection.MANGA.id,
                    localPath = ch2File.absolutePath
                )
            )

            val bmp = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888).apply {
                eraseColor(Color.DKGRAY)
            }
            val cropPath1 = repo.savePanelCropFile(id1, unitIndex = 2, bitmap = bmp)
            val cropPath2 = repo.savePanelCropFile(id2, unitIndex = 7, bitmap = bmp)
            bmp.recycle()
            assertNotNull(cropPath1)
            assertNotNull(cropPath2)

            repo.addAnnotation(
                bookId = id1,
                unitIndex = 2,
                unitLabel = "Pág. 3",
                selectedText = "Invencible bajo el sol",
                note = "Traducción guardada",
                toneId = "sage",
                imagePath = cropPath1,
                kind = AnnotationKind.TRANSLATION
            )
            repo.addAnnotation(
                bookId = id2,
                unitIndex = 7,
                unitLabel = "Pág. 8",
                selectedText = "",
                note = "",
                toneId = "sand",
                imagePath = cropPath2,
                kind = AnnotationKind.CROP
            )

            val ch1 = db.folioDao().getBookById(id1)!!
            val ch2 = db.folioDao().getBookById(id2)!!
            repo.deleteBooks(listOf(ch1, ch2))

            assertTrue(!ch1File.exists())
            assertTrue(!ch2File.exists())
            assertNull(db.folioDao().getBookById(id1))
            assertNull(db.folioDao().getBookById(id2))

            val remaining = repo.allAnnotationsWithBooks.first()
            assertEquals(2, remaining.size)
            val tr = remaining.first { it.annotation.annotationKind == AnnotationKind.TRANSLATION }
            val crop = remaining.first { it.annotation.annotationKind == AnnotationKind.CROP }

            assertNull(tr.book)
            assertTrue(!tr.isBookAvailable)
            assertEquals("Vagabond — Cap. 1", tr.displayTitle)
            assertEquals(DocumentFormat.CBZ, tr.displayFormat)
            assertEquals(LibrarySection.MANGA, tr.displaySection)
            assertTrue(File(cropPath1!!).exists())

            assertNull(crop.book)
            assertTrue(!crop.isBookAvailable)
            assertEquals("Vagabond — Cap. 2", crop.displayTitle)
            assertTrue(File(cropPath2!!).exists())

            // Clean up crop files through explicit annotation delete
            repo.deleteAnnotation(tr.annotation.id)
            repo.deleteAnnotation(crop.annotation.id)
            assertTrue(!File(cropPath1).exists())
            assertTrue(!File(cropPath2).exists())
        } finally {
            db.close()
        }
    }

    @Test
    fun `renameBook and renameMangaSeries keep series grouped and sync annotation titles`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, FolioDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = FolioRepository(context, db.folioDao(), PreferencesRepository(context))

            val bookId = db.folioDao().insertBook(
                BookEntity(
                    title = "Old Book",
                    author = "Author",
                    format = DocumentFormat.PDF.name,
                    librarySection = LibrarySection.BOOKS.id,
                    localPath = "/tmp/old.pdf"
                )
            )
            repo.addAnnotation(
                bookId = bookId,
                unitIndex = 0,
                unitLabel = "Pág. 1",
                selectedText = "Hello",
                note = "Note",
                toneId = "sand",
                kind = AnnotationKind.NOTE
            )
            assertTrue(repo.renameBook(bookId, "Renamed Book"))
            assertEquals("Renamed Book", db.folioDao().getBookById(bookId)?.title)
            assertEquals("Renamed Book", db.folioDao().getAnnotationsForBookOnce(bookId).first().bookTitle)

            val m1 = db.folioDao().insertBook(
                BookEntity(
                    title = "Berserk — Cap. 1",
                    author = "Miura",
                    format = DocumentFormat.CBZ.name,
                    librarySection = LibrarySection.MANGA.id,
                    localPath = "/tmp/b1.cbz"
                )
            )
            val m2 = db.folioDao().insertBook(
                BookEntity(
                    title = "Berserk — Cap. 2",
                    author = "Miura",
                    format = DocumentFormat.CBZ.name,
                    librarySection = LibrarySection.MANGA.id,
                    localPath = "/tmp/b2.cbz"
                )
            )
            val chapters = listOf(db.folioDao().getBookById(m1)!!, db.folioDao().getBookById(m2)!!)
            assertTrue(repo.renameMangaSeries(chapters, "Berserk Deluxe"))

            val updatedChapters = listOf(
                BookWithAnnotationCount(db.folioDao().getBookById(m1)!!, 0),
                BookWithAnnotationCount(db.folioDao().getBookById(m2)!!, 0)
            )
            val grouped = MangaSeriesGrouper.groupManga(updatedChapters, shouldGroupManga = true)
            assertEquals(1, grouped.size)
            val series = grouped.first() as LibraryDisplayItem.Series
            assertEquals("Berserk Deluxe", series.group.title)
            assertEquals(2, series.group.items.size)
        } finally {
            db.close()
        }
    }

    @Test
    fun `setCustomBookCover saves an internal JPEG copy that survives deleting the source image`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, FolioDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val sourceImage = File(context.cacheDir, "gallery_cover_${System.nanoTime()}.png")
        try {
            val repo = FolioRepository(context, db.folioDao(), PreferencesRepository(context))
            val bookId = db.folioDao().insertBook(
                BookEntity(
                    title = "Custom Cover Book",
                    author = "Author",
                    format = DocumentFormat.EPUB.name,
                    librarySection = LibrarySection.BOOKS.id,
                    localPath = "/tmp/custom.epub"
                )
            )

            val bitmap = Bitmap.createBitmap(200, 300, Bitmap.Config.ARGB_8888).apply {
                eraseColor(Color.rgb(42, 95, 74))
            }
            FileOutputStream(sourceImage).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            bitmap.recycle()
            assertTrue(sourceImage.exists() && sourceImage.length() > 0L)

            val result = repo.setCustomBookCover(bookId, Uri.fromFile(sourceImage))
            assertTrue(result.isSuccess)
            val copiedPath = result.getOrThrow()

            // Simulate user deleting the original gallery photo
            sourceImage.delete()
            assertTrue(!sourceImage.exists())

            val copiedFile = File(copiedPath)
            assertTrue(copiedFile.exists() && copiedFile.length() > 0L)
            assertTrue(copiedFile.name.startsWith("custom_cover_${bookId}_"))
            assertEquals(copiedPath, db.folioDao().getBookById(bookId)?.coverPath)

            // Cleanup
            assertTrue(copiedFile.delete())
        } finally {
            sourceImage.delete()
            db.close()
        }
    }
}
