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
import com.example.data.model.AppLanguage
import com.example.data.model.BookEntity
import com.example.data.model.BookWithAnnotationCount
import com.example.data.model.DocumentFormat
import com.example.data.model.LibraryViewMode
import com.example.data.model.ReaderPreferences
import com.example.data.model.TranslatorPreference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LibraryFilter(val label: String) {
    ALL("Todos"),
    PDF("PDF"),
    EPUB("EPUB"),
    ANNOTATED("Con notas")
}

data class LibraryUiState(
    val books: List<BookWithAnnotationCount> = emptyList(),
    val selectedFilter: LibraryFilter = LibraryFilter.ALL,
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
    private val searchQueryFlow = MutableStateFlow("")
    private val isImportingFlow = MutableStateFlow(false)
    private val statusMessageFlow = MutableStateFlow<String?>(null)

    val preferences: StateFlow<ReaderPreferences> = preferencesRepository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ReaderPreferences())

    val uiState: StateFlow<LibraryUiState> = combine(
        repository.booksWithCounts,
        filterFlow,
        searchQueryFlow,
        isImportingFlow,
        statusMessageFlow
    ) { allBooks, filter, query, importing, message ->
        val filtered = allBooks.filter { item ->
            val matchesFilter = when (filter) {
                LibraryFilter.ALL -> true
                LibraryFilter.PDF -> item.book.documentFormat == DocumentFormat.PDF
                LibraryFilter.EPUB -> item.book.documentFormat == DocumentFormat.EPUB
                LibraryFilter.ANNOTATED -> item.annotationCount > 0
            }
            val matchesQuery = query.isBlank() ||
                item.book.title.contains(query, ignoreCase = true) ||
                item.book.author.contains(query, ignoreCase = true)
            matchesFilter && matchesQuery
        }
        LibraryUiState(
            books = filtered,
            selectedFilter = filter,
            searchQuery = query,
            isImporting = importing,
            statusMessage = message
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LibraryUiState())

    init {
        viewModelScope.launch {
            repository.ensureStarterLibrarySeeded()
        }
    }

    fun setFilter(filter: LibraryFilter) {
        filterFlow.value = filter
    }

    fun setSearchQuery(query: String) {
        searchQueryFlow.value = query
    }

    fun toggleDarkMode() {
        viewModelScope.launch {
            preferencesRepository.setDarkMode(!preferences.value.isDarkMode)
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

    fun importDocument(uri: Uri, onImported: (Long) -> Unit = {}) {
        viewModelScope.launch {
            isImportingFlow.value = true
            val result = repository.importDocument(uri)
            isImportingFlow.value = false
            result.onSuccess { book ->
                statusMessageFlow.value = "Importado: ${book.title}"
                onImported(book.id)
            }.onFailure { err ->
                statusMessageFlow.value = err.message ?: "No se pudo importar el documento."
            }
        }
    }

    fun deleteBook(book: BookEntity) {
        viewModelScope.launch {
            repository.deleteBook(book)
            statusMessageFlow.value = "Documento eliminado de la biblioteca"
        }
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
