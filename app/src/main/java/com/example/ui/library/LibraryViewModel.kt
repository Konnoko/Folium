package com.example.ui.library

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.FolioDatabase
import com.example.data.local.FolioRepository
import com.example.data.local.PreferencesRepository
import com.example.data.model.AnnotationWithBook
import com.example.data.model.AppLanguage
import com.example.data.model.BookEntity
import com.example.data.model.BookWithAnnotationCount
import com.example.data.model.DocumentFormat
import com.example.data.model.LibrarySection
import com.example.data.model.LibraryViewMode
import com.example.data.model.ReaderPreferences
import com.example.data.model.TranslatorPreference
import android.util.Log
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LibraryFilter {
    ALL,
    BOOKS,
    MANGA,
    FAVORITES,
    ANNOTATED
}

enum class BooksSubFilter {
    ALL,
    PDF,
    EPUB
}

data class LibraryUiState(
    val books: List<BookWithAnnotationCount> = emptyList(),
    val notes: List<AnnotationWithBook> = emptyList(),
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
    private val booksSubFilterFlow = MutableStateFlow(BooksSubFilter.ALL)
    private val searchQueryFlow = MutableStateFlow("")
    private val isImportingFlow = MutableStateFlow(false)
    private val statusMessageFlow = MutableStateFlow<String?>(null)

    val preferences: StateFlow<ReaderPreferences> = preferencesRepository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ReaderPreferences())

    val loadedPreferences: StateFlow<ReaderPreferences?> = preferencesRepository.preferences
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val uiState: StateFlow<LibraryUiState> = combine(
        combine(repository.booksWithCounts, repository.allAnnotationsWithBooks) { books, notes ->
            books to notes
        },
        combine(filterFlow, booksSubFilterFlow) { f, sub -> f to sub },
        searchQueryFlow,
        isImportingFlow,
        statusMessageFlow
    ) { (allBooks, allNotes), (filter, subFilter), query, importing, message ->
        val filteredBooks = allBooks.filter { item ->
            val matchesFilter = when (filter) {
                LibraryFilter.ALL -> true
                LibraryFilter.BOOKS -> {
                    item.book.section == LibrarySection.BOOKS && when (subFilter) {
                        BooksSubFilter.ALL -> true
                        BooksSubFilter.PDF -> item.book.documentFormat == DocumentFormat.PDF
                        BooksSubFilter.EPUB -> item.book.documentFormat == DocumentFormat.EPUB
                    }
                }
                LibraryFilter.MANGA -> item.book.section == LibrarySection.MANGA
                LibraryFilter.FAVORITES -> item.book.isFavorite
                LibraryFilter.ANNOTATED -> item.annotationCount > 0
            }
            val matchesQuery = query.isBlank() ||
                item.book.title.contains(query, ignoreCase = true) ||
                item.book.author.contains(query, ignoreCase = true)
            matchesFilter && matchesQuery
        }
        val filteredNotes = allNotes.filter { item ->
            query.isBlank() ||
                item.annotation.selectedText.contains(query, ignoreCase = true) ||
                item.annotation.note.contains(query, ignoreCase = true) ||
                item.book.title.contains(query, ignoreCase = true) ||
                item.book.author.contains(query, ignoreCase = true)
        }
        LibraryUiState(
            books = filteredBooks,
            notes = filteredNotes,
            selectedFilter = filter,
            booksSubFilter = subFilter,
            searchQuery = query,
            isImporting = importing,
            statusMessage = message
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LibraryUiState())

    private val startupExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e("FoliumStartup", "Recovered from startup error", throwable)
    }

    init {
        viewModelScope.launch(startupExceptionHandler) {
            runCatching { repository.ensureStarterLibrarySeeded() }
                .onFailure { Log.e("FoliumStartup", "Starter seeding failed", it) }

            // Defer non-critical disk maintenance past the launch animation & initial frame
            delay(450L)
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
        if (filter == LibraryFilter.BOOKS && filterFlow.value != LibraryFilter.BOOKS) {
            booksSubFilterFlow.value = BooksSubFilter.ALL
        }
        filterFlow.value = filter
    }

    fun setBooksSubFilter(subFilter: BooksSubFilter) {
        booksSubFilterFlow.value = subFilter
    }

    fun setSearchQuery(query: String) {
        searchQueryFlow.value = query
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

    fun moveBookToSection(book: BookEntity, section: LibrarySection, message: String) {
        viewModelScope.launch {
            repository.moveBookToSection(book.id, section)
            statusMessageFlow.value = message
        }
    }

    fun importDocument(uri: Uri, onImported: (Long) -> Unit = {}) {
        viewModelScope.launch {
            isImportingFlow.value = true
            val preferredSection = when (filterFlow.value) {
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

    fun deleteBook(book: BookEntity) {
        viewModelScope.launch {
            repository.deleteBook(book)
            statusMessageFlow.value = "Documento eliminado de la biblioteca"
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
