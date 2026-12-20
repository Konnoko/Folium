package com.example.data.local

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.model.AnnotationEntity
import com.example.data.model.BookEntity
import com.example.data.model.BookWithAnnotationCount
import com.example.data.model.DocumentFormat
import com.example.reader.EpubEngine
import com.example.reader.PdfEngine
import com.example.reader.StarterDocumentsGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class FolioRepository(
    private val context: Context,
    private val dao: FolioDao,
    private val preferencesRepository: PreferencesRepository
) {

    private val booksDir: File
        get() = File(context.filesDir, "books").apply { mkdirs() }

    val booksWithCounts: Flow<List<BookWithAnnotationCount>> = dao.observeBooksWithCounts()

    fun observeBook(bookId: Long): Flow<BookEntity?> = dao.observeBook(bookId)

    fun observeAnnotationsForBook(bookId: Long): Flow<List<AnnotationEntity>> =
        dao.observeAnnotationsForBook(bookId)

    suspend fun ensureStarterLibrarySeeded() = withContext(Dispatchers.IO) {
        val alreadySeeded = preferencesRepository.isStarterSeeded.first()
        if (alreadySeeded || dao.getBookCount() > 0) {
            preferencesRepository.markStarterSeeded()
            return@withContext
        }

        val epubFile = File(booksDir, "starter_essays_quiet_reading.epub")
        StarterDocumentsGenerator.createStarterEpub(epubFile)
        val epubMeta = EpubEngine.extractMetadata(epubFile)
        val epubId = dao.insertBook(
            BookEntity(
                title = epubMeta.title,
                author = epubMeta.author,
                format = DocumentFormat.EPUB.name,
                localPath = epubFile.absolutePath,
                totalUnits = epubMeta.chapterCount,
                currentUnit = 0,
                isStarter = true
            )
        )

        dao.insertAnnotation(
            AnnotationEntity(
                bookId = epubId,
                unitIndex = 0,
                unitLabel = "Cap. 1",
                selectedText = "Simplicity is not the absence of detail; it is the deliberate removal of everything that competes with thought.",
                note = "Idea central para lectura sin distracciones.",
                toneId = "sand"
            )
        )

        val pdfFile = File(booksDir, "starter_cuaderno_mate.pdf")
        StarterDocumentsGenerator.createStarterPdf(pdfFile)
        val pdfMeta = PdfEngine.extractMetadata(context, pdfFile)
        dao.insertBook(
            BookEntity(
                title = "Cuaderno de Tipografía Mate",
                author = "Guía Folio",
                format = DocumentFormat.PDF.name,
                localPath = pdfFile.absolutePath,
                totalUnits = pdfMeta.pageCount,
                currentUnit = 0,
                lastOpenedAt = System.currentTimeMillis() - 1000L,
                isStarter = true
            )
        )

        preferencesRepository.markStarterSeeded()
    }

    suspend fun importDocument(uri: Uri): Result<BookEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val displayName = resolveDisplayName(uri) ?: "Documento_${System.currentTimeMillis()}"
            val mime = resolver.getType(uri).orEmpty().lowercase()

            val format = when {
                displayName.endsWith(".epub", ignoreCase = true) || mime.contains("epub") ->
                    DocumentFormat.EPUB
                displayName.endsWith(".pdf", ignoreCase = true) || mime.contains("pdf") ->
                    DocumentFormat.PDF
                else -> throw IllegalArgumentException("Formato no compatible. Selecciona un archivo .pdf o .epub.")
            }

            val destFile = File(booksDir, "${UUID.randomUUID()}.${format.extension}")
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            } ?: throw IllegalStateException("No se pudo abrir el archivo seleccionado.")

            val baseTitle = displayName.substringBeforeLast('.').ifBlank { "Sin título" }
            val entity = when (format) {
                DocumentFormat.PDF -> {
                    val meta = PdfEngine.extractMetadata(context, destFile)
                    val resolvedTitle = if (meta.title.startsWith(destFile.nameWithoutExtension)) baseTitle else meta.title
                    BookEntity(
                        title = resolvedTitle,
                        author = meta.author,
                        format = format.name,
                        localPath = destFile.absolutePath,
                        totalUnits = meta.pageCount
                    )
                }
                DocumentFormat.EPUB -> {
                    val meta = EpubEngine.extractMetadata(destFile)
                    val resolvedTitle = if (meta.title.startsWith(destFile.nameWithoutExtension)) baseTitle else meta.title
                    BookEntity(
                        title = resolvedTitle,
                        author = meta.author,
                        format = format.name,
                        localPath = destFile.absolutePath,
                        totalUnits = meta.chapterCount
                    )
                }
            }

            val newId = dao.insertBook(entity)
            entity.copy(id = newId)
        }
    }

    suspend fun updateBookProgress(bookId: Long, unitIndex: Int) {
        dao.updateProgress(bookId, unitIndex)
    }

    suspend fun updateBookTotalUnits(bookId: Long, totalUnits: Int) {
        dao.updateTotalUnits(bookId, totalUnits)
    }

    suspend fun deleteBook(book: BookEntity) = withContext(Dispatchers.IO) {
        runCatching { File(book.localPath).delete() }
        dao.deleteBookById(book.id)
    }

    suspend fun addAnnotation(
        bookId: Long,
        unitIndex: Int,
        unitLabel: String,
        selectedText: String,
        note: String,
        toneId: String
    ) {
        dao.insertAnnotation(
            AnnotationEntity(
                bookId = bookId,
                unitIndex = unitIndex,
                unitLabel = unitLabel,
                selectedText = selectedText.trim(),
                note = note.trim(),
                toneId = toneId
            )
        )
    }

    suspend fun updateAnnotation(annotation: AnnotationEntity) {
        dao.updateAnnotation(annotation.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteAnnotation(annotationId: Long) {
        dao.deleteAnnotationById(annotationId)
    }

    private fun resolveDisplayName(uri: Uri): String? {
        if (uri.scheme == "content") {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) return cursor.getString(idx)
                    }
                }
        }
        return uri.lastPathSegment?.substringAfterLast('/')
    }
}
