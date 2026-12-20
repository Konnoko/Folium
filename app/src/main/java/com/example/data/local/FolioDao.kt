package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.AnnotationEntity
import com.example.data.model.BookEntity
import com.example.data.model.BookWithAnnotationCount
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

    @Query("DELETE FROM books WHERE id = :bookId")
    suspend fun deleteBookById(bookId: Long)

    @Query("SELECT * FROM annotations WHERE bookId = :bookId ORDER BY unitIndex ASC, createdAt DESC")
    fun observeAnnotationsForBook(bookId: Long): Flow<List<AnnotationEntity>>

    @Query("SELECT * FROM annotations ORDER BY createdAt DESC")
    fun observeAllAnnotations(): Flow<List<AnnotationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAnnotation(annotation: AnnotationEntity): Long

    @Update
    suspend fun updateAnnotation(annotation: AnnotationEntity)

    @Query("DELETE FROM annotations WHERE id = :annotationId")
    suspend fun deleteAnnotationById(annotationId: Long)
}
