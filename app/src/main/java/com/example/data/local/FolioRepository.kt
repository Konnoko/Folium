package com.example.data.local

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.example.data.model.AnnotationEntity
import com.example.data.model.AnnotationKind
import com.example.data.model.AnnotationWithBook
import com.example.data.model.AppLanguage
import com.example.data.model.BookEntity
import com.example.data.model.BookWithAnnotationCount
import com.example.data.model.DocumentFormat
import com.example.data.model.LibrarySection
import com.example.data.model.PdfPageTextEntity
import com.example.reader.CbzEngine
import com.example.reader.EpubEngine
import com.example.reader.ExternalDocumentBridge
import com.example.reader.ExternalPreviewDoc
import com.example.reader.MangaSeriesTarget
import com.example.reader.PdfEngine
import com.example.reader.StarterDocumentsGenerator
import com.example.ui.library.MangaSeriesGrouper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class FolioRepository(
    private val context: Context,
    private val dao: FolioDao,
    private val preferencesRepository: PreferencesRepository
) {

    private val folderManager = FoliumFolderManager(context)
    private val seedMutex = Mutex()

    private companion object {
        const val CURRENT_STARTER_VERSION = 9
        const val STARTER_FILE_NAME = "starter_folium_showcase.epub"
        val SAFE_GALLERY_NAME_REGEX = Regex("[^a-zA-Z0-9._-]+")
        val pdfIndexScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val inFlightPdfIndexIds = ConcurrentHashMap.newKeySet<Long>()
    }

    private val booksDir: File
        get() = File(context.filesDir, "books").apply { mkdirs() }

    private val coversDir: File
        get() = File(context.filesDir, "covers").apply { mkdirs() }

    private val noteCropsDir: File
        get() = File(context.filesDir, "note_crops").apply { mkdirs() }

    private val externalPreviewDir: File
        get() = File(context.cacheDir, "external_preview").apply { mkdirs() }

    val booksWithCounts: Flow<List<BookWithAnnotationCount>> = dao.observeBooksWithCounts()
        .distinctUntilChanged()

    val allAnnotationsWithBooks: Flow<List<AnnotationWithBook>> = dao.observeAllAnnotationsWithBooks()
        .distinctUntilChanged()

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
                            toneId = "sage",
                            kind = AnnotationKind.NOTE.id,
                            bookTitle = epubMeta.title,
                            bookFormat = DocumentFormat.EPUB.name,
                            librarySection = LibrarySection.BOOKS.id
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
        books.forEach { book ->
            val existingFile = book.coverPath?.takeIf { it.isNotBlank() }?.let(::File)
            if (existingFile != null && existingFile.exists() && existingFile.name.startsWith("custom_cover_")) {
                return@forEach
            }
            val needsRegen = if (existingFile == null || !existingFile.exists()) {
                true
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(existingFile.absolutePath, bounds)
                maxOf(bounds.outWidth, bounds.outHeight) < 620
            }
            if (!needsRegen) {
                kotlinx.coroutines.yield()
                return@forEach
            }

            val docFile = File(book.localPath)
            if (!docFile.exists()) return@forEach
            val hqCoverFile = File(coversDir, "cover_${book.id}_${docFile.nameWithoutExtension}_hq.jpg")
            val extracted = extractCover(book.documentFormat, docFile, hqCoverFile)
            if (extracted) {
                if (existingFile != null && existingFile.absolutePath != hqCoverFile.absolutePath) {
                    runCatching { existingFile.delete() }
                }
                dao.updateCoverPath(book.id, hqCoverFile.absolutePath)
            }
            kotlinx.coroutines.yield()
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

    /**
     * Opens ONLY the single document URI passed by another app into a temporary cache file
     * for instant unimported reading — never inserts into Room and never scans its parent folder.
     */
    suspend fun prepareExternalPreview(uri: Uri): Result<ExternalPreviewDoc> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val displayName = resolveDisplayName(uri) ?: "Documento_${System.currentTimeMillis()}"
            val mime = resolver.getType(uri).orEmpty().lowercase()
            val format = detectSupportedFormat(displayName, mime)
                ?: throw IllegalArgumentException("Formato no compatible. Selecciona un archivo .pdf, .epub o .cbz.")

            cleanupStaleExternalPreviews()

            val token = UUID.randomUUID().toString()
            val tempFile = File(externalPreviewDir, "preview_$token.${format.extension}")
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            } ?: throw IllegalStateException("No se pudo abrir el archivo seleccionado.")

            ExternalPreviewDoc(
                token = token,
                tempFile = tempFile,
                displayName = displayName,
                format = format
            ).also { ExternalDocumentBridge.put(it) }
        }
    }

    /**
     * Lists existing manga series already inside Folium (Room MANGA entries + direct
     * Folium/Manga subfolders) so an externally opened file can be attached to one of them.
     * Never scans external download directories.
     */
    suspend fun getExistingMangaSeriesTargets(): List<MangaSeriesTarget> = withContext(Dispatchers.IO) {
        val treeUri = runCatching { sanitizePersistedFolderUri() }.getOrNull()
        val map = linkedMapOf<String, MangaSeriesTarget>()

        // 1. Existing MANGA books in Room grouped by series title
        val mangaBooks = dao.getAllBooks().filter { it.section == LibrarySection.MANGA }
        val seriesCounts = mutableMapOf<String, Pair<String, Int>>()
        mangaBooks.forEach { book ->
            val parsed = MangaSeriesGrouper.parseMangaTitle(book.title)
            val display = parsed.seriesTitle.ifBlank { book.title }.trim()
            val key = display.lowercase()
            if (key.isNotBlank()) {
                val current = seriesCounts[key]
                seriesCounts[key] = if (current == null) display to 1 else current.first to (current.second + 1)
            }
        }
        seriesCounts.forEach { (key, pair) ->
            val (displayName, count) = pair
            map[key] = MangaSeriesTarget(
                displayName = displayName,
                folderName = ExternalDocumentBridge.sanitizeFileBaseName(displayName),
                chapterCount = count
            )
        }

        // 2. Direct subfolders inside Folium/Manga/ (and linked SAF Manga/ subfolder)
        folderManager.listMangaFolderNames(treeUri).forEach { folderName ->
            val key = folderName.lowercase()
            if (!map.containsKey(key)) {
                map[key] = MangaSeriesTarget(
                    displayName = folderName,
                    folderName = folderName,
                    chapterCount = 0
                )
            }
        }

        map.values.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.displayName })
    }

    /**
     * Saves only the single externally opened preview file into the Folium folder
     * (either as a new title or attached under an existing manga series) and imports it into Room.
     */
    suspend fun saveExternalDocumentToFolium(
        previewDoc: ExternalPreviewDoc,
        renamedBaseName: String,
        targetSection: LibrarySection,
        attachToSeriesName: String?
    ): Result<BookEntity> = withContext(Dispatchers.IO) {
        runCatching {
            require(previewDoc.tempFile.exists()) { "El archivo temporal ya no está disponible." }

            val cleanBaseName = ExternalDocumentBridge.sanitizeFileBaseName(renamedBaseName)
            val cleanSeries = attachToSeriesName
                ?.takeIf { it.isNotBlank() }
                ?.let { ExternalDocumentBridge.sanitizeFileBaseName(it) }
            val finalSection = if (!cleanSeries.isNullOrBlank()) LibrarySection.MANGA else targetSection
            val treeUri = runCatching { sanitizePersistedFolderUri() }.getOrNull()

            val savedInfo = folderManager.saveSingleFileToFolium(
                sourceFile = previewDoc.tempFile,
                renamedBaseName = cleanBaseName,
                format = previewDoc.format,
                section = finalSection,
                seriesFolderName = cleanSeries,
                treeUriString = treeUri
            )

            // Mark saved file as known so next startup auto-scan won't duplicate-import it
            preferencesRepository.addKnownFoliumFiles(listOf(savedInfo.sourceKey))

            val resolvedTitle = if (!cleanSeries.isNullOrBlank()) {
                if (cleanBaseName.contains(cleanSeries, ignoreCase = true)) {
                    cleanBaseName
                } else {
                    "$cleanSeries — $cleanBaseName"
                }
            } else {
                cleanBaseName
            }

            val imported = savedInfo.savedFile.inputStream().use { stream ->
                importFromStream(
                    input = stream,
                    displayName = savedInfo.savedFile.name,
                    format = previewDoc.format,
                    section = finalSection,
                    overrideTitle = resolvedTitle
                )
            }

            // Record also the imported display-name key matching Folium startup dedupe logic
            val dupKey = "${savedInfo.relativePath.trim('/').lowercase()}|${savedInfo.fileSize}"
            preferencesRepository.addKnownFoliumFiles(listOf(dupKey))

            syncBackupToFoliumFolder()
            imported
        }
    }

    private fun cleanupStaleExternalPreviews() {
        val cutoff = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
        runCatching {
            externalPreviewDir.listFiles()?.forEach { file ->
                if (file.isFile && file.lastModified() < cutoff) {
                    runCatching { file.delete() }
                }
            }
        }
    }

    private fun detectSupportedFormat(displayName: String, mime: String): DocumentFormat? = when {
        displayName.endsWith(".cbz", ignoreCase = true) ||
            mime.contains("comicbook") ||
            mime.contains("x-cbz") ->
            DocumentFormat.CBZ
        displayName.endsWith(".epub", ignoreCase = true) || mime.contains("epub") ->
            DocumentFormat.EPUB
        displayName.endsWith(".pdf", ignoreCase = true) || mime.contains("pdf") ->
            DocumentFormat.PDF
        else -> null
    }

    suspend fun importDocument(
        uri: Uri,
        targetSection: LibrarySection? = null
    ): Result<BookEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val displayName = resolveDisplayName(uri) ?: "Documento_${System.currentTimeMillis()}"
            val mime = resolver.getType(uri).orEmpty().lowercase()

            val format = detectSupportedFormat(displayName, mime)
                ?: throw IllegalArgumentException("Formato no compatible. Selecciona un archivo .pdf, .epub o .cbz.")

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
        subPath: String = "",
        overrideTitle: String? = null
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
        val baseTitle = overrideTitle?.takeIf { it.isNotBlank() }
            ?: if (!seriesPrefix.isNullOrBlank() &&
                !rawBaseTitle.contains(seriesPrefix, ignoreCase = true)
            ) {
                "$seriesPrefix — $rawBaseTitle"
            } else {
                rawBaseTitle
            }
        val entity = when (format) {
            DocumentFormat.PDF -> {
                val meta = PdfEngine.extractMetadata(context, destFile)
                val resolvedTitle = if (!overrideTitle.isNullOrBlank()) {
                    overrideTitle
                } else if (meta.title.startsWith(destFile.nameWithoutExtension)) {
                    baseTitle
                } else {
                    meta.title
                }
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
                val resolvedTitle = if (!overrideTitle.isNullOrBlank()) {
                    overrideTitle
                } else if (meta.title.startsWith(destFile.nameWithoutExtension)) {
                    baseTitle
                } else {
                    meta.title
                }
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
        if (format == DocumentFormat.PDF) {
            schedulePdfTextIndexing(newId, destFile, expectedPageCount = entity.totalUnits)
        }
        return entity.copy(id = newId)
    }

    suspend fun toggleFavorite(bookId: Long, isFavorite: Boolean) {
        dao.setFavorite(bookId, isFavorite)
        syncBackupToFoliumFolder()
    }

    suspend fun moveBookToSection(bookId: Long, section: LibrarySection) {
        dao.setLibrarySection(bookId, section.id)
        dao.updateAnnotationSection(bookId, section.id)
        syncBackupToFoliumFolder()
    }

    suspend fun renameBook(bookId: Long, newTitle: String): Boolean = withContext(Dispatchers.IO) {
        val cleaned = newTitle.trim()
        if (cleaned.isEmpty()) return@withContext false
        dao.updateBookTitle(bookId, cleaned)
        dao.updateAnnotationBookTitle(bookId, cleaned)
        syncBackupToFoliumFolder()
        true
    }

    suspend fun renameMangaSeries(
        chapters: List<BookEntity>,
        newSeriesTitle: String
    ): Boolean = withContext(Dispatchers.IO) {
        val cleanedSeries = newSeriesTitle.trim()
        if (cleanedSeries.isEmpty() || chapters.isEmpty()) return@withContext false
        chapters.forEach { chapter ->
            val parsed = MangaSeriesGrouper.parseMangaTitle(chapter.title)
            val label = parsed.chapterLabel.ifBlank { chapter.title }.trim()
            val updatedTitle = if (chapters.size == 1 && label.equals(chapter.title.trim(), ignoreCase = true)) {
                cleanedSeries
            } else {
                "$cleanedSeries — $label"
            }
            dao.updateBookTitle(chapter.id, updatedTitle)
            dao.updateAnnotationBookTitle(chapter.id, updatedTitle)
        }
        syncBackupToFoliumFolder()
        true
    }

    /**
     * Copies a user-selected cover image into internal app storage (coversDir) so the custom
     * cover remains intact even if the user later deletes the original image from their gallery.
     */
    suspend fun setCustomBookCover(bookId: Long, imageUri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val book = dao.getBookById(bookId)
                ?: throw IllegalStateException("No se encontró el documento.")
            val bytes = context.contentResolver.openInputStream(imageUri)?.use { input ->
                input.readBytes()
            } ?: throw IllegalStateException("No se pudo leer la imagen seleccionada.")
            if (bytes.isEmpty()) throw IllegalStateException("La imagen está vacía.")

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val srcW = bounds.outWidth
            val srcH = bounds.outHeight
            if (srcW <= 0 || srcH <= 0) {
                throw IllegalArgumentException("El archivo seleccionado no es una imagen válida.")
            }

            val maxDimPx = 960
            var sample = 1
            while (maxOf(srcW, srcH) / (sample * 2) >= maxDimPx) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
                ?: throw IllegalStateException("No se pudo procesar la imagen.")
            val maxSide = maxOf(decoded.width, decoded.height)
            val scaled = if (maxSide > maxDimPx) {
                val scale = maxDimPx.toFloat() / maxSide.toFloat()
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * scale).toInt().coerceAtLeast(1),
                    (decoded.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                decoded
            }
            val opaque = if (scaled.hasAlpha()) {
                val copy = Bitmap.createBitmap(scaled.width, scaled.height, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(copy)
                canvas.drawColor(Color.WHITE)
                canvas.drawBitmap(scaled, 0f, 0f, null)
                if (scaled !== decoded && !scaled.isRecycled) scaled.recycle()
                copy
            } else {
                scaled
            }

            val destFile = File(coversDir, "custom_cover_${bookId}_${UUID.randomUUID()}.jpg")
            try {
                FileOutputStream(destFile).use { out ->
                    opaque.compress(Bitmap.CompressFormat.JPEG, 92, out)
                }
            } finally {
                if (opaque !== decoded && !opaque.isRecycled) opaque.recycle()
                if (!decoded.isRecycled) decoded.recycle()
            }

            if (!destFile.exists() || destFile.length() == 0L) {
                throw IllegalStateException("No se pudo guardar la copia local de la carátula.")
            }

            book.coverPath?.takeIf { it.isNotBlank() && it != destFile.absolutePath }?.let { oldPath ->
                runCatching { File(oldPath).delete() }
            }
            dao.updateCoverPath(bookId, destFile.absolutePath)
            syncBackupToFoliumFolder()
            destFile.absolutePath
        }
    }

    suspend fun updateBookProgress(bookId: Long, unitIndex: Int) {
        dao.updateProgress(bookId, unitIndex)
    }

    suspend fun updateBookTotalUnits(bookId: Long, totalUnits: Int) {
        dao.updateTotalUnits(bookId, totalUnits)
    }

    /**
     * Deletes the book/chapter file and DB row WITHOUT deleting saved notes, translations,
     * or panel crops (their foreign key sets bookId = NULL while retaining title/format/image).
     */
    suspend fun deleteBook(book: BookEntity) = withContext(Dispatchers.IO) {
        deleteBooks(listOf(book))
    }

    suspend fun deleteBooks(books: List<BookEntity>) = withContext(Dispatchers.IO) {
        if (books.isEmpty()) return@withContext
        if (books.any { it.documentFormat == DocumentFormat.CBZ }) {
            CbzEngine.releaseActiveZip()
        }
        books.forEach { book ->
            val file = File(book.localPath)
            when (book.documentFormat) {
                DocumentFormat.PDF -> PdfEngine.evictBook(file)
                DocumentFormat.CBZ -> CbzEngine.evictBook(file)
                DocumentFormat.EPUB -> Unit
            }
            runCatching { file.delete() }
            book.coverPath?.let { runCatching { File(it).delete() } }
        }
        dao.deleteBooksByIds(books.map { it.id })
        syncBackupToFoliumFolder()
    }

    suspend fun savePanelCropFile(
        bookId: Long,
        unitIndex: Int,
        bitmap: Bitmap
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val w = bitmap.width.coerceAtLeast(1)
            val h = bitmap.height.coerceAtLeast(1)
            val maxSide = maxOf(w, h)
            val maxDimPx = 4096
            val scaled = if (maxSide > maxDimPx) {
                val scale = maxDimPx.toFloat() / maxSide.toFloat()
                val dstW = (w * scale).toInt().coerceAtLeast(1)
                val dstH = (h * scale).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(bitmap, dstW, dstH, true)
            } else {
                bitmap
            }
            val working = if (scaled.hasAlpha()) {
                val opaque = Bitmap.createBitmap(scaled.width, scaled.height, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(opaque)
                canvas.drawColor(Color.WHITE)
                canvas.drawBitmap(scaled, 0f, 0f, null)
                if (scaled !== bitmap && !scaled.isRecycled) scaled.recycle()
                opaque
            } else {
                scaled
            }
            try {
                val destFile = File(
                    noteCropsDir,
                    "crop_${bookId}_${unitIndex}_${UUID.randomUUID()}.png"
                )
                FileOutputStream(destFile).use { out ->
                    working.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                if (destFile.exists() && destFile.length() > 0L) destFile.absolutePath else null
            } finally {
                if (working !== bitmap && !working.isRecycled) {
                    working.recycle()
                }
            }
        }.getOrNull()
    }

    /**
     * Saves a lossless full-resolution PNG crop into Pictures/Folium so it immediately appears
     * in the device Gallery. Uses zero-permission scoped MediaStore on Android 10+ and
     * MediaScannerConnection on Android 7-9.
     */
    suspend fun saveCropToGallery(
        bookTitle: String,
        unitIndex: Int,
        bitmap: Bitmap
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val safeTitle = bookTitle
                .trim()
                .replace(SAFE_GALLERY_NAME_REGEX, "_")
                .trim('_')
                .take(40)
                .ifBlank { "Folium" }
            val fileName = "${safeTitle}_p${unitIndex + 1}_${System.currentTimeMillis()}.png"

            val working = if (bitmap.hasAlpha()) {
                val opaque = Bitmap.createBitmap(bitmap.width.coerceAtLeast(1), bitmap.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                val canvas = Canvas(opaque)
                canvas.drawColor(Color.WHITE)
                canvas.drawBitmap(bitmap, 0f, 0f, null)
                opaque
            } else {
                bitmap
            }

            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val resolver = context.contentResolver
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Folium")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                        ?: return@runCatching false
                    var written = false
                    try {
                        resolver.openOutputStream(uri)?.use { out ->
                            written = working.compress(Bitmap.CompressFormat.PNG, 100, out)
                        }
                        if (!written) {
                            resolver.delete(uri, null, null)
                            return@runCatching false
                        }
                        val publish = ContentValues().apply {
                            put(MediaStore.Images.Media.IS_PENDING, 0)
                        }
                        resolver.update(uri, publish, null, null)
                        true
                    } catch (e: Throwable) {
                        runCatching { resolver.delete(uri, null, null) }
                        false
                    }
                } else {
                    @Suppress("DEPRECATION")
                    val picturesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
                    val foliumDir = File(picturesDir, "Folium").apply { mkdirs() }
                    val outFile = File(foliumDir, fileName)
                    val written = FileOutputStream(outFile).use { out ->
                        working.compress(Bitmap.CompressFormat.PNG, 100, out)
                    }
                    if (!written || !outFile.exists() || outFile.length() <= 0L) {
                        return@runCatching false
                    }
                    MediaScannerConnection.scanFile(
                        context,
                        arrayOf(outFile.absolutePath),
                        arrayOf("image/png"),
                        null
                    )
                    true
                }
            } finally {
                if (working !== bitmap && !working.isRecycled) {
                    working.recycle()
                }
            }
        }.getOrDefault(false)
    }

    suspend fun addAnnotation(
        bookId: Long,
        unitIndex: Int,
        unitLabel: String,
        selectedText: String,
        note: String,
        toneId: String,
        imagePath: String? = null,
        kind: AnnotationKind = AnnotationKind.NOTE
    ) {
        val book = dao.getBookById(bookId)
        dao.insertAnnotation(
            AnnotationEntity(
                bookId = bookId,
                unitIndex = unitIndex,
                unitLabel = unitLabel,
                selectedText = selectedText.trim(),
                note = note.trim(),
                toneId = toneId,
                imagePath = imagePath,
                kind = kind.id,
                bookTitle = book?.title.orEmpty(),
                bookFormat = book?.format ?: DocumentFormat.PDF.name,
                librarySection = book?.librarySection ?: LibrarySection.BOOKS.id
            )
        )
        syncBackupToFoliumFolder()
    }

    suspend fun updateAnnotation(annotation: AnnotationEntity) {
        dao.updateAnnotation(annotation.copy(updatedAt = System.currentTimeMillis()))
        syncBackupToFoliumFolder()
    }

    suspend fun deleteAnnotation(annotationId: Long) {
        dao.getAnnotationById(annotationId)?.imagePath?.let { path ->
            runCatching { File(path).delete() }
        }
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

    suspend fun getPdfPageText(bookId: Long, pageIndex: Int): List<String>? = withContext(Dispatchers.IO) {
        val json = dao.getPdfPageText(bookId, pageIndex) ?: return@withContext null
        runCatching {
            org.json.JSONArray(json).let { arr ->
                List(arr.length()) { arr.optString(it) }
            }
        }.getOrNull()
    }

    suspend fun savePdfPageTexts(bookId: Long, pages: Map<Int, List<String>>) = withContext(Dispatchers.IO) {
        if (pages.isEmpty()) return@withContext
        val entities = pages.map { (pageIdx, paragraphs) ->
            val jsonArr = org.json.JSONArray(paragraphs).toString()
            PdfPageTextEntity(
                bookId = bookId,
                pageIndex = pageIdx,
                textJson = jsonArr
            )
        }
        dao.insertPdfPageTexts(entities)
    }

    suspend fun getPdfIndexedPageCount(bookId: Long): Int = withContext(Dispatchers.IO) {
        dao.getPdfIndexedPageCount(bookId)
    }

    /**
     * Triggers serialized background extraction of every PDF page into Room (`pdf_page_texts`)
     * right after import (or once for legacy unindexed books). Safe to call repeatedly:
     * deduplicated per [bookId] and serialized inside [PdfEngine.extractAllPagesTextChunked].
     */
    fun schedulePdfTextIndexing(bookId: Long, file: File, expectedPageCount: Int = 1) {
        if (bookId <= 0L || !file.exists()) return
        if (!inFlightPdfIndexIds.add(bookId)) return
        pdfIndexScope.launch {
            try {
                val indexedCount = dao.getPdfIndexedPageCount(bookId)
                if (indexedCount >= expectedPageCount.coerceAtLeast(1)) return@launch
                PdfEngine.extractAllPagesTextChunked(
                    context = context,
                    file = file
                ) { chunk ->
                    savePdfPageTexts(bookId, chunk)
                }
            } catch (_: Throwable) {
                // Background indexing is best-effort; page rendering never depends on it.
            } finally {
                inFlightPdfIndexIds.remove(bookId)
            }
        }
    }
}
