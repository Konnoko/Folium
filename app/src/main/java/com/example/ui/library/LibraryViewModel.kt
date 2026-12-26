package com.example.ui.library

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.FolioDatabase
import com.example.data.local.FolioRepository
import com.example.data.local.PreferencesRepository
import com.example.data.model.AnnotationKind
import com.example.data.model.AnnotationWithBook
import com.example.data.model.AppLanguage
import com.example.data.model.BookEntity
import com.example.data.model.BookWithAnnotationCount
import com.example.data.model.DocumentFormat
import com.example.data.model.LibrarySection
import com.example.data.model.LibraryViewMode
import com.example.data.model.ReaderPreferences
import coil.imageLoader
import com.example.data.model.TranslatorPreference
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LibraryFilter {
    ALL,
    BOOKS,
    MANGA
}

enum class BooksSubFilter {
    ALL,
    PDF,
    EPUB,
    NOTES
}

@Immutable
data class LibraryUiState(
    val books: List<BookWithAnnotationCount> = emptyList(),
    val favoriteBooks: List<BookWithAnnotationCount> = emptyList(),
    val displayItems: List<LibraryDisplayItem> = emptyList(),
    val favoriteDisplayItems: List<LibraryDisplayItem> = emptyList(),
    val allDisplayItems: List<LibraryDisplayItem> = emptyList(),
    val booksDisplayItems: List<LibraryDisplayItem> = emptyList(),
    val mangaDisplayItems: List<LibraryDisplayItem> = emptyList(),
    val bookNotes: List<AnnotationWithBook> = emptyList(),
    val mangaTranslations: List<AnnotationWithBook> = emptyList(),
    val mangaCrops: List<AnnotationWithBook> = emptyList(),
    val selectedFilter: LibraryFilter = LibraryFilter.ALL,
    val booksSubFilter: BooksSubFilter = BooksSubFilter.ALL,
    val searchQuery: String = "",
    val isImporting: Boolean = false,
    val statusMessage: String? = null
)

class LibraryViewModel(
    application: Application,
    private val repository: FolioRepository,
    private val preferencesRepository: PreferencesRepository
) : AndroidViewModel(application) {

    private val filterFlow = MutableStateFlow(LibraryFilter.ALL)
    @Volatile
    private var activeFilterForImport: LibraryFilter = LibraryFilter.ALL
    private val booksSubFilterFlow = MutableStateFlow(BooksSubFilter.ALL)
    private val searchQueryFlow = MutableStateFlow("")
    private val isImportingFlow = MutableStateFlow(false)
    private val statusMessageFlow = MutableStateFlow<String?>(null)

    val loadedPreferences: StateFlow<ReaderPreferences?> = preferencesRepository.preferences
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val preferences: StateFlow<ReaderPreferences> = loadedPreferences
        .map { it ?: ReaderPreferences() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ReaderPreferences())

    private var lastFavoritesInput: List<BookWithAnnotationCount>? = null
    private var cachedGroupedFavorites: List<LibraryDisplayItem> = emptyList()

    private var lastNonFavoritesInput: List<BookWithAnnotationCount>? = null
    private var cachedGroupedAll: List<LibraryDisplayItem> = emptyList()

    private var lastBooksInput: List<BookWithAnnotationCount>? = null
    private var cachedGroupedBooks: List<LibraryDisplayItem> = emptyList()

    private var lastMangaInput: List<BookWithAnnotationCount>? = null
    private var cachedGroupedManga: List<LibraryDisplayItem> = emptyList()

    val uiState: StateFlow<LibraryUiState> = combine(
        combine(repository.booksWithCounts, repository.allAnnotationsWithBooks) { books, notes ->
            books to notes
        },
        combine(filterFlow, booksSubFilterFlow) { f, sub -> f to sub },
        searchQueryFlow,
        isImportingFlow,
        statusMessageFlow
    ) { (allBooks, allAnnotations), (filter, subFilter), query, importing, message ->
        val matchesBookQuery: (BookWithAnnotationCount) -> Boolean = { item ->
            query.isBlank() ||
                item.book.title.contains(query, ignoreCase = true) ||
                item.book.author.contains(query, ignoreCase = true)
        }

        val matchingAllBooks = allBooks.filter(matchesBookQuery)
        val allFavoritesRaw = matchingAllBooks.filter { it.book.isFavorite }
        val allNonFavoritesRaw = matchingAllBooks.filter { !it.book.isFavorite }
        val booksFilteredRaw = matchingAllBooks.filter { item ->
            item.book.section == LibrarySection.BOOKS && when (subFilter) {
                BooksSubFilter.ALL -> true
                BooksSubFilter.PDF -> item.book.documentFormat == DocumentFormat.PDF
                BooksSubFilter.EPUB -> item.book.documentFormat == DocumentFormat.EPUB
                BooksSubFilter.NOTES -> false
            }
        }
        val mangaFilteredRaw = matchingAllBooks.filter { it.book.section == LibrarySection.MANGA }

        val groupedFavorites = if (allFavoritesRaw == lastFavoritesInput) {
            cachedGroupedFavorites
        } else {
            lastFavoritesInput = allFavoritesRaw
            MangaSeriesGrouper.groupManga(allFavoritesRaw, shouldGroupManga = true)
                .also { cachedGroupedFavorites = it }
        }

        val groupedAll = if (allNonFavoritesRaw == lastNonFavoritesInput) {
            cachedGroupedAll
        } else {
            lastNonFavoritesInput = allNonFavoritesRaw
            MangaSeriesGrouper.groupManga(allNonFavoritesRaw, shouldGroupManga = true)
                .also { cachedGroupedAll = it }
        }

        val groupedBooks = if (booksFilteredRaw == lastBooksInput) {
            cachedGroupedBooks
        } else {
            lastBooksInput = booksFilteredRaw
            MangaSeriesGrouper.groupManga(booksFilteredRaw, shouldGroupManga = false)
                .also { cachedGroupedBooks = it }
        }

        val groupedManga = if (mangaFilteredRaw == lastMangaInput) {
            cachedGroupedManga
        } else {
            lastMangaInput = mangaFilteredRaw
            MangaSeriesGrouper.groupManga(mangaFilteredRaw, shouldGroupManga = true)
                .also { cachedGroupedManga = it }
        }

        val favoriteBooks = if (filter == LibraryFilter.ALL) allFavoritesRaw else emptyList()
        val filteredBooks = when (filter) {
            LibraryFilter.ALL -> allNonFavoritesRaw
            LibraryFilter.BOOKS -> booksFilteredRaw
            LibraryFilter.MANGA -> mangaFilteredRaw
        }
        val groupedDisplay = when (filter) {
            LibraryFilter.ALL -> groupedAll
            LibraryFilter.BOOKS -> groupedBooks
            LibraryFilter.MANGA -> groupedManga
        }

        val matchesAnnotationQuery: (AnnotationWithBook) -> Boolean = { item ->
            query.isBlank() ||
                item.annotation.selectedText.contains(query, ignoreCase = true) ||
                item.annotation.note.contains(query, ignoreCase = true) ||
                item.displayTitle.contains(query, ignoreCase = true) ||
                item.annotation.unitLabel.contains(query, ignoreCase = true) ||
                item.book?.author?.contains(query, ignoreCase = true) == true
        }

        val bookNotes = allAnnotations.filter { item ->
            val kind = item.annotation.annotationKind
            val isBookFormat = item.displayFormat == DocumentFormat.PDF || item.displayFormat == DocumentFormat.EPUB
            val isBookSection = item.displaySection == LibrarySection.BOOKS
            kind == AnnotationKind.NOTE && isBookFormat && isBookSection && matchesAnnotationQuery(item)
        }

        val mangaTranslations = allAnnotations.filter { item ->
            val kind = item.annotation.annotationKind
            val isTranslation = kind == AnnotationKind.TRANSLATION ||
                (kind == AnnotationKind.NOTE && item.displaySection == LibrarySection.MANGA)
            isTranslation && matchesAnnotationQuery(item)
        }

        val mangaCrops = allAnnotations.filter { item ->
            item.annotation.annotationKind == AnnotationKind.CROP && matchesAnnotationQuery(item)
        }

        LibraryUiState(
            books = filteredBooks,
            favoriteBooks = favoriteBooks,
            displayItems = groupedDisplay,
            favoriteDisplayItems = groupedFavorites,
            allDisplayItems = groupedAll,
            booksDisplayItems = groupedBooks,
            mangaDisplayItems = groupedManga,
            bookNotes = bookNotes,
            mangaTranslations = mangaTranslations,
            mangaCrops = mangaCrops,
            selectedFilter = filter,
            booksSubFilter = subFilter,
            searchQuery = query,
            isImporting = importing,
            statusMessage = message
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LibraryUiState())

    private val startupExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e("FoliumStartup", "Recovered from startup error", throwable)
    }
    private val launchMaintenanceStarted = java.util.concurrent.atomic.AtomicBoolean(false)

    init {
        viewModelScope.launch(startupExceptionHandler) {
            runCatching { repository.ensureStarterLibrarySeeded() }
                .onFailure { Log.e("FoliumStartup", "Starter seeding failed", it) }
        }
    }

    /**
     * Triggered once the cold-launch animation finishes so disk I/O, cover backfill,
     * and folder scanning never compete with startup frames or the first tab switch.
     */
    fun onLaunchAnimationComplete() {
        if (!launchMaintenanceStarted.compareAndSet(false, true)) return
        viewModelScope.launch(startupExceptionHandler) {
            delay(350L)
            runCatching { repository.runDeferredStartupMaintenance() }
                .onFailure { Log.e("FoliumStartup", "Deferred maintenance failed", it) }

            runCatching {
                val prefs = preferencesRepository.preferences.first()
                if (prefs.autoScanFoliumFolder) {
                    val scan = repository.scanFoliumFolderForNewContent(forceScanAll = false)
                    if (scan.importedCount > 0) {
                        statusMessageFlow.value = if (prefs.appLanguage == AppLanguage.EN) {
                            "${scan.importedCount} new file(s) detected in Folium"
                        } else {
                            "${scan.importedCount} archivo(s) nuevo(s) detectado(s) en Folium"
                        }
                    }
                }
            }.onFailure { Log.e("FoliumStartup", "Auto-scan failed", it) }
        }
    }

    fun setFilter(filter: LibraryFilter) {
        activeFilterForImport = filter
        filterFlow.value = filter
    }

    /**
     * Tracks the settled pager tab for import defaults without re-emitting [uiState]
     * or forcing a full [LibraryScreen] recomposition right after every swipe animation.
     */
    fun recordActiveFilter(filter: LibraryFilter) {
        activeFilterForImport = filter
    }

    fun setBooksSubFilter(subFilter: BooksSubFilter) {
        booksSubFilterFlow.value = subFilter
    }

    fun setSearchQuery(query: String) {
        searchQueryFlow.value = query
    }

    fun setAppTheme(theme: com.example.data.model.AppTheme) {
        viewModelScope.launch {
            preferencesRepository.setAppTheme(theme)
        }
    }

    fun setTranslatorPreference(pref: TranslatorPreference) {
        viewModelScope.launch {
            preferencesRepository.setTranslatorPreference(pref)
        }
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch {
            preferencesRepository.setAppLanguage(language)
            repository.syncStarterGuideLanguage(language)
        }
    }

    fun setLibraryViewMode(mode: LibraryViewMode) {
        viewModelScope.launch {
            preferencesRepository.setLibraryViewMode(mode)
        }
    }

    fun toggleLibraryViewMode() {
        val next = if (preferences.value.libraryViewMode == LibraryViewMode.LIST) {
            LibraryViewMode.GRID
        } else {
            LibraryViewMode.LIST
        }
        setLibraryViewMode(next)
    }

    fun setupLocalFoliumFolder(
        readyMsg: (String) -> String,
        foundMsg: (Int) -> String
    ) {
        viewModelScope.launch {
            val res = repository.createOrSyncFoliumFolder()
            statusMessageFlow.value = if (res.importedCount > 0) {
                foundMsg(res.importedCount)
            } else {
                readyMsg(res.folderDisplayPath)
            }
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            preferencesRepository.markOnboardingCompleted()
        }
    }

    fun setAutoScanFoliumFolder(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAutoScanFoliumFolder(enabled)
        }
    }

    fun setShowReaderOcrButton(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setShowReaderOcrButton(enabled)
        }
    }

    fun linkFoliumFolder(
        treeUri: Uri,
        readyMsg: (String) -> String,
        foundMsg: (Int) -> String
    ) {
        viewModelScope.launch {
            val res = repository.linkAndSetupFoliumFolder(treeUri)
            statusMessageFlow.value = if (res.importedCount > 0) {
                foundMsg(res.importedCount)
            } else {
                readyMsg(res.folderDisplayPath)
            }
        }
    }

    fun scanFoliumFolderNow(
        foundMsg: (Int) -> String,
        emptyMsg: String
    ) {
        viewModelScope.launch {
            val res = repository.scanFoliumFolderForNewContent(forceScanAll = true)
            statusMessageFlow.value = if (res.importedCount > 0) {
                foundMsg(res.importedCount)
            } else {
                emptyMsg
            }
        }
    }

    fun foliumFolderDisplayPath(treeUriString: String?): String =
        repository.getFoliumFolderDisplayPath(treeUriString)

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

    fun resetTapZonesGuide(hintMessage: String? = null) {
        viewModelScope.launch {
            preferencesRepository.resetTapZonesGuide()
            if (!hintMessage.isNullOrBlank()) {
                statusMessageFlow.value = hintMessage
            }
        }
    }

    fun toggleFavorite(book: BookEntity) {
        viewModelScope.launch {
            repository.toggleFavorite(book.id, !book.isFavorite)
        }
    }

    fun toggleSeriesFavorite(group: MangaSeriesGroup) {
        val targetFavorite = !group.isFavorite
        val bookIds = group.items.map { it.item.book.id }
        viewModelScope.launch {
            bookIds.forEach { id ->
                repository.toggleFavorite(id, targetFavorite)
            }
        }
    }

    fun moveBookToSection(book: BookEntity, section: LibrarySection, message: String) {
        viewModelScope.launch {
            repository.moveBookToSection(book.id, section)
            statusMessageFlow.value = message
        }
    }

    fun renameBook(book: BookEntity, newTitle: String, successMessage: String) {
        viewModelScope.launch {
            if (repository.renameBook(book.id, newTitle)) {
                statusMessageFlow.value = successMessage
            }
        }
    }

    fun renameMangaSeries(
        chapters: List<BookEntity>,
        newSeriesTitle: String,
        successMessage: String
    ) {
        viewModelScope.launch {
            if (repository.renameMangaSeries(chapters, newSeriesTitle)) {
                statusMessageFlow.value = successMessage
            }
        }
    }

    fun setCustomBookCover(
        book: BookEntity,
        imageUri: Uri,
        successMessage: String,
        errorMessage: String
    ) {
        viewModelScope.launch {
            val result = repository.setCustomBookCover(book.id, imageUri)
            result.onSuccess {
                val memCache = getApplication<Application>().imageLoader.memoryCache
                book.coverPath?.takeIf { it.isNotBlank() }?.let { oldPath ->
                    memCache?.keys
                        ?.filter { it.key == oldPath || it.key.startsWith("$oldPath|") }
                        ?.forEach { memCache.remove(it) }
                }
                statusMessageFlow.value = successMessage
            }.onFailure { err ->
                statusMessageFlow.value = err.message ?: errorMessage
            }
        }
    }

    fun importDocument(uri: Uri, onImported: (Long) -> Unit = {}) {
        viewModelScope.launch {
            isImportingFlow.value = true
            val preferredSection = when (activeFilterForImport) {
                LibraryFilter.MANGA -> LibrarySection.MANGA
                LibraryFilter.BOOKS -> LibrarySection.BOOKS
                else -> null
            }
            val result = repository.importDocument(uri, targetSection = preferredSection)
            isImportingFlow.value = false
            result.onSuccess { book ->
                statusMessageFlow.value = "Importado: ${book.title}"
                onImported(book.id)
            }.onFailure { err ->
                statusMessageFlow.value = err.message ?: "No se pudo importar el documento."
            }
        }
    }

    fun prepareExternalPreview(uri: Uri, onReady: (String) -> Unit) {
        viewModelScope.launch {
            val result = repository.prepareExternalPreview(uri)
            result.onSuccess { doc ->
                onReady(doc.token)
            }.onFailure { err ->
                statusMessageFlow.value = err.message ?: "No se pudo abrir el archivo externo."
            }
        }
    }

    fun deleteBook(book: BookEntity, message: String = "Documento eliminado de la biblioteca") {
        viewModelScope.launch {
            repository.deleteBook(book)
            statusMessageFlow.value = message
        }
    }

    fun deleteBooks(books: List<BookEntity>, message: String) {
        viewModelScope.launch {
            repository.deleteBooks(books)
            statusMessageFlow.value = message
        }
    }

    fun deleteSavedAnnotation(annotationId: Long, message: String) {
        viewModelScope.launch {
            repository.deleteAnnotation(annotationId)
            statusMessageFlow.value = message
        }
    }

    fun showStatus(message: String) {
        statusMessageFlow.value = message
    }

    fun clearStatusMessage() {
        statusMessageFlow.value = null
    }

    class Factory(private val application: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val db = FolioDatabase.getInstance(application)
            val prefs = PreferencesRepository(application)
            val repo = FolioRepository(application, db.folioDao(), prefs)
            return LibraryViewModel(application, repo, prefs) as T
        }
    }
}
