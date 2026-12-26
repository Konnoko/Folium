package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.model.AnnotationEntity
import com.example.data.model.AnnotationWithBook
import com.example.data.model.BookEntity
import com.example.data.model.BookWithAnnotationCount
import com.example.data.model.PdfPageTextEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FolioDao {

    @Query(
        """
        SELECT b.*, COUNT(a.id) AS annotationCount
        FROM books b
        LEFT JOIN annotations a ON a.bookId = b.id
        GROUP BY b.id
        ORDER BY b.lastOpenedAt DESC
        """
    )
    fun observeBooksWithCounts(): Flow<List<BookWithAnnotationCount>>

    @Query("SELECT * FROM books WHERE id = :bookId LIMIT 1")
    fun observeBook(bookId: Long): Flow<BookEntity?>

    @Query("SELECT * FROM books WHERE id = :bookId LIMIT 1")
    suspend fun getBookById(bookId: Long): BookEntity?

    @Query("SELECT COUNT(*) FROM books")
    suspend fun getBookCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBook(book: BookEntity): Long

    @Update
    suspend fun updateBook(book: BookEntity)

    @Query("UPDATE books SET currentUnit = :unit, lastOpenedAt = :timestamp WHERE id = :bookId")
    suspend fun updateProgress(bookId: Long, unit: Int, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE books SET totalUnits = :totalUnits WHERE id = :bookId")
    suspend fun updateTotalUnits(bookId: Long, totalUnits: Int)

    @Query("SELECT * FROM books")
    suspend fun getAllBooks(): List<BookEntity>

    @Query("SELECT * FROM books WHERE isStarter = 1")
    suspend fun getStarterBooks(): List<BookEntity>

    @Query("UPDATE books SET isFavorite = :isFavorite WHERE id = :bookId")
    suspend fun setFavorite(bookId: Long, isFavorite: Boolean)

    @Query("UPDATE books SET librarySection = :section WHERE id = :bookId")
    suspend fun setLibrarySection(bookId: Long, section: String)

    @Query("UPDATE books SET coverPath = :coverPath WHERE id = :bookId")
    suspend fun updateCoverPath(bookId: Long, coverPath: String?)

    @Query("UPDATE books SET title = :title WHERE id = :bookId")
    suspend fun updateBookTitle(bookId: Long, title: String)

    @Query("UPDATE annotations SET bookTitle = :title WHERE bookId = :bookId")
    suspend fun updateAnnotationBookTitle(bookId: Long, title: String)

    @Query("UPDATE annotations SET librarySection = :section WHERE bookId = :bookId")
    suspend fun updateAnnotationSection(bookId: Long, section: String)

    @Query("UPDATE books SET title = :title, coverPath = :coverPath WHERE id = :bookId")
    suspend fun updateStarterBookMeta(bookId: Long, title: String, coverPath: String?)

    @Query("DELETE FROM books WHERE id = :bookId")
    suspend fun deleteBookById(bookId: Long)

    @Query("DELETE FROM books WHERE id IN (:bookIds)")
    suspend fun deleteBooksByIds(bookIds: List<Long>)

    @Query("DELETE FROM books WHERE isStarter = 1")
    suspend fun deleteStarterBooks()

    @Query("SELECT * FROM annotations WHERE bookId = :bookId ORDER BY unitIndex ASC, createdAt DESC")
    fun observeAnnotationsForBook(bookId: Long): Flow<List<AnnotationEntity>>

    @Query("SELECT * FROM annotations WHERE bookId = :bookId")
    suspend fun getAnnotationsForBookOnce(bookId: Long): List<AnnotationEntity>

    @Query("SELECT * FROM annotations ORDER BY createdAt DESC")
    fun observeAllAnnotations(): Flow<List<AnnotationEntity>>

    @Query("SELECT * FROM annotations ORDER BY updatedAt DESC")
    suspend fun getAllAnnotationsOnce(): List<AnnotationEntity>

    @Transaction
    @Query("SELECT * FROM annotations ORDER BY updatedAt DESC")
    fun observeAllAnnotationsWithBooks(): Flow<List<AnnotationWithBook>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAnnotation(annotation: AnnotationEntity): Long

    @Update
    suspend fun updateAnnotation(annotation: AnnotationEntity)

    @Query("SELECT * FROM annotations WHERE id = :annotationId LIMIT 1")
    suspend fun getAnnotationById(annotationId: Long): AnnotationEntity?

    @Query("DELETE FROM annotations WHERE id = :annotationId")
    suspend fun deleteAnnotationById(annotationId: Long)

    @Query("SELECT textJson FROM pdf_page_texts WHERE bookId = :bookId AND pageIndex = :pageIndex LIMIT 1")
    suspend fun getPdfPageText(bookId: Long, pageIndex: Int): String?

    @Query("SELECT COUNT(*) FROM pdf_page_texts WHERE bookId = :bookId")
    suspend fun getPdfIndexedPageCount(bookId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPdfPageText(entity: PdfPageTextEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPdfPageTexts(entities: List<PdfPageTextEntity>)
}
