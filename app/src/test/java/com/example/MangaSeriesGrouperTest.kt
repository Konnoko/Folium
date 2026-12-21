package com.example

import com.example.data.local.FoliumFolderManager
import com.example.data.model.BookEntity
import com.example.data.model.BookWithAnnotationCount
import com.example.data.model.DocumentFormat
import com.example.data.model.LibrarySection
import com.example.ui.library.LibraryDisplayItem
import com.example.ui.library.MangaSeriesGrouper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MangaSeriesGrouperTest {

    private fun bookItem(
        id: Long,
        title: String,
        section: LibrarySection = LibrarySection.MANGA,
        format: DocumentFormat = DocumentFormat.CBZ,
        currentUnit: Int = 0,
        totalUnits: Int = 20,
        isFavorite: Boolean = false
    ): BookWithAnnotationCount = BookWithAnnotationCount(
        book = BookEntity(
            id = id,
            title = title,
            author = "Author",
            format = format.name,
            librarySection = section.id,
            localPath = "/tmp/book_$id.cbz",
            currentUnit = currentUnit,
            totalUnits = totalUnits,
            isFavorite = isFavorite
        ),
        annotationCount = 0
    )

    @Test
    fun `groups numbered manga volumes in natural numeric order`() {
        val items = listOf(
            bookItem(1, "One Piece Vol. 10"),
            bookItem(2, "One Piece Vol. 02"),
            bookItem(3, "One Piece Vol. 01")
        )

        val result = MangaSeriesGrouper.groupManga(items, shouldGroupManga = true)
        assertEquals(1, result.size)
        val series = (result.first() as LibraryDisplayItem.Series).group
        assertEquals("One Piece", series.title)
        assertEquals(listOf(3L, 2L, 1L), series.items.map { it.item.book.id })
        assertEquals(listOf("Vol. 01", "Vol. 02", "Vol. 10"), series.items.map { it.chapterLabel })
    }

    @Test
    fun `groups spanish and em-dash subfolder manga patterns while stripping tags`() {
        val items = listOf(
            bookItem(1, "Berserk — Cap 02"),
            bookItem(2, "Berserk — Cap 01"),
            bookItem(3, "Naruto - Tomo 2 (ES)"),
            bookItem(4, "Naruto - Tomo 1 [Scan]")
        )

        val result = MangaSeriesGrouper.groupManga(items, shouldGroupManga = true)
        assertEquals(2, result.size)

        val berserk = (result[0] as LibraryDisplayItem.Series).group
        assertEquals("Berserk", berserk.title)
        assertEquals(listOf("Cap 01", "Cap 02"), berserk.items.map { it.chapterLabel })

        val naruto = (result[1] as LibraryDisplayItem.Series).group
        assertEquals("Naruto", naruto.title)
        assertEquals(listOf("Tomo 1", "Tomo 2"), naruto.items.map { it.chapterLabel })
    }

    @Test
    fun `leaves standalone manga one-shots and all books ungrouped`() {
        val items = listOf(
            bookItem(1, "Solanin One-Shot", section = LibrarySection.MANGA),
            bookItem(2, "Foundation Vol. 1", section = LibrarySection.BOOKS, format = DocumentFormat.EPUB),
            bookItem(3, "Foundation Vol. 2", section = LibrarySection.BOOKS, format = DocumentFormat.EPUB)
        )

        val result = MangaSeriesGrouper.groupManga(items, shouldGroupManga = true)
        assertEquals(3, result.size)
        assertTrue(result.all { it is LibraryDisplayItem.Single })
    }

    @Test
    fun `tracks completed count and next chapter to read`() {
        val items = listOf(
            bookItem(1, "Vagabond Vol. 1", currentUnit = 19, totalUnits = 20),
            bookItem(2, "Vagabond Vol. 2", currentUnit = 6, totalUnits = 20, isFavorite = true),
            bookItem(3, "Vagabond Vol. 3", currentUnit = 0, totalUnits = 20)
        )

        val series = (MangaSeriesGrouper.groupManga(items, shouldGroupManga = true).first() as LibraryDisplayItem.Series).group
        assertEquals(1, series.completedCount)
        assertTrue(series.isFavorite)
        assertEquals(2L, series.nextToRead.item.book.id)
    }

    @Test
    fun `extractSeriesFolderName skips generic folders and picks manga title`() {
        assertEquals("Berserk", FoliumFolderManager.extractSeriesFolderName("Manga/Berserk/Arc 1/Vol 01"))
        assertEquals("Akira", FoliumFolderManager.extractSeriesFolderName("Akira/Tomos"))
        assertNull(FoliumFolderManager.extractSeriesFolderName("Manga"))
        assertNull(FoliumFolderManager.extractSeriesFolderName("Folium/Comics"))
    }
}
