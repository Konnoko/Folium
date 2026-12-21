package com.example.data.local

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.model.AnnotationEntity
import com.example.data.model.AnnotationWithBook
import com.example.data.model.AppLanguage
import com.example.data.model.BookEntity
import com.example.data.model.BookWithAnnotationCount
import com.example.data.model.DocumentFormat
import com.example.data.model.LibrarySection
import com.example.reader.CbzEngine
import com.example.reader.EpubEngine
import com.example.reader.PdfEngine
import com.example.reader.StarterDocumentsGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.UUID

class FolioRepository(
    private val context: Context,
    private val dao: FolioDao,
    private val preferencesRepository: PreferencesRepository
) {

    private val folderManager = FoliumFolderManager(context)
    private val seedMutex = Mutex()

    private companion object {
        const val CURRENT_STARTER_VERSION = 8
        const val STARTER_FILE_NAME = "starter_folium_showcase.epub"
    }

    private val booksDir: File
        get() = File(context.filesDir, "books").apply { mkdirs() }

    private val coversDir: File
        get() = File(context.filesDir, "covers").apply { mkdirs() }

    val booksWithCounts: Flow<List<BookWithAnnotationCount>> = dao.observeBooksWithCounts()

    val allAnnotationsWithBooks: Flow<List<AnnotationWithBook>> = dao.observeAllAnnotationsWithBooks()

    fun observeBook(bookId: Long): Flow<BookEntity?> = dao.observeBook(bookId)

    fun observeAnnotationsForBook(bookId: Long): Flow<List<AnnotationEntity>> =
        dao.observeAnnotationsForBook(bookId)

    suspend fun ensureStarterLibrarySeeded() = withContext(Dispatchers.IO) {
        seedMutex.withLock {
            runCatching {
                val currentVersion = preferencesRepository.starterVersion.first()
                val currentLanguage = preferencesRepository.preferences.first().appLanguage

                if (currentVersion < CURRENT_STARTER_VERSION) {
                    // Remove legacy starter documents and covers
                    dao.getStarterBooks().forEach { legacy ->
                        runCatching { File(legacy.localPath).delete() }
                        legacy.coverPath?.let { runCatching { File(it).delete() } }
                    }
                    dao.deleteStarterBooks()
                    runCatching { File(booksDir, "starter_essays_quiet_reading.epub").delete() }
                    runCatching { File(booksDir, "starter_cuaderno_mate.pdf").delete() }
                    runCatching { File(booksDir, "starter_folio_showcase.epub").delete() }

                    val showcaseFile = File(booksDir, STARTER_FILE_NAME)
                    val tempEpub = File(booksDir, "$STARTER_FILE_NAME.tmp")
                    runCatching { tempEpub.delete() }
                    StarterDocumentsGenerator.createFoliumShowcaseEpub(tempEpub, currentLanguage)
                    if (showcaseFile.exists()) showcaseFile.delete()
                    if (!tempEpub.renameTo(showcaseFile)) {
                        tempEpub.copyTo(showcaseFile, overwrite = true)
                        tempEpub.delete()
                    }

                    val coverFile = File(coversDir, "cover_starter_${currentLanguage.id}.jpg")
                    val hasCover = EpubEngine.extractCoverThumbnail(showcaseFile, coverFile)
                    val epubMeta = EpubEngine.extractMetadata(showcaseFile)

                    val bookId = dao.insertBook(
                        BookEntity(
                            title = epubMeta.title,
                            author = epubMeta.author,
                            format = DocumentFormat.EPUB.name,
                            librarySection = LibrarySection.BOOKS.id,
                            localPath = showcaseFile.absolutePath,
                            coverPath = if (hasCover) coverFile.absolutePath else null,
                            totalUnits = epubMeta.chapterCount,
                            currentUnit = 0,
                            isStarter = true
                        )
                    )

                    dao.insertAnnotation(
                        AnnotationEntity(
                            bookId = bookId,
                            unitIndex = 0,
                            unitLabel = if (currentLanguage == AppLanguage.EN) "Ch. 1" else "Cap. 1",
                            selectedText = StarterDocumentsGenerator.starterAnnotationQuote(currentLanguage),
                            note = StarterDocumentsGenerator.starterAnnotationNote(currentLanguage),
                            toneId = "sage"
                        )
                    )

                    preferencesRepository.markStarterVersion(CURRENT_STARTER_VERSION)
                }
            }
        }
    }

    suspend fun runDeferredStartupMaintenance() = withContext(Dispatchers.IO) {
        runCatching { sanitizePersistedFolderUri() }
        runCatching { backfillMissingCovers() }
        runCatching { folderManager.ensureFoliumWorkspaceCreated() }
        runCatching { syncBackupToFoliumFolder() }
    }

    private suspend fun sanitizePersistedFolderUri(): String? {
        val saved = preferencesRepository.preferences.first().foliumFolderUri
        if (saved.isNullOrBlank()) return null
        val parsed = runCatching { Uri.parse(saved) }.getOrNull()
        val hasPermission = parsed != null && runCatching {
            context.contentResolver.persistedUriPermissions.any {
                it.uri == parsed && it.isReadPermission
            }
        }.getOrDefault(false)
        return if (hasPermission) {
            saved
        } else {
            preferencesRepository.setFoliumFolderUri(null)
            null
        }
    }

    suspend fun syncStarterGuideLanguage(language: AppLanguage) = withContext(Dispatchers.IO) {
        seedMutex.withLock {
            runCatching {
                val starterBooks = dao.getStarterBooks()
                if (starterBooks.isEmpty()) return@withLock

                starterBooks.forEach { starter ->
                    val file = File(starter.localPath)
                    val tempEpub = File(file.parentFile ?: booksDir, "${file.name}.tmp")
                    runCatching { tempEpub.delete() }
                    StarterDocumentsGenerator.createFoliumShowcaseEpub(tempEpub, language)
                    if (!tempEpub.renameTo(file)) {
                        tempEpub.copyTo(file, overwrite = true)
                        tempEpub.delete()
                    }

                    val newCover = File(coversDir, "cover_starter_${language.id}.jpg")
                    val hasCover = EpubEngine.extractCoverThumbnail(file, newCover)
                    if (starter.coverPath != newCover.absolutePath) {
                        starter.coverPath?.let { runCatching { File(it).delete() } }
                    }

                    val newTitle = StarterDocumentsGenerator.starterTitle(language)
                    dao.updateStarterBookMeta(
                        bookId = starter.id,
                        title = newTitle,
                        coverPath = if (hasCover) newCover.absolutePath else null
                    )

                    // Keep the default starter sample annotation in sync if user hasn't customized it
                    val annotations = dao.getAnnotationsForBookOnce(starter.id)
                    val defaultQuoteEs = StarterDocumentsGenerator.starterAnnotationQuote(AppLanguage.ES)
                    val defaultQuoteEn = StarterDocumentsGenerator.starterAnnotationQuote(AppLanguage.EN)
                    annotations.firstOrNull {
                        it.selectedText == defaultQuoteEs || it.selectedText == defaultQuoteEn
                    }?.let { ann ->
                        dao.updateAnnotation(
                            ann.copy(
                                unitLabel = if (language == AppLanguage.EN) "Ch. 1" else "Cap. 1",
                                selectedText = StarterDocumentsGenerator.starterAnnotationQuote(language),
                                note = StarterDocumentsGenerator.starterAnnotationNote(language)
                            )
                        )
                    }
                }
            }
        }
    }

    private suspend fun backfillMissingCovers() {
        val books = dao.getAllBooks()
        books.filter { it.coverPath.isNullOrBlank() || !File(it.coverPath).exists() }.forEach { book ->
            val docFile = File(book.localPath)
            if (!docFile.exists()) return@forEach
            val coverFile = File(coversDir, "cover_${book.id}_${docFile.nameWithoutExtension}.jpg")
            val extracted = extractCover(book.documentFormat, docFile, coverFile)
            if (extracted) {
                dao.updateCoverPath(book.id, coverFile.absolutePath)
            }
        }
    }

    private suspend fun extractCover(
        format: DocumentFormat,
        docFile: File,
        coverFile: File
    ): Boolean = when (format) {
        DocumentFormat.PDF -> PdfEngine.extractCoverThumbnail(docFile, coverFile)
        DocumentFormat.EPUB -> EpubEngine.extractCoverThumbnail(docFile, coverFile)
        DocumentFormat.CBZ -> CbzEngine.extractCoverThumbnail(docFile, coverFile)
    }

    suspend fun importDocument(
        uri: Uri,
        targetSection: LibrarySection? = null
    ): Result<BookEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val displayName = resolveDisplayName(uri) ?: "Documento_${System.currentTimeMillis()}"
            val mime = resolver.getType(uri).orEmpty().lowercase()

            val format = when {
                displayName.endsWith(".cbz", ignoreCase = true) ||
                    mime.contains("comicbook") ||
                    mime.contains("x-cbz") ->
                    DocumentFormat.CBZ
                displayName.endsWith(".epub", ignoreCase = true) || mime.contains("epub") ->
                    DocumentFormat.EPUB
                displayName.endsWith(".pdf", ignoreCase = true) || mime.contains("pdf") ->
                    DocumentFormat.PDF
                else -> throw IllegalArgumentException("Formato no compatible. Selecciona un archivo .pdf, .epub o .cbz.")
            }

            val resolvedSection = targetSection ?: if (format == DocumentFormat.CBZ) {
                LibrarySection.MANGA
            } else {
                LibrarySection.BOOKS
            }

            val imported = resolver.openInputStream(uri)?.use { stream ->
                importFromStream(
                    input = stream,
                    displayName = displayName,
                    format = format,
                    section = resolvedSection
                )
            } ?: throw IllegalStateException("No se pudo abrir el archivo seleccionado.")

            syncBackupToFoliumFolder()
            imported
        }
    }

    private suspend fun importFromStream(
        input: InputStream,
        displayName: String,
        format: DocumentFormat,
        section: LibrarySection,
        subPath: String = ""
    ): BookEntity {
        val idPrefix = UUID.randomUUID().toString()
        val destFile = File(booksDir, "$idPrefix.${format.extension}")
        FileOutputStream(destFile).use { output ->
            input.copyTo(output, bufferSize = 64 * 1024)
        }

        val coverFile = File(coversDir, "$idPrefix.jpg")
        val cbzImportInfo = if (format == DocumentFormat.CBZ) {
            CbzEngine.extractMetadataAndCover(destFile, coverFile)
        } else {
            null
        }
        val hasCover = cbzImportInfo?.hasCover ?: extractCover(format, destFile, coverFile)
        val resolvedCover = if (hasCover) coverFile.absolutePath else null

        val rawBaseTitle = displayName.substringBeforeLast('.').ifBlank { "Sin título" }
        val seriesPrefix = if (section == LibrarySection.MANGA && subPath.isNotBlank()) {
            FoliumFolderManager.extractSeriesFolderName(subPath)
        } else {
            null
        }
        val baseTitle = if (!seriesPrefix.isNullOrBlank() &&
            !rawBaseTitle.contains(seriesPrefix, ignoreCase = true)
        ) {
            "$seriesPrefix — $rawBaseTitle"
        } else {
            rawBaseTitle
        }
        val entity = when (format) {
            DocumentFormat.PDF -> {
                val meta = PdfEngine.extractMetadata(context, destFile)
                val resolvedTitle = if (meta.title.startsWith(destFile.nameWithoutExtension)) baseTitle else meta.title
                BookEntity(
                    title = resolvedTitle,
                    author = meta.author,
                    format = format.name,
                    librarySection = section.id,
                    localPath = destFile.absolutePath,
                    coverPath = resolvedCover,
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
                    librarySection = section.id,
                    localPath = destFile.absolutePath,
                    coverPath = resolvedCover,
                    totalUnits = meta.chapterCount
                )
            }
            DocumentFormat.CBZ -> {
                val meta = cbzImportInfo?.metadata ?: CbzEngine.extractMetadata(destFile)
                BookEntity(
                    title = baseTitle,
                    author = meta.author,
                    format = format.name,
                    librarySection = section.id,
                    localPath = destFile.absolutePath,
                    coverPath = resolvedCover,
                    totalUnits = meta.pageCount
                )
            }
        }

        val newId = dao.insertBook(entity)
        return entity.copy(id = newId)
    }

    suspend fun toggleFavorite(bookId: Long, isFavorite: Boolean) {
        dao.setFavorite(bookId, isFavorite)
        syncBackupToFoliumFolder()
    }

    suspend fun moveBookToSection(bookId: Long, section: LibrarySection) {
        dao.setLibrarySection(bookId, section.id)
        syncBackupToFoliumFolder()
    }

    suspend fun updateBookProgress(bookId: Long, unitIndex: Int) {
        dao.updateProgress(bookId, unitIndex)
    }

    suspend fun updateBookTotalUnits(bookId: Long, totalUnits: Int) {
        dao.updateTotalUnits(bookId, totalUnits)
    }

    suspend fun deleteBook(book: BookEntity) = withContext(Dispatchers.IO) {
        if (book.documentFormat == DocumentFormat.CBZ) {
            CbzEngine.releaseActiveZip()
        }
        runCatching { File(book.localPath).delete() }
        book.coverPath?.let { runCatching { File(it).delete() } }
        dao.deleteBookById(book.id)
        syncBackupToFoliumFolder()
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
        syncBackupToFoliumFolder()
    }

    suspend fun updateAnnotation(annotation: AnnotationEntity) {
        dao.updateAnnotation(annotation.copy(updatedAt = System.currentTimeMillis()))
        syncBackupToFoliumFolder()
    }

    suspend fun deleteAnnotation(annotationId: Long) {
        dao.deleteAnnotationById(annotationId)
        syncBackupToFoliumFolder()
    }

    suspend fun linkAndSetupFoliumFolder(treeUri: Uri): FoliumScanResult = withContext(Dispatchers.IO) {
        val uriString = treeUri.toString()
        preferencesRepository.setFoliumFolderUri(uriString)
        scanFoliumFolderForNewContent(forceScanAll = false)
    }

    suspend fun createOrSyncFoliumFolder(): FoliumScanResult = withContext(Dispatchers.IO) {
        folderManager.ensureFoliumWorkspaceCreated()
        syncBackupToFoliumFolder()
        scanFoliumFolderForNewContent(forceScanAll = false)
    }

    suspend fun scanFoliumFolderForNewContent(forceScanAll: Boolean = false): FoliumScanResult =
        withContext(Dispatchers.IO) {
            val treeUri = sanitizePersistedFolderUri()
            val knownKeys = if (forceScanAll) emptySet() else preferencesRepository.getKnownFoliumFiles()
            val existingBooks = dao.getAllBooks()
            val existingTitleFormatKeys = existingBooks
                .map { "${it.title.lowercase()}|${it.format.lowercase()}" }
                .toMutableSet()
            val existingTitleFormatSizes = existingBooks
                .map { "${it.title.lowercase()}|${it.format.lowercase()}|${File(it.localPath).length()}" }
                .toMutableSet()

            val discovered = folderManager.discoverFiles(treeUri)
            val newImportedTitles = mutableListOf<String>()
            val newKeysToRecord = mutableListOf<String>()

            for (item in discovered) {
                if (!forceScanAll && knownKeys.contains(item.sourceKey)) continue

                val candidateTitle = item.displayName.substringBeforeLast('.').trim()
                val titleFormatKey = "${candidateTitle.lowercase()}|${item.format.name.lowercase()}"
                val titleFormatSizeKey = "$titleFormatKey|${item.fileSize}"

                val alreadyPresent = if (item.subPath.isBlank()) {
                    existingTitleFormatKeys.contains(titleFormatKey)
                } else {
                    item.fileSize > 0L && existingTitleFormatSizes.contains(titleFormatSizeKey)
                }
                if (alreadyPresent) {
                    newKeysToRecord += item.sourceKey
                    continue
                }

                item.openStream()?.use { stream ->
                    runCatching {
                        val imported = importFromStream(
                            input = stream,
                            displayName = item.displayName,
                            format = item.format,
                            section = item.suggestedSection,
                            subPath = item.subPath
                        )
                        newImportedTitles += imported.title
                        val importedKey = "${imported.title.lowercase()}|${imported.format.lowercase()}"
                        existingTitleFormatKeys += importedKey
                        val importedSize = File(imported.localPath).length()
                        existingTitleFormatSizes += "$importedKey|$importedSize"
                        if (item.fileSize > 0L) {
                            existingTitleFormatSizes += "$titleFormatKey|${item.fileSize}"
                        }
                    }
                }
                newKeysToRecord += item.sourceKey
            }

            if (newKeysToRecord.isNotEmpty()) {
                preferencesRepository.addKnownFoliumFiles(newKeysToRecord)
            }

            if (newImportedTitles.isNotEmpty() || forceScanAll) {
                syncBackupToFoliumFolder()
            }

            FoliumScanResult(
                importedCount = newImportedTitles.size,
                importedTitles = newImportedTitles,
                folderDisplayPath = folderManager.resolveFolderDisplayPath(treeUri)
            )
        }

    fun getFoliumFolderDisplayPath(treeUriString: String?): String =
        folderManager.resolveFolderDisplayPath(treeUriString)

    private suspend fun syncBackupToFoliumFolder() = withContext(Dispatchers.IO) {
        val treeUri = preferencesRepository.preferences.first().foliumFolderUri
        val books = dao.getAllBooks()
        val annotations = dao.getAllAnnotationsOnce()
        folderManager.writeLibraryBackup(books, annotations, treeUri)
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
