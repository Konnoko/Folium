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
import com.example.data.model.AppLanguage
import com.example.data.model.BookEntity
import com.example.data.model.DocumentFormat
import com.example.data.model.ReaderPreferences
import com.example.data.model.ReadingTheme
import com.example.data.model.TapZoneConfig
import com.example.data.model.TranslatorPreference
import com.example.reader.ActiveTextSelection
import com.example.reader.CbzEngine
import com.example.reader.EpubBook
import com.example.reader.EpubEngine
import com.example.reader.PdfEngine
import com.example.reader.SelectionGranularity
import com.example.reader.TextSelectionHelper
import kotlinx.coroutines.Job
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
    val statusMessage: String? = null
)

class ReaderViewModel(
    application: Application,
    private val bookId: Long,
    private val repository: FolioRepository,
    private val preferencesRepository: PreferencesRepository,
    private val initialUnit: Int = -1
) : AndroidViewModel(application) {

    private val _state = MutableStateFlow(ReaderUiState())
    val uiState: StateFlow<ReaderUiState> = _state.asStateFlow()

    val preferences: StateFlow<ReaderPreferences> = preferencesRepository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ReaderPreferences())

    private var documentLoaded = false
    private var pageRenderJob: Job? = null
    private val pdfTextCache = mutableMapOf<Int, List<String>>()

    init {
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
                        loadDocumentContent(book)
                    }
                }
        }
    }

    private fun loadDocumentContent(book: BookEntity) {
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
                            if (total != book.totalUnits) {
                                repository.updateBookTotalUnits(book.id, total)
                            }
                            _state.value = _state.value.copy(
                                isLoading = false,
                                epubBook = epub,
                                currentUnit = safeIndex,
                                totalUnits = total,
                                errorMessage = null
                            )
                            repository.updateBookProgress(book.id, safeIndex)
                        }
                        .onFailure { err ->
                            _state.value = _state.value.copy(
                                isLoading = false,
                                errorMessage = "Error al leer el EPUB: ${err.message}"
                            )
                        }
                }
                DocumentFormat.PDF -> {
                    runCatching { PdfEngine.extractMetadata(getApplication(), file) }
                        .onSuccess { meta ->
                            val total = meta.pageCount.coerceAtLeast(1)
                            val target = if (initialUnit >= 0) initialUnit else book.currentUnit
                            val safePage = target.coerceIn(0, total - 1)
                            if (total != book.totalUnits) {
                                repository.updateBookTotalUnits(book.id, total)
                            }
                            _state.value = _state.value.copy(
                                isLoading = false,
                                currentUnit = safePage,
                                totalUnits = total,
                                errorMessage = null
                            )
                            loadPdfPage(file, safePage)
                            repository.updateBookProgress(book.id, safePage)
                        }
                        .onFailure { err ->
                            _state.value = _state.value.copy(
                                isLoading = false,
                                errorMessage = "Error al abrir el PDF: ${err.message}"
                            )
                        }
                }
                DocumentFormat.CBZ -> {
                    runCatching { CbzEngine.extractMetadata(file) }
                        .onSuccess { meta ->
                            val total = meta.pageCount.coerceAtLeast(1)
                            val target = if (initialUnit >= 0) initialUnit else book.currentUnit
                            val safePage = target.coerceIn(0, total - 1)
                            if (total != book.totalUnits) {
                                repository.updateBookTotalUnits(book.id, total)
                            }
                            _state.value = _state.value.copy(
                                isLoading = false,
                                currentUnit = safePage,
                                totalUnits = total,
                                errorMessage = null
                            )
                            loadCbzPage(file, safePage)
                            repository.updateBookProgress(book.id, safePage)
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

    private fun loadPdfPage(file: File, pageIndex: Int) {
        pageRenderJob?.cancel()
        pageRenderJob = viewModelScope.launch {
            _state.value = _state.value.copy(isPdfPageLoading = true, activeSelection = null)
            val bitmap = PdfEngine.renderPageBitmap(file, pageIndex)
            val cachedText = pdfTextCache[pageIndex] ?: PdfEngine.extractPageText(
                getApplication(),
                file,
                pageIndex
            ).also { pdfTextCache[pageIndex] = it }

            _state.value = _state.value.copy(
                pdfBitmap = bitmap,
                pdfPageParagraphs = cachedText,
                isPdfPageLoading = false
            )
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
        viewModelScope.launch {
            repository.updateBookProgress(book.id, clamped)
        }
        when (book.documentFormat) {
            DocumentFormat.PDF -> loadPdfPage(File(book.localPath), clamped)
            DocumentFormat.CBZ -> loadCbzPage(File(book.localPath), clamped)
            DocumentFormat.EPUB -> Unit
        }
    }

    fun nextUnit() = goToUnit(_state.value.currentUnit + 1)

    fun previousUnit() = goToUnit(_state.value.currentUnit - 1)

    fun togglePdfViewMode() {
        val next = if (_state.value.pdfViewMode == PdfViewMode.PAGE) PdfViewMode.TEXT else PdfViewMode.PAGE
        _state.value = _state.value.copy(pdfViewMode = next, activeSelection = null)
    }

    fun setPdfViewMode(mode: PdfViewMode) {
        _state.value = _state.value.copy(pdfViewMode = mode, activeSelection = null)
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
            showAnnotationEditor = true
        )
    }

    fun openAnnotationEditorWithText(text: String) {
        _state.value = _state.value.copy(
            editingAnnotation = null,
            draftAnnotationText = text.trim(),
            showAnnotationEditor = true
        )
    }

    fun openNewPageNoteEditor() {
        val unitLabel = currentUnitLabel()
        _state.value = _state.value.copy(
            editingAnnotation = null,
            draftAnnotationText = "Nota de $unitLabel",
            showAnnotationEditor = true
        )
    }

    fun openEditAnnotation(annotation: AnnotationEntity) {
        _state.value = _state.value.copy(
            editingAnnotation = annotation,
            draftAnnotationText = annotation.selectedText,
            showAnnotationEditor = true
        )
    }

    fun closeAnnotationEditor() {
        _state.value = _state.value.copy(
            showAnnotationEditor = false,
            editingAnnotation = null
        )
    }

    fun saveAnnotation(selectedText: String, note: String, toneId: String) {
        val current = _state.value
        val book = current.book ?: return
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

    fun currentUnitLabel(): String {
        val state = _state.value
        val book = state.book ?: return ""
        return if (book.documentFormat == DocumentFormat.PDF || book.documentFormat == DocumentFormat.CBZ) {
            "Pág. ${state.currentUnit + 1}"
        } else {
            val chapterTitle = state.epubBook?.chapters?.getOrNull(state.currentUnit)?.title
            if (!chapterTitle.isNullOrBlank()) {
                "Cap. ${state.currentUnit + 1}"
            } else {
                "Cap. ${state.currentUnit + 1}"
            }
        }
    }

    fun toggleFavorite() {
        val book = _state.value.book ?: return
        viewModelScope.launch {
            repository.toggleFavorite(book.id, !book.isFavorite)
        }
    }

    fun toggleDarkMode() {
        viewModelScope.launch {
            preferencesRepository.setDarkMode(!preferences.value.isDarkMode)
        }
    }

    fun setAppTheme(theme: com.example.data.model.AppTheme) {
        viewModelScope.launch {
            preferencesRepository.setAppTheme(theme)
        }
    }

    fun cycleAppTheme() {
        val next = when (preferences.value.appTheme) {
            com.example.data.model.AppTheme.LIGHT -> com.example.data.model.AppTheme.MOSS
            com.example.data.model.AppTheme.MOSS -> com.example.data.model.AppTheme.DARK
            com.example.data.model.AppTheme.DARK -> com.example.data.model.AppTheme.LIGHT
        }
        setAppTheme(next)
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
        private val initialUnit: Int = -1
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val db = FolioDatabase.getInstance(application)
            val prefs = PreferencesRepository(application)
            val repo = FolioRepository(application, db.folioDao(), prefs)
            return ReaderViewModel(application, bookId, repo, prefs, initialUnit) as T
        }
    }
}
