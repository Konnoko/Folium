package com.example.ui.reader

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.FolioDatabase
import com.example.data.local.FolioRepository
import com.example.data.local.PreferencesRepository
import com.example.data.model.AnnotationEntity
import com.example.data.model.AnnotationKind
import com.example.data.model.AppLanguage
import com.example.data.model.BookEntity
import com.example.data.model.DocumentFormat
import com.example.data.model.LibrarySection
import com.example.data.model.ReaderPreferences
import com.example.data.model.ReadingTheme
import com.example.data.model.TapZoneConfig
import com.example.data.model.TranslatorPreference
import com.example.reader.ActiveTextSelection
import com.example.reader.CbzEngine
import com.example.reader.EpubBook
import com.example.reader.EpubEngine
import com.example.reader.ExternalDocumentBridge
import com.example.reader.ExternalPreviewDoc
import com.example.reader.MangaSeriesTarget
import com.example.reader.PdfEngine
import com.example.reader.SelectionGranularity
import com.example.reader.TextSelectionHelper
import android.os.SystemClock
import android.util.LruCache
import com.example.util.FoliumPerfMonitor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

enum class PdfViewMode {
    PAGE,
    TEXT
}

data class PanelCropSaveResult(
    val savedInLibrary: Boolean,
    val savedToGallery: Boolean
)

data class ReaderUiState(
    val book: BookEntity? = null,
    val annotations: List<AnnotationEntity> = emptyList(),
    val currentUnit: Int = 0,
    val totalUnits: Int = 1,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    // EPUB state
    val epubBook: EpubBook? = null,
    // PDF state
    val pdfViewMode: PdfViewMode = PdfViewMode.PAGE,
    val pdfBitmap: Bitmap? = null,
    val pdfPageParagraphs: List<String> = emptyList(),
    val isPdfPageLoading: Boolean = false,
    // CBZ state
    val cbzBitmap: Bitmap? = null,
    val isCbzPageLoading: Boolean = false,
    // Selection state
    val activeSelection: ActiveTextSelection? = null,
    val editingAnnotation: AnnotationEntity? = null,
    val showAnnotationEditor: Boolean = false,
    val draftAnnotationText: String = "",
    val draftAnnotationNote: String = "",
    val statusMessage: String? = null,
    // External unimported preview state
    val isExternalUnsaved: Boolean = false,
    val externalDisplayBaseName: String = "",
    val externalFormat: DocumentFormat? = null,
    val existingMangaTargets: List<MangaSeriesTarget> = emptyList(),
    val isSavingExternal: Boolean = false
)

class ReaderViewModel(
    application: Application,
    private val bookId: Long,
    private val repository: FolioRepository,
    private val preferencesRepository: PreferencesRepository,
    private val initialUnit: Int = -1,
    private val externalToken: String? = null
) : AndroidViewModel(application) {

    private val _state = MutableStateFlow(ReaderUiState())
    val uiState: StateFlow<ReaderUiState> = _state.asStateFlow()

    val preferences: StateFlow<ReaderPreferences> = preferencesRepository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ReaderPreferences())

    private var documentLoaded = false
    private var activeExternalDoc: ExternalPreviewDoc? = null
    private var activeDocumentFile: File? = null
    private var activeDocumentFormat: DocumentFormat? = null
    private var externalWasPromoted = false
    private var pageRenderJob: Job? = null
    private var pdfTextJob: Job? = null
    private var pdfPrefetchJob: Job? = null
    private val pdfTextCache = LruCache<Int, List<String>>(64)
    private var pdfViewportWidthPx: Int = PdfEngine.DEFAULT_TARGET_WIDTH_PX
    private var pdfIsZoomed: Boolean = false

    private fun currentPdfRenderWidthPx(): Int =
        PdfEngine.normalizeTargetWidthPx(
            rawWidthPx = if (pdfIsZoomed) (pdfViewportWidthPx * 1.6f).toInt() else pdfViewportWidthPx,
            isZoomed = pdfIsZoomed
        )

    private fun basePdfRenderWidthPx(): Int =
        PdfEngine.normalizeTargetWidthPx(rawWidthPx = pdfViewportWidthPx, isZoomed = false)

    private val isExternalPreview: Boolean
        get() = !externalToken.isNullOrBlank() && bookId < 0L

    init {
        if (isExternalPreview) {
            val preview = ExternalDocumentBridge.get(externalToken!!)
            if (preview == null) {
                _state.value = _state.value.copy(
                    isLoading = false,
                    errorMessage = "El archivo externo ya no está disponible."
                )
            } else {
                activeExternalDoc = preview
                val baseName = ExternalDocumentBridge.cleanDisplayBaseName(preview.displayName, preview.format)
                val tempBook = BookEntity(
                    id = -1L,
                    title = baseName,
                    author = if (preview.format == DocumentFormat.CBZ) "Archivo CBZ" else "Vista externa",
                    format = preview.format.name,
                    librarySection = if (preview.format == DocumentFormat.CBZ) {
                        LibrarySection.MANGA.id
                    } else {
                        LibrarySection.BOOKS.id
                    },
                    localPath = preview.tempFile.absolutePath,
                    totalUnits = 1,
                    currentUnit = 0
                )
                _state.value = _state.value.copy(
                    book = tempBook,
                    isExternalUnsaved = true,
                    externalDisplayBaseName = baseName,
                    externalFormat = preview.format
                )
                documentLoaded = true
                loadDocumentContent(tempBook, isTemporary = true)
            }
        } else {
            viewModelScope.launch {
                combine(
                    repository.observeBook(bookId),
                    repository.observeAnnotationsForBook(bookId)
                ) { book, annotations -> book to annotations }
                    .collect { (book, annotations) ->
                        if (book == null) {
                            _state.value = _state.value.copy(
                                isLoading = false,
                                errorMessage = "No se encontró el documento."
                            )
                            return@collect
                        }

                        _state.value = _state.value.copy(
                            book = book,
                            annotations = annotations
                        )

                        if (!documentLoaded) {
                            documentLoaded = true
                            loadDocumentContent(book, isTemporary = false)
                        }
                    }
            }
        }
    }

    private fun loadDocumentContent(book: BookEntity, isTemporary: Boolean) {
        viewModelScope.launch {
            val file = File(book.localPath)
            if (!file.exists()) {
                _state.value = _state.value.copy(
                    isLoading = false,
                    errorMessage = "El archivo local ya no existe."
                )
                return@launch
            }

            when (book.documentFormat) {
                DocumentFormat.EPUB -> {
                    runCatching { EpubEngine.loadBook(file) }
                        .onSuccess { epub ->
                            val total = epub.chapters.size.coerceAtLeast(1)
                            val target = if (initialUnit >= 0) initialUnit else book.currentUnit
                            val safeIndex = target.coerceIn(0, total - 1)
                            if (!isTemporary && total != book.totalUnits) {
                                repository.updateBookTotalUnits(book.id, total)
                            }
                            _state.value = _state.value.copy(
                                isLoading = false,
                                epubBook = epub,
                                currentUnit = safeIndex,
                                totalUnits = total,
                                errorMessage = null
                            )
                            if (!isTemporary) {
                                repository.updateBookProgress(book.id, safeIndex)
                            }
                        }
                        .onFailure { err ->
                            _state.value = _state.value.copy(
                                isLoading = false,
                                errorMessage = "Error al leer el EPUB: ${err.message}"
                            )
                        }
                }
                DocumentFormat.PDF -> {
                    activeDocumentFile = file
                    activeDocumentFormat = DocumentFormat.PDF
                    runCatching { PdfEngine.getPageCount(file) }
                        .onSuccess { total ->
                            val target = if (initialUnit >= 0) initialUnit else book.currentUnit
                            val safePage = target.coerceIn(0, total - 1)
                            if (!isTemporary && total != book.totalUnits) {
                                repository.updateBookTotalUnits(book.id, total)
                            }
                            _state.value = _state.value.copy(
                                isLoading = false,
                                currentUnit = safePage,
                                totalUnits = total,
                                errorMessage = null
                            )
                            PdfEngine.notifyUserPageTurn(safePage)
                            loadPdfPage(file, safePage)
                            if (!isTemporary) {
                                repository.updateBookProgress(book.id, safePage)
                                repository.schedulePdfTextIndexing(book.id, file, expectedPageCount = total)
                            }
                        }
                        .onFailure { err ->
                            _state.value = _state.value.copy(
                                isLoading = false,
                                errorMessage = "Error al abrir el PDF: ${err.message}"
                            )
                        }
                }
                DocumentFormat.CBZ -> {
                    activeDocumentFile = file
                    activeDocumentFormat = DocumentFormat.CBZ
                    runCatching { CbzEngine.extractMetadata(file) }
                        .onSuccess { meta ->
                            val total = meta.pageCount.coerceAtLeast(1)
                            val target = if (initialUnit >= 0) initialUnit else book.currentUnit
                            val safePage = target.coerceIn(0, total - 1)
                            if (!isTemporary && total != book.totalUnits) {
                                repository.updateBookTotalUnits(book.id, total)
                            }
                            _state.value = _state.value.copy(
                                isLoading = false,
                                currentUnit = safePage,
                                totalUnits = total,
                                errorMessage = null
                            )
                            loadCbzPage(file, safePage)
                            if (!isTemporary) {
                                repository.updateBookProgress(book.id, safePage)
                            }
                        }
                        .onFailure { err ->
                            _state.value = _state.value.copy(
                                isLoading = false,
                                errorMessage = "Error al abrir el CBZ: ${err.message}"
                            )
                        }
                }
            }
        }
    }

    fun updatePdfViewportWidth(widthPx: Int) {
        if (widthPx <= 0) return
        val previousNormalBucket = basePdfRenderWidthPx()
        pdfViewportWidthPx = widthPx
        val newNormalBucket = basePdfRenderWidthPx()
        if (newNormalBucket == previousNormalBucket) return
        val file = activeDocumentFile ?: return
        if (activeDocumentFormat != DocumentFormat.PDF || pdfIsZoomed) return
        val pageIndex = _state.value.currentUnit
        val cached = PdfEngine.getCachedPage(file, pageIndex, newNormalBucket)
        if (cached != null) {
            _state.value = _state.value.copy(pdfBitmap = cached)
            schedulePdfPrefetch(file, pageIndex, _state.value.totalUnits)
            return
        }
        // Only refresh silently once a PDF is actively displayed to avoid duplicate startup renders.
        if (_state.value.pdfBitmap != null && !_state.value.isPdfPageLoading) {
            refreshPdfBitmapSilently(file, pageIndex, newNormalBucket, zoomed = false)
        }
    }

    fun updatePdfZoomScale(scale: Float) {
        if (activeDocumentFormat != DocumentFormat.PDF) return
        val shouldZoom = scale >= 1.45f
        if (shouldZoom == pdfIsZoomed) return
        pdfIsZoomed = shouldZoom
        val file = activeDocumentFile ?: return
        val pageIndex = _state.value.currentUnit
        val targetWidth = currentPdfRenderWidthPx()
        val cached = PdfEngine.getCachedPage(file, pageIndex, targetWidth)
        if (cached != null) {
            _state.value = _state.value.copy(pdfBitmap = cached)
            return
        }
        if (shouldZoom && _state.value.pdfBitmap != null) {
            refreshPdfBitmapSilently(file, pageIndex, targetWidth, zoomed = true)
        }
    }

    private fun refreshPdfBitmapSilently(file: File, pageIndex: Int, targetWidthPx: Int, zoomed: Boolean) {
        pageRenderJob?.cancel()
        pageRenderJob = viewModelScope.launch {
            val bitmap = PdfEngine.renderPageBitmap(
                file = file,
                pageIndex = pageIndex,
                targetWidthPx = targetWidthPx,
                isZoomed = zoomed
            )
            if (_state.value.currentUnit != pageIndex || bitmap == null) return@launch
            _state.value = _state.value.copy(pdfBitmap = bitmap)
            if (!zoomed) {
                schedulePdfPrefetch(file, pageIndex, _state.value.totalUnits)
            }
        }
    }

    private fun loadPdfPage(file: File, pageIndex: Int) {
        pageRenderJob?.cancel()
        pdfTextJob?.cancel()
        val total = _state.value.totalUnits
        val targetWidth = currentPdfRenderWidthPx()
        val cachedText = pdfTextCache.get(pageIndex)
        val cachedBitmap = PdfEngine.getCachedPage(file, pageIndex, targetWidth)

        if (cachedBitmap != null) {
            _state.value = _state.value.copy(
                pdfBitmap = cachedBitmap,
                pdfPageParagraphs = cachedText ?: emptyList(),
                isPdfPageLoading = false,
                activeSelection = null
            )
            FoliumPerfMonitor.logPdfPageTurn(pageIndex, total, durationMs = 0L, cacheHit = true)
            schedulePdfPrefetch(file, pageIndex, total)
            if (cachedText == null) {
                loadPdfPageTextAsync(
                    file = file,
                    pageIndex = pageIndex,
                    allowPdfBoxFallback = _state.value.pdfViewMode == PdfViewMode.TEXT
                )
            }
            return
        }

        // Uncached page: render bitmap immediately via PdfRenderer — NEVER block on PDFBox!
        val startMs = SystemClock.elapsedRealtime()
        _state.value = _state.value.copy(
            isPdfPageLoading = true,
            pdfPageParagraphs = cachedText ?: emptyList(),
            activeSelection = null
        )
        pageRenderJob = viewModelScope.launch {
            val bitmap = PdfEngine.renderPageBitmap(
                file = file,
                pageIndex = pageIndex,
                targetWidthPx = targetWidth,
                isZoomed = pdfIsZoomed
            )
            if (_state.value.currentUnit != pageIndex) return@launch
            val durationMs = SystemClock.elapsedRealtime() - startMs
            FoliumPerfMonitor.logPdfPageTurn(pageIndex, total, durationMs = durationMs, cacheHit = false)
            _state.value = _state.value.copy(
                pdfBitmap = bitmap ?: _state.value.pdfBitmap,
                isPdfPageLoading = false,
                statusMessage = if (bitmap == null) "No se pudo renderizar la página ${pageIndex + 1}." else _state.value.statusMessage
            )
            schedulePdfPrefetch(file, pageIndex, total)
        }

        if (cachedText == null) {
            loadPdfPageTextAsync(
                file = file,
                pageIndex = pageIndex,
                allowPdfBoxFallback = _state.value.pdfViewMode == PdfViewMode.TEXT
            )
        }
    }

    private fun loadPdfPageTextAsync(
        file: File,
        pageIndex: Int,
        allowPdfBoxFallback: Boolean
    ) {
        pdfTextJob?.cancel()
        val currentBookId = _state.value.book?.id ?: -1L
        pdfTextJob = viewModelScope.launch(Dispatchers.IO) {
            pdfTextCache.get(pageIndex)?.let { mem ->
                if (_state.value.currentUnit == pageIndex) {
                    _state.value = _state.value.copy(pdfPageParagraphs = mem)
                }
                return@launch
            }
            if (currentBookId > 0L) {
                repository.getPdfPageText(currentBookId, pageIndex)?.let { roomText ->
                    pdfTextCache.put(pageIndex, roomText)
                    if (_state.value.currentUnit == pageIndex) {
                        _state.value = _state.value.copy(pdfPageParagraphs = roomText)
                    }
                    return@launch
                }
            }
            if (!allowPdfBoxFallback) return@launch

            val extracted = PdfEngine.extractPageText(getApplication(), file, pageIndex)
            pdfTextCache.put(pageIndex, extracted)
            if (currentBookId > 0L) {
                repository.savePdfPageTexts(currentBookId, mapOf(pageIndex to extracted))
            }
            if (_state.value.currentUnit == pageIndex) {
                _state.value = _state.value.copy(pdfPageParagraphs = extracted)
            }
        }
    }

    private fun schedulePdfPrefetch(file: File, currentPage: Int, totalPages: Int) {
        pdfPrefetchJob?.cancel()
        val prefetchWidth = basePdfRenderWidthPx()
        pdfPrefetchJob = viewModelScope.launch(Dispatchers.IO) {
            // Brief debounce avoids wasting native PdfRenderer work while flipping rapidly.
            delay(25L)
            val targets = listOf(currentPage + 1, currentPage + 2, currentPage - 1)
                .filter { it in 0 until totalPages }
            for (target in targets) {
                PdfEngine.preloadPage(
                    file = file,
                    pageIndex = target,
                    targetWidthPx = prefetchWidth,
                    priorityForPage = currentPage
                )
            }
        }
    }

    private var cbzPrefetchJob: Job? = null

    private fun loadCbzPage(file: File, pageIndex: Int) {
        pageRenderJob?.cancel()
        val total = _state.value.totalUnits
        val cached = CbzEngine.getCachedPage(file, pageIndex)
        if (cached != null) {
            _state.value = _state.value.copy(
                cbzBitmap = cached,
                isCbzPageLoading = false,
                activeSelection = null
            )
            scheduleCbzPrefetch(file, pageIndex, total)
            return
        }

        pageRenderJob = viewModelScope.launch {
            _state.value = _state.value.copy(isCbzPageLoading = true, activeSelection = null)
            val bitmap = CbzEngine.renderPageBitmap(file, pageIndex)
            _state.value = _state.value.copy(
                cbzBitmap = bitmap,
                isCbzPageLoading = false
            )
            scheduleCbzPrefetch(file, pageIndex, total)
        }
    }

    private fun scheduleCbzPrefetch(file: File, currentPage: Int, totalPages: Int) {
        cbzPrefetchJob?.cancel()
        cbzPrefetchJob = viewModelScope.launch {
            val targets = listOf(currentPage + 1, currentPage - 1, currentPage + 2)
                .filter { it in 0 until totalPages }
            for (target in targets) {
                CbzEngine.preloadPage(file, target)
            }
        }
    }

    fun goToUnit(unitIndex: Int) {
        val current = _state.value
        val book = current.book ?: return
        val clamped = unitIndex.coerceIn(0, (current.totalUnits - 1).coerceAtLeast(0))
        _state.value = current.copy(
            currentUnit = clamped,
            activeSelection = null
        )
        if (!isExternalPreview) {
            viewModelScope.launch {
                repository.updateBookProgress(book.id, clamped)
            }
        }
        when (book.documentFormat) {
            DocumentFormat.PDF -> {
                pdfIsZoomed = false
                PdfEngine.notifyUserPageTurn(clamped)
                loadPdfPage(File(book.localPath), clamped)
            }
            DocumentFormat.CBZ -> loadCbzPage(File(book.localPath), clamped)
            DocumentFormat.EPUB -> Unit
        }
    }

    fun nextUnit() = goToUnit(_state.value.currentUnit + 1)

    fun previousUnit() = goToUnit(_state.value.currentUnit - 1)

    fun togglePdfViewMode() {
        val next = if (_state.value.pdfViewMode == PdfViewMode.PAGE) PdfViewMode.TEXT else PdfViewMode.PAGE
        setPdfViewMode(next)
    }

    fun setPdfViewMode(mode: PdfViewMode) {
        _state.value = _state.value.copy(pdfViewMode = mode, activeSelection = null)
        if (mode == PdfViewMode.TEXT && _state.value.pdfPageParagraphs.isEmpty()) {
            val file = activeDocumentFile ?: return
            loadPdfPageTextAsync(
                file = file,
                pageIndex = _state.value.currentUnit,
                allowPdfBoxFallback = true
            )
        }
    }

    fun selectAtOffset(
        blockIndex: Int,
        blockText: String,
        offset: Int,
        granularity: SelectionGranularity
    ) {
        val range = when (granularity) {
            SelectionGranularity.WORD -> TextSelectionHelper.extractWordRange(blockText, offset)
            SelectionGranularity.SENTENCE -> TextSelectionHelper.extractSentenceRange(blockText, offset)
            SelectionGranularity.CUSTOM -> TextSelectionHelper.extractWordRange(blockText, offset)
        } ?: return

        _state.value = _state.value.copy(
            activeSelection = ActiveTextSelection(
                blockIndex = blockIndex,
                fullBlockText = blockText,
                range = range,
                granularity = granularity
            )
        )
    }

    fun setSelectionGranularity(granularity: SelectionGranularity) {
        val currentSel = _state.value.activeSelection ?: return
        val midOffset = (currentSel.range.first + currentSel.range.last) / 2
        val newRange = when (granularity) {
            SelectionGranularity.WORD ->
                TextSelectionHelper.extractWordRange(currentSel.fullBlockText, midOffset)
            SelectionGranularity.SENTENCE ->
                TextSelectionHelper.extractSentenceRange(currentSel.fullBlockText, midOffset)
            SelectionGranularity.CUSTOM -> currentSel.range
        } ?: currentSel.range

        _state.value = _state.value.copy(
            activeSelection = currentSel.copy(
                range = newRange,
                granularity = granularity
            )
        )
    }

    fun expandSelectionLeft() {
        val sel = _state.value.activeSelection ?: return
        val newRange = TextSelectionHelper.expandByOneWordLeft(sel.fullBlockText, sel.range)
        if (newRange == sel.range) return
        _state.value = _state.value.copy(
            activeSelection = sel.copy(range = newRange, granularity = SelectionGranularity.CUSTOM)
        )
    }

    fun expandSelectionRight() {
        val sel = _state.value.activeSelection ?: return
        val newRange = TextSelectionHelper.expandByOneWordRight(sel.fullBlockText, sel.range)
        if (newRange == sel.range) return
        _state.value = _state.value.copy(
            activeSelection = sel.copy(range = newRange, granularity = SelectionGranularity.CUSTOM)
        )
    }

    fun shrinkSelectionLeft() {
        val sel = _state.value.activeSelection ?: return
        val newRange = TextSelectionHelper.shrinkByOneWordLeft(sel.fullBlockText, sel.range)
        if (newRange == sel.range) return
        _state.value = _state.value.copy(
            activeSelection = sel.copy(range = newRange, granularity = SelectionGranularity.CUSTOM)
        )
    }

    fun shrinkSelectionRight() {
        val sel = _state.value.activeSelection ?: return
        val newRange = TextSelectionHelper.shrinkByOneWordRight(sel.fullBlockText, sel.range)
        if (newRange == sel.range) return
        _state.value = _state.value.copy(
            activeSelection = sel.copy(range = newRange, granularity = SelectionGranularity.CUSTOM)
        )
    }

    fun updateSelectionRange(blockIndex: Int, blockText: String, newRange: IntRange) {
        if (blockText.isEmpty()) return
        val start = newRange.first.coerceIn(0, blockText.lastIndex)
        val end = newRange.last.coerceIn(start, blockText.lastIndex)
        val clamped = start..end
        val current = _state.value.activeSelection
        if (current != null && current.blockIndex == blockIndex && current.range == clamped) return
        _state.value = _state.value.copy(
            activeSelection = ActiveTextSelection(
                blockIndex = blockIndex,
                fullBlockText = blockText,
                range = clamped,
                granularity = SelectionGranularity.CUSTOM
            )
        )
    }

    fun selectExternalText(rawText: String) {
        val clean = rawText.trim()
        if (clean.isBlank()) return
        _state.value = _state.value.copy(
            activeSelection = ActiveTextSelection(
                blockIndex = -1,
                fullBlockText = clean,
                range = 0..clean.lastIndex,
                granularity = SelectionGranularity.CUSTOM
            )
        )
    }

    fun clearSelection() {
        _state.value = _state.value.copy(activeSelection = null)
    }

    fun openAnnotationEditorForSelection() {
        val selected = _state.value.activeSelection?.selectedText.orEmpty().trim()
        _state.value = _state.value.copy(
            editingAnnotation = null,
            draftAnnotationText = selected,
            draftAnnotationNote = "",
            showAnnotationEditor = true
        )
    }

    fun openAnnotationEditorWithText(text: String) {
        _state.value = _state.value.copy(
            editingAnnotation = null,
            draftAnnotationText = text.trim(),
            draftAnnotationNote = "",
            showAnnotationEditor = true
        )
    }

    fun openAnnotationEditorWithQuoteAndNote(quote: String, note: String) {
        _state.value = _state.value.copy(
            editingAnnotation = null,
            draftAnnotationText = quote.trim(),
            draftAnnotationNote = note.trim(),
            showAnnotationEditor = true
        )
    }

    fun openNewPageNoteEditor() {
        val unitLabel = currentUnitLabel()
        _state.value = _state.value.copy(
            editingAnnotation = null,
            draftAnnotationText = "Nota de $unitLabel",
            draftAnnotationNote = "",
            showAnnotationEditor = true
        )
    }

    fun openEditAnnotation(annotation: AnnotationEntity) {
        _state.value = _state.value.copy(
            editingAnnotation = annotation,
            draftAnnotationText = annotation.selectedText,
            draftAnnotationNote = annotation.note,
            showAnnotationEditor = true
        )
    }

    fun closeAnnotationEditor() {
        _state.value = _state.value.copy(
            showAnnotationEditor = false,
            editingAnnotation = null,
            draftAnnotationNote = ""
        )
    }

    fun saveAnnotation(selectedText: String, note: String, toneId: String) {
        val current = _state.value
        val book = current.book ?: return
        if (current.isExternalUnsaved || book.id < 0L) return
        viewModelScope.launch {
            val editing = current.editingAnnotation
            if (editing != null) {
                repository.updateAnnotation(
                    editing.copy(
                        selectedText = selectedText.trim(),
                        note = note.trim(),
                        toneId = toneId
                    )
                )
            } else {
                repository.addAnnotation(
                    bookId = book.id,
                    unitIndex = current.currentUnit,
                    unitLabel = currentUnitLabel(),
                    selectedText = selectedText,
                    note = note,
                    toneId = toneId
                )
            }
            _state.value = _state.value.copy(
                showAnnotationEditor = false,
                editingAnnotation = null,
                activeSelection = null,
                statusMessage = "Anotación guardada"
            )
        }
    }

    fun quickHighlightSelection(toneId: String, statusMessage: String) {
        val current = _state.value
        val book = current.book ?: return
        val selected = current.activeSelection?.selectedText.orEmpty().trim()
        if (selected.isEmpty() || current.isExternalUnsaved || book.id < 0L) return
        viewModelScope.launch {
            repository.addAnnotation(
                bookId = book.id,
                unitIndex = current.currentUnit,
                unitLabel = currentUnitLabel(),
                selectedText = selected,
                note = "",
                toneId = toneId
            )
            _state.value = _state.value.copy(
                activeSelection = null,
                statusMessage = statusMessage
            )
        }
    }

    fun saveQuickTranslation(
        selectedText: String,
        translation: String,
        toneId: String,
        statusMessage: String
    ) {
        val current = _state.value
        val book = current.book ?: return
        val quote = selectedText.trim()
        val note = translation.trim()
        if (quote.isEmpty() || note.isEmpty() || current.isExternalUnsaved || book.id < 0L) return
        viewModelScope.launch {
            repository.addAnnotation(
                bookId = book.id,
                unitIndex = current.currentUnit,
                unitLabel = currentUnitLabel(),
                selectedText = quote,
                note = note,
                toneId = toneId,
                kind = AnnotationKind.NOTE
            )
            _state.value = _state.value.copy(
                activeSelection = null,
                statusMessage = statusMessage
            )
        }
    }

    fun deleteAnnotation(annotationId: Long) {
        viewModelScope.launch {
            repository.deleteAnnotation(annotationId)
            _state.value = _state.value.copy(
                showAnnotationEditor = false,
                editingAnnotation = null,
                statusMessage = "Anotación eliminada"
            )
        }
    }

    suspend fun saveTranslatedPanelFavorite(
        unitIndex: Int,
        panelBitmap: Bitmap,
        translatedText: String,
        note: String = "",
        toneId: String = "sage"
    ): Boolean {
        val book = _state.value.book ?: return false
        if (_state.value.isExternalUnsaved || book.id < 0L) return false
        val cleanText = translatedText.trim()
        if (cleanText.isEmpty()) return false
        val cropPath = repository.savePanelCropFile(book.id, unitIndex, panelBitmap) ?: return false
        val unitLabel = if (book.documentFormat == DocumentFormat.EPUB) {
            "Cap. ${unitIndex + 1}"
        } else {
            "Pág. ${unitIndex + 1}"
        }
        val resolvedKind = if (book.section == LibrarySection.MANGA || book.documentFormat == DocumentFormat.CBZ) {
            AnnotationKind.TRANSLATION
        } else {
            AnnotationKind.NOTE
        }
        repository.addAnnotation(
            bookId = book.id,
            unitIndex = unitIndex,
            unitLabel = unitLabel,
            selectedText = cleanText,
            note = note,
            toneId = toneId,
            imagePath = cropPath,
            kind = resolvedKind
        )
        return true
    }

    suspend fun savePanelCropOnly(
        unitIndex: Int,
        panelBitmap: Bitmap,
        note: String = "",
        toneId: String = "sand",
        exportToGallery: Boolean = true
    ): PanelCropSaveResult {
        val book = _state.value.book ?: return PanelCropSaveResult(false, false)
        if (_state.value.isExternalUnsaved || book.id < 0L) {
            return PanelCropSaveResult(false, false)
        }
        val cropPath = repository.savePanelCropFile(book.id, unitIndex, panelBitmap)
            ?: return PanelCropSaveResult(false, false)
        val unitLabel = if (book.documentFormat == DocumentFormat.EPUB) {
            "Cap. ${unitIndex + 1}"
        } else {
            "Pág. ${unitIndex + 1}"
        }
        repository.addAnnotation(
            bookId = book.id,
            unitIndex = unitIndex,
            unitLabel = unitLabel,
            selectedText = "",
            note = note,
            toneId = toneId,
            imagePath = cropPath,
            kind = AnnotationKind.CROP
        )
        val savedToGallery = if (exportToGallery) {
            repository.saveCropToGallery(
                bookTitle = book.title,
                unitIndex = unitIndex,
                bitmap = panelBitmap
            )
        } else {
            false
        }
        return PanelCropSaveResult(savedInLibrary = true, savedToGallery = savedToGallery)
    }

    fun currentUnitLabel(): String {
        val state = _state.value
        val book = state.book ?: return ""
        return if (book.documentFormat == DocumentFormat.PDF || book.documentFormat == DocumentFormat.CBZ) {
            "Pág. ${state.currentUnit + 1}"
        } else {
            "Cap. ${state.currentUnit + 1}"
        }
    }

    fun toggleFavorite() {
        val book = _state.value.book ?: return
        if (_state.value.isExternalUnsaved || book.id < 0L) return
        viewModelScope.launch {
            repository.toggleFavorite(book.id, !book.isFavorite)
        }
    }

    fun loadExistingMangaTargets() {
        viewModelScope.launch {
            val targets = repository.getExistingMangaSeriesTargets()
            _state.value = _state.value.copy(existingMangaTargets = targets)
        }
    }

    fun saveExternalToLibrary(
        renamedBaseName: String,
        section: LibrarySection,
        attachToSeriesName: String?,
        onSaved: (Long, Int) -> Unit,
        onError: (String) -> Unit
    ) {
        val preview = activeExternalDoc ?: run {
            onError("El archivo externo ya no está disponible.")
            return
        }
        if (_state.value.isSavingExternal) return

        val resumeUnit = _state.value.currentUnit
        _state.value = _state.value.copy(isSavingExternal = true)
        viewModelScope.launch {
            val result = repository.saveExternalDocumentToFolium(
                previewDoc = preview,
                renamedBaseName = renamedBaseName,
                targetSection = section,
                attachToSeriesName = attachToSeriesName
            )
            result.onSuccess { savedBook ->
                runCatching { repository.updateBookProgress(savedBook.id, resumeUnit) }
                externalWasPromoted = true
                externalToken?.let { ExternalDocumentBridge.remove(it) }
                runCatching { preview.tempFile.delete() }
                _state.value = _state.value.copy(
                    isSavingExternal = false,
                    isExternalUnsaved = false
                )
                onSaved(savedBook.id, resumeUnit)
            }.onFailure { err ->
                _state.value = _state.value.copy(isSavingExternal = false)
                onError(err.message ?: "No se pudo guardar el archivo en Folium.")
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        pageRenderJob?.cancel()
        pdfTextJob?.cancel()
        pdfPrefetchJob?.cancel()
        cbzPrefetchJob?.cancel()
        if (activeDocumentFormat == DocumentFormat.PDF) {
            PdfEngine.releaseActivePdf(activeDocumentFile)
        } else if (activeDocumentFormat == DocumentFormat.CBZ) {
            CbzEngine.releaseActiveZip()
        }
        if (isExternalPreview && !externalWasPromoted) {
            externalToken?.let { ExternalDocumentBridge.remove(it) }
            activeExternalDoc?.tempFile?.let { file ->
                runCatching { file.delete() }
            }
        }
    }

    fun setAppTheme(theme: com.example.data.model.AppTheme) {
        viewModelScope.launch {
            preferencesRepository.setAppTheme(theme)
        }
    }

    fun setReadingTheme(theme: ReadingTheme) {
        viewModelScope.launch {
            preferencesRepository.setReadingTheme(theme)
        }
    }

    fun cycleReadingTheme() {
        val next = when (preferences.value.readingTheme) {
            ReadingTheme.WHITE -> ReadingTheme.BLACK
            ReadingTheme.BLACK -> ReadingTheme.AMOLED
            ReadingTheme.AMOLED -> ReadingTheme.WHITE
        }
        setReadingTheme(next)
    }

    fun setPdfDarkFilter(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setPdfDarkFilter(enabled)
        }
    }

    fun setShowReaderOcrButton(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setShowReaderOcrButton(enabled)
        }
    }

    fun adjustFontSize(deltaSp: Float) {
        viewModelScope.launch {
            preferencesRepository.setFontSize(preferences.value.fontSizeSp + deltaSp)
        }
    }

    fun setLineHeight(multiplier: Float) {
        viewModelScope.launch {
            preferencesRepository.setLineHeightMultiplier(multiplier)
        }
    }

    fun setTranslatorPreference(pref: TranslatorPreference) {
        viewModelScope.launch {
            preferencesRepository.setTranslatorPreference(pref)
        }
    }

    fun setTapTurnPagesEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setTapTurnPagesEnabled(enabled)
        }
    }

    fun setTapZoneTransparency(percent: Float) {
        viewModelScope.launch {
            preferencesRepository.setTapZoneTransparency(percent)
        }
    }

    fun markTapZonesGuideSeen() {
        viewModelScope.launch {
            preferencesRepository.markTapZonesGuideSeen()
        }
    }

    fun saveTapZoneAndDismissGuide(config: TapZoneConfig) {
        viewModelScope.launch {
            preferencesRepository.setTapZoneConfig(config)
            preferencesRepository.markTapZonesGuideSeen()
        }
    }

    fun resetTapZonesGuide() {
        viewModelScope.launch {
            preferencesRepository.resetTapZonesGuide()
        }
    }

    fun markSelectionAdjustGuideSeen() {
        viewModelScope.launch {
            preferencesRepository.markSelectionAdjustGuideSeen()
        }
    }

    fun markTranslateSaveTipSeen() {
        viewModelScope.launch {
            preferencesRepository.markTranslateSaveTipSeen()
        }
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch {
            preferencesRepository.setAppLanguage(language)
            repository.syncStarterGuideLanguage(language)
            val book = _state.value.book
            if (book != null && book.isStarter && book.documentFormat == DocumentFormat.EPUB) {
                runCatching { EpubEngine.loadBook(File(book.localPath)) }
                    .onSuccess { epub ->
                        val total = epub.chapters.size.coerceAtLeast(1)
                        val clampedUnit = _state.value.currentUnit.coerceIn(0, total - 1)
                        _state.value = _state.value.copy(
                            epubBook = epub,
                            currentUnit = clampedUnit,
                            totalUnits = total
                        )
                    }
            }
        }
    }

    fun showStatus(message: String) {
        _state.value = _state.value.copy(statusMessage = message)
    }

    fun clearStatusMessage() {
        _state.value = _state.value.copy(statusMessage = null)
    }

    class Factory(
        private val application: Application,
        private val bookId: Long,
        private val initialUnit: Int = -1,
        private val externalToken: String? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val db = FolioDatabase.getInstance(application)
            val prefs = PreferencesRepository(application)
            val repo = FolioRepository(application, db.folioDao(), prefs)
            return ReaderViewModel(application, bookId, repo, prefs, initialUnit, externalToken) as T
        }
    }
}
