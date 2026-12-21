package com.example.ui.library

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items as listItems
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import com.example.ui.components.FoliumIcons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AnnotationWithBook
import com.example.data.model.AppTheme
import com.example.data.model.BookEntity
import com.example.data.model.BookWithAnnotationCount
import com.example.data.model.DocumentFormat
import com.example.data.model.LibrarySection
import com.example.data.model.LibraryViewMode
import com.example.reader.ImageTextScanner
import com.example.reader.TranslatorLaunchResult
import com.example.reader.TranslatorLauncher
import com.example.reader.TranslatorTarget
import com.example.ui.components.ImageOcrSheet
import com.example.ui.components.LibrarySettingsSheet
import com.example.ui.components.MatteFormatBadge
import com.example.ui.components.MatteOutlineChip
import com.example.ui.components.TranslatorNotInstalledDialog
import com.example.ui.components.TranslatorSettingsSheet
import com.example.ui.i18n.LocalFolioStrings
import com.example.ui.theme.FoliumMotion
import com.example.ui.theme.HighlightTone
import com.example.ui.theme.NewsreaderFontFamily

@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    canShowFirstLaunchGuide: Boolean = false,
    onOpenBook: (Long) -> Unit,
    onOpenBookAtUnit: (Long, Int) -> Unit = { id, _ -> onOpenBook(id) }
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val s = LocalFolioStrings.current

    var showSearch by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showTranslatorSheet by remember { mutableStateOf(false) }
    var bookToDelete by remember { mutableStateOf<BookEntity?>(null) }
    var showOcrSheet by remember { mutableStateOf(false) }
    var isOcrScanning by remember { mutableStateOf(false) }
    var ocrExtractedText by remember { mutableStateOf("") }
    var ocrErrorMessage by remember { mutableStateOf<String?>(null) }
    var missingTranslatorPrompt by remember { mutableStateOf<Pair<TranslatorTarget, String>?>(null) }
    var selectedSeriesKey by rememberSaveable { mutableStateOf<String?>(null) }

    val shouldGroupManga = uiState.selectedFilter == LibraryFilter.ALL ||
        uiState.selectedFilter == LibraryFilter.MANGA
    val displayItems = remember(uiState.books, shouldGroupManga) {
        MangaSeriesGrouper.groupManga(uiState.books, shouldGroupManga)
    }
    val activeSeries = remember(displayItems, selectedSeriesKey) {
        selectedSeriesKey?.let { key ->
            displayItems.filterIsInstance<LibraryDisplayItem.Series>()
                .firstOrNull { it.group.key == key }?.group
        }
    }
    LaunchedEffect(activeSeries, selectedSeriesKey) {
        if (selectedSeriesKey != null && activeSeries == null) {
            selectedSeriesKey = null
        }
    }

    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val handleTranslate: (TranslatorTarget, String) -> Unit = { target, text ->
        when (val res = TranslatorLauncher.launchTranslator(context, text, target)) {
            is TranslatorLaunchResult.Launched -> Unit
            is TranslatorLaunchResult.AppNotInstalled -> {
                missingTranslatorPrompt = res.target to text
            }
            is TranslatorLaunchResult.Error -> {
                viewModel.showStatus(res.message)
            }
        }
    }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importDocument(uri) { bookId ->
                onOpenBook(bookId)
            }
        }
    }

    val folderTreePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            runCatching {
                context.contentResolver.takePersistableUriPermission(treeUri, flags)
            }
            viewModel.linkFoliumFolder(
                treeUri = treeUri,
                readyMsg = s.foliumFolderCreatedMsg,
                foundMsg = s.foliumFolderNewFoundMsg
            )
        }
    }

    val ocrImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            showOcrSheet = true
            isOcrScanning = true
            ocrErrorMessage = null
            ocrExtractedText = ""
            coroutineScope.launch {
                ImageTextScanner.recognizeTextFromUri(context, uri)
                    .onSuccess { text ->
                        ocrExtractedText = text
                        isOcrScanning = false
                    }
                    .onFailure { err ->
                        ocrErrorMessage = err.localizedMessage ?: s.ocrErrorTitle
                        isOcrScanning = false
                    }
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    documentPicker.launch(
                        arrayOf(
                            "application/pdf",
                            "application/epub+zip",
                            "application/vnd.comicbook+zip",
                            "application/x-cbz",
                            "application/zip",
                            "application/octet-stream"
                        )
                    )
                },
                modifier = Modifier.testTag("import_document_button"),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                elevation = FloatingActionButtonDefaults.elevation(
                    defaultElevation = 0.dp,
                    pressedElevation = 0.dp
                ),
                icon = {
                    if (uiState.isImporting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = s.importDocument,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                },
                text = {
                    Text(
                        text = s.importDocument,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            AnimatedVisibility(
                visible = activeSeries == null,
                enter = expandVertically(animationSpec = FoliumMotion.layoutSpring) + FoliumMotion.panelEnter,
                exit = shrinkVertically(animationSpec = FoliumMotion.layoutSpring) + FoliumMotion.panelExit
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
            // Clean Minimalist Matte Top Bar (no subtitle)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 16.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = s.libraryTitle,
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            ocrImagePicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.testTag("scan_image_ocr_button")
                    ) {
                        Icon(
                            imageVector = FoliumIcons.DocumentScanner,
                            contentDescription = s.ocrActionLabel,
                            modifier = Modifier.size(21.dp),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    IconButton(
                        onClick = {
                            showSearch = !showSearch
                            if (!showSearch) viewModel.setSearchQuery("")
                        },
                        modifier = Modifier.testTag("search_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (showSearch) Icons.Outlined.Close else Icons.Outlined.Search,
                            contentDescription = s.search,
                            modifier = Modifier.size(22.dp),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    IconButton(
                        onClick = { viewModel.toggleLibraryViewMode() },
                        modifier = Modifier.testTag("layout_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (prefs.libraryViewMode == LibraryViewMode.GRID) {
                                FoliumIcons.ViewAgenda
                            } else {
                                FoliumIcons.GridView
                            },
                            contentDescription = if (prefs.libraryViewMode == LibraryViewMode.GRID) {
                                s.viewList
                            } else {
                                s.viewGrid
                            },
                            modifier = Modifier.size(21.dp),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    IconButton(
                        onClick = { viewModel.cycleAppTheme() },
                        modifier = Modifier.testTag("library_dark_mode_button")
                    ) {
                        val themeIcon = when (prefs.appTheme) {
                            AppTheme.LIGHT -> FoliumIcons.LightMode
                            AppTheme.MOSS -> FoliumIcons.Eco
                            AppTheme.DARK -> FoliumIcons.DarkMode
                        }
                        Icon(
                            imageVector = themeIcon,
                            contentDescription = s.themeName(prefs.appTheme),
                            modifier = Modifier.size(21.dp),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    IconButton(
                        onClick = { showSettingsSheet = true },
                        modifier = Modifier.testTag("library_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = s.settings,
                            modifier = Modifier.size(21.dp),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = showSearch,
                enter = expandVertically(animationSpec = FoliumMotion.layoutSpring) + FoliumMotion.panelEnter,
                exit = shrinkVertically(animationSpec = FoliumMotion.layoutSpring) + FoliumMotion.panelExit
            ) {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = viewModel::setSearchQuery,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                        .testTag("library_search_input"),
                    placeholder = { Text(s.searchPlaceholder) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer
                    )
                )
            }

            // Filter row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LibraryFilter.entries.forEach { filter ->
                    if (filter == LibraryFilter.BOOKS) {
                        val isBooksSelected = uiState.selectedFilter == LibraryFilter.BOOKS
                        val arrowRotation by animateFloatAsState(
                            targetValue = if (isBooksSelected) 180f else 0f,
                            animationSpec = spring(
                                dampingRatio = 0.78f,
                                stiffness = Spring.StiffnessMediumLow
                            ),
                            label = "books_arrow_rotation"
                        )
                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("filter_chip_books")
                                .clip(MaterialTheme.shapes.small)
                                .clickable { viewModel.setFilter(LibraryFilter.BOOKS) },
                            shape = MaterialTheme.shapes.small,
                            color = if (isBooksSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            contentColor = if (isBooksSelected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isBooksSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = s.filterBooks,
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Icon(
                                    imageVector = Icons.Outlined.KeyboardArrowDown,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .rotate(arrowRotation)
                                )
                            }
                        }
                    } else {
                        val label = when (filter) {
                            LibraryFilter.ALL -> s.filterAll
                            LibraryFilter.MANGA -> s.filterCbz
                            LibraryFilter.FAVORITES -> s.filterFavorites
                            LibraryFilter.ANNOTATED -> s.filterAnnotated
                            LibraryFilter.BOOKS -> s.filterBooks
                        }
                        MatteOutlineChip(
                            label = label,
                            selected = uiState.selectedFilter == filter,
                            onClick = { viewModel.setFilter(filter) },
                            modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}")
                        )
                    }
                }
            }

            // Smooth animated reveal of PDF / EPUB sub-options when Libros / Books is selected
            AnimatedVisibility(
                visible = uiState.selectedFilter == LibraryFilter.BOOKS,
                enter = expandVertically(animationSpec = FoliumMotion.layoutSpring) + FoliumMotion.panelEnter,
                exit = shrinkVertically(animationSpec = FoliumMotion.layoutSpring) + FoliumMotion.panelExit
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 20.dp, end = 20.dp, bottom = 10.dp)
                        .testTag("books_subfilter_row"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BooksSubFilter.entries.forEach { subFilter ->
                        val subLabel = when (subFilter) {
                            BooksSubFilter.ALL -> s.filterAll
                            BooksSubFilter.PDF -> s.filterPdf
                            BooksSubFilter.EPUB -> s.filterEpub
                        }
                        val subSelected = uiState.booksSubFilter == subFilter
                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("books_subfilter_${subFilter.name.lowercase()}")
                                .clip(MaterialTheme.shapes.small)
                                .clickable { viewModel.setBooksSubFilter(subFilter) },
                            shape = MaterialTheme.shapes.small,
                            color = if (subSelected) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            contentColor = if (subSelected) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (subSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            )
                        ) {
                            Text(
                                text = subLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (subSelected) FontWeight.SemiBold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }

            val contentViewKey = when {
                activeSeries != null -> "series_detail_${activeSeries.key}"
                uiState.selectedFilter == LibraryFilter.ANNOTATED && uiState.notes.isEmpty() -> "empty_notes"
                uiState.selectedFilter == LibraryFilter.ANNOTATED -> "notes"
                displayItems.isEmpty() -> "empty_books_${uiState.selectedFilter.name}"
                else -> "books_${prefs.libraryViewMode.name}_${uiState.selectedFilter.name}_${uiState.booksSubFilter.name}"
            }

            AnimatedContent(
                targetState = contentViewKey,
                transitionSpec = FoliumMotion.contentTransition(),
                modifier = Modifier.fillMaxSize(),
                label = "library_body_transition"
            ) { activeKey ->
                when {
                    activeKey == "empty_notes" -> {
                        EmptyNotesState(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            hasSearch = uiState.searchQuery.isNotBlank()
                        )
                    }
                    activeKey == "notes" -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("notes_vertical_list"),
                            contentPadding = PaddingValues(
                                start = 20.dp,
                                end = 20.dp,
                                top = 16.dp,
                                bottom = 96.dp
                            ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            listItems(uiState.notes, key = { it.annotation.id }) { noteItem ->
                                MatteLibraryNoteCard(
                                    item = noteItem,
                                    modifier = Modifier.animateItem(),
                                    onClick = {
                                        onOpenBookAtUnit(noteItem.book.id, noteItem.annotation.unitIndex)
                                    }
                                )
                            }
                        }
                    }
                    activeKey.startsWith("series_detail_") && activeSeries != null -> {
                        MangaSeriesDetailView(
                            group = activeSeries,
                            onBack = { selectedSeriesKey = null },
                            onOpenBook = onOpenBook,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onMoveToSection = { book, target ->
                                val msg = if (target == LibrarySection.BOOKS) {
                                    s.movedToBooks(book.title)
                                } else {
                                    s.movedToManga(book.title)
                                }
                                viewModel.moveBookToSection(book, target, msg)
                            },
                            onRequestDelete = { book -> bookToDelete = book }
                        )
                    }
                    activeKey.startsWith("empty_books_") -> {
                        EmptyLibraryState(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            hasSearchOrFilter = uiState.searchQuery.isNotBlank() || uiState.selectedFilter != LibraryFilter.ALL
                        )
                    }
                    else -> {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val columns = when {
                                prefs.libraryViewMode == LibraryViewMode.GRID && maxWidth >= 720.dp -> 3
                                prefs.libraryViewMode == LibraryViewMode.GRID -> 2
                                maxWidth >= 680.dp -> 2
                                else -> 1
                            }
                            val isGrid = prefs.libraryViewMode == LibraryViewMode.GRID

                            LazyVerticalGrid(
                                columns = GridCells.Fixed(columns),
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    start = 20.dp,
                                    end = 20.dp,
                                    top = 16.dp,
                                    bottom = 96.dp
                                ),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(displayItems, key = { it.stableKey }) { displayItem ->
                                    when (displayItem) {
                                        is LibraryDisplayItem.Series -> {
                                            if (isGrid) {
                                                MatteSeriesGridCard(
                                                    group = displayItem.group,
                                                    modifier = Modifier.animateItem(),
                                                    onClick = { selectedSeriesKey = displayItem.group.key }
                                                )
                                            } else {
                                                MatteSeriesListCard(
                                                    group = displayItem.group,
                                                    modifier = Modifier.animateItem(),
                                                    onClick = { selectedSeriesKey = displayItem.group.key }
                                                )
                                            }
                                        }
                                        is LibraryDisplayItem.Single -> {
                                            val item = displayItem.item
                                            if (isGrid) {
                                                MatteBookGridCard(
                                                    item = item,
                                                    modifier = Modifier.animateItem(),
                                                    onClick = { onOpenBook(item.book.id) },
                                                    onToggleFavorite = { viewModel.toggleFavorite(item.book) },
                                                    onMoveToSection = { target ->
                                                        val msg = if (target == LibrarySection.BOOKS) {
                                                            s.movedToBooks(item.book.title)
                                                        } else {
                                                            s.movedToManga(item.book.title)
                                                        }
                                                        viewModel.moveBookToSection(item.book, target, msg)
                                                    },
                                                    onDeleteClick = { bookToDelete = item.book }
                                                )
                                            } else {
                                                MatteBookListCard(
                                                    item = item,
                                                    modifier = Modifier.animateItem(),
                                                    onClick = { onOpenBook(item.book.id) },
                                                    onToggleFavorite = { viewModel.toggleFavorite(item.book) },
                                                    onMoveToSection = { target ->
                                                        val msg = if (target == LibrarySection.BOOKS) {
                                                            s.movedToBooks(item.book.title)
                                                        } else {
                                                            s.movedToManga(item.book.title)
                                                        }
                                                        viewModel.moveBookToSection(item.book, target, msg)
                                                    },
                                                    onDeleteClick = { bookToDelete = item.book }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val onboardingFoliumPath = remember(prefs.foliumFolderUri, canShowFirstLaunchGuide) {
        viewModel.foliumFolderDisplayPath(prefs.foliumFolderUri)
    }
    FirstLaunchOnboardingOverlay(
        visible = canShowFirstLaunchGuide,
        currentLanguage = prefs.appLanguage,
        autoScanEnabled = prefs.autoScanFoliumFolder,
        hasLinkedSafFolder = !prefs.foliumFolderUri.isNullOrBlank(),
        foliumFolderPath = onboardingFoliumPath,
        onSelectLanguage = viewModel::setAppLanguage,
        onToggleAutoScan = viewModel::setAutoScanFoliumFolder,
        onCreateFoliumFolder = {
            viewModel.setupLocalFoliumFolder(
                readyMsg = s.foliumFolderCreatedMsg,
                foundMsg = s.foliumFolderNewFoundMsg
            )
        },
        onLoadExistingFolder = {
            folderTreePicker.launch(null)
        },
        onDismiss = viewModel::completeOnboarding
    )

    if (showSettingsSheet) {
        val availability = remember(showSettingsSheet) {
            TranslatorLauncher.checkAvailability(context)
        }
        val foliumPath = remember(prefs.foliumFolderUri, showSettingsSheet) {
            viewModel.foliumFolderDisplayPath(prefs.foliumFolderUri)
        }
        LibrarySettingsSheet(
            preferences = prefs,
            availability = availability,
            foliumFolderPath = foliumPath,
            onSelectLanguage = viewModel::setAppLanguage,
            onSelectViewMode = viewModel::setLibraryViewMode,
            onSelectTheme = viewModel::setAppTheme,
            onToggleTapTurnPages = viewModel::setTapTurnPagesEnabled,
            onTransparencyChange = viewModel::setTapZoneTransparency,
            onResetTapZonesGuide = {
                viewModel.resetTapZonesGuide(s.tapZonesGuideResetHint)
                showSettingsSheet = false
            },
            onToggleAutoScanFolium = viewModel::setAutoScanFoliumFolder,
            onLinkFoliumFolder = {
                folderTreePicker.launch(null)
            },
            onScanFoliumFolderNow = {
                viewModel.scanFoliumFolderNow(
                    foundMsg = s.foliumFolderNewFoundMsg,
                    emptyMsg = s.foliumFolderNoNewMsg
                )
            },
            onOpenTranslatorSettings = {
                showSettingsSheet = false
                showTranslatorSheet = true
            },
            onDismiss = { showSettingsSheet = false }
        )
    }

    if (showTranslatorSheet) {
        val availability = remember(showTranslatorSheet) {
            TranslatorLauncher.checkAvailability(context)
        }
        TranslatorSettingsSheet(
            currentPreference = prefs.translatorPreference,
            availability = availability,
            onSelectPreference = {
                viewModel.setTranslatorPreference(it)
                showTranslatorSheet = false
            },
            onDismiss = { showTranslatorSheet = false }
        )
    }

    if (showOcrSheet) {
        ImageOcrSheet(
            isScanning = isOcrScanning,
            initialText = ocrExtractedText,
            errorMessage = ocrErrorMessage,
            translatorPreference = prefs.translatorPreference,
            onCopy = { text ->
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("Folium OCR", text))
                viewModel.showStatus(s.copiedToClipboard)
            },
            onTranslate = { target, text ->
                handleTranslate(target, text)
            },
            onScanAnotherImage = {
                ocrImagePicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onDismiss = { showOcrSheet = false }
        )
    }

    missingTranslatorPrompt?.let { (target, text) ->
        val availability = remember(missingTranslatorPrompt) { TranslatorLauncher.checkAvailability(context) }
        val otherInstalled = when (target) {
            TranslatorTarget.DEEPL -> if (availability.googleInstalled) TranslatorTarget.GOOGLE_TRANSLATE else null
            TranslatorTarget.GOOGLE_TRANSLATE -> if (availability.deeplInstalled) TranslatorTarget.DEEPL else null
        }
        TranslatorNotInstalledDialog(
            target = target,
            selectedText = text,
            otherInstalledTarget = otherInstalled,
            onUseOtherApp = { alt ->
                missingTranslatorPrompt = null
                handleTranslate(alt, text)
            },
            onOpenSystemChooser = {
                missingTranslatorPrompt = null
                TranslatorLauncher.launchSystemTextChooser(context, text)
            },
            onOpenWeb = {
                missingTranslatorPrompt = null
                TranslatorLauncher.openWebTranslator(context, text, target)
            },
            onOpenPlayStore = {
                missingTranslatorPrompt = null
                TranslatorLauncher.openInPlayStore(context, target)
            },
            onDismiss = { missingTranslatorPrompt = null }
        )
    }

    bookToDelete?.let { pending ->
        AlertDialog(
            onDismissRequest = { bookToDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(s.deleteDocumentTitle, style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    s.deleteDocumentBody(pending.title),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteBook(pending)
                        bookToDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_book_button")
                ) {
                    Text(s.delete, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { bookToDelete = null }) {
                    Text(s.close)
                }
            }
        )
    }
}

@Composable
internal fun BookCoverThumbnail(
    coverPath: String?,
    title: String,
    formatLabel: String,
    modifier: Modifier = Modifier
) {
    val coverBitmap by produceState<Bitmap?>(initialValue = null, key1 = coverPath) {
        value = if (!coverPath.isNullOrBlank()) {
            withContext(Dispatchers.IO) {
                runCatching { BitmapFactory.decodeFile(coverPath) }.getOrNull()
            }
        } else {
            null
        }
    }

    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        val bmp = coverBitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(10.dp)
            ) {
                Icon(
                    imageVector = FoliumIcons.MenuBook,
                    contentDescription = null,
                    modifier = Modifier
                        .size(24.dp)
                        .align(Alignment.Center),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = formatLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.BottomStart)
                )
            }
        }
    }
}

@Composable
private fun MatteBookListCard(
    item: BookWithAnnotationCount,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMoveToSection: (LibrarySection) -> Unit,
    onDeleteClick: () -> Unit
) {
    val book = item.book
    val s = LocalFolioStrings.current
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("book_card_${book.id}")
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 136.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Minimalist matte book spine stripe
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .height(136.dp)
                    .background(MaterialTheme.colorScheme.primary)
            )

            Spacer(modifier = Modifier.width(12.dp))

            BookCoverThumbnail(
                coverPath = book.coverPath,
                title = book.title,
                formatLabel = book.documentFormat.label,
                modifier = Modifier
                    .width(68.dp)
                    .height(104.dp)
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 14.dp, top = 10.dp, bottom = 12.dp, end = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MatteFormatBadge(label = book.documentFormat.label)
                        if (item.annotationCount > 0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = FoliumIcons.BookmarkBorder,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${item.annotationCount}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onToggleFavorite,
                            modifier = Modifier.testTag("favorite_book_${book.id}")
                        ) {
                            Icon(
                                imageVector = if (book.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = if (book.isFavorite) s.removeFromFavorites else s.addToFavorites,
                                modifier = Modifier.size(19.dp),
                                tint = if (book.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { menuExpanded = true },
                                modifier = Modifier.testTag("book_menu_${book.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MoreVert,
                                    contentDescription = "${s.moreActions} ${book.title}",
                                    modifier = Modifier.size(19.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            BookCardOptionsMenu(
                                expanded = menuExpanded,
                                book = book,
                                onDismiss = { menuExpanded = false },
                                onMoveToSection = { target ->
                                    menuExpanded = false
                                    onMoveToSection(target)
                                },
                                onDeleteClick = {
                                    menuExpanded = false
                                    onDeleteClick()
                                }
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.padding(end = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = book.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = book.author,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 10.dp, top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LinearProgressIndicator(
                        progress = { book.progressFraction },
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.outlineVariant
                    )
                    val unitLabel = if (book.documentFormat == DocumentFormat.EPUB) {
                        s.chapterShort(book.currentUnit + 1, book.totalUnits)
                    } else {
                        s.pageShort(book.currentUnit + 1, book.totalUnits)
                    }
                    Text(
                        text = unitLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun MatteBookGridCard(
    item: BookWithAnnotationCount,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMoveToSection: (LibrarySection) -> Unit,
    onDeleteClick: () -> Unit
) {
    val book = item.book
    val s = LocalFolioStrings.current
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(282.dp)
            .testTag("book_card_${book.id}")
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Cover header area with format badge + favorite toggle
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
            ) {
                BookCoverThumbnail(
                    coverPath = book.coverPath,
                    title = book.title,
                    formatLabel = book.documentFormat.label,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 10.dp, end = 10.dp, top = 10.dp)
                )

                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 16.dp, top = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MatteFormatBadge(label = book.documentFormat.label)
                    if (item.annotationCount > 0) {
                        Surface(
                            shape = MaterialTheme.shapes.extraSmall,
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = FoliumIcons.BookmarkBorder,
                                    contentDescription = null,
                                    modifier = Modifier.size(12.dp),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${item.annotationCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 6.dp, end = 6.dp)
                        .testTag("favorite_book_${book.id}")
                ) {
                    Surface(
                        shape = androidx.compose.foundation.shape.CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Icon(
                            imageVector = if (book.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = if (book.isFavorite) s.removeFromFavorites else s.addToFavorites,
                            modifier = Modifier
                                .padding(6.dp)
                                .size(17.dp),
                            tint = if (book.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = book.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = book.author,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        LinearProgressIndicator(
                            progress = { book.progressFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.outlineVariant
                        )
                        val unitLabel = if (book.documentFormat == DocumentFormat.EPUB) {
                            s.chapterShort(book.currentUnit + 1, book.totalUnits)
                        } else {
                            s.pageShort(book.currentUnit + 1, book.totalUnits)
                        }
                        Text(
                            text = unitLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.testTag("book_menu_${book.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MoreVert,
                                contentDescription = "${s.moreActions} ${book.title}",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        BookCardOptionsMenu(
                            expanded = menuExpanded,
                            book = book,
                            onDismiss = { menuExpanded = false },
                            onMoveToSection = { target ->
                                menuExpanded = false
                                onMoveToSection(target)
                            },
                            onDeleteClick = {
                                menuExpanded = false
                                onDeleteClick()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun BookCardOptionsMenu(
    expanded: Boolean,
    book: BookEntity,
    onDismiss: () -> Unit,
    onMoveToSection: (LibrarySection) -> Unit,
    onDeleteClick: () -> Unit
) {
    val s = LocalFolioStrings.current
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        if (book.section != LibrarySection.BOOKS) {
            DropdownMenuItem(
                text = { Text(s.moveToBooks) },
                leadingIcon = {
                    Icon(
                        imageVector = FoliumIcons.MenuBook,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                onClick = { onMoveToSection(LibrarySection.BOOKS) },
                modifier = Modifier.testTag("move_to_books_${book.id}")
            )
        }
        if (book.section != LibrarySection.MANGA) {
            DropdownMenuItem(
                text = { Text(s.moveToManga) },
                leadingIcon = {
                    Icon(
                        imageVector = FoliumIcons.AutoStories,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                onClick = { onMoveToSection(LibrarySection.MANGA) },
                modifier = Modifier.testTag("move_to_manga_${book.id}")
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        DropdownMenuItem(
            text = {
                Text(
                    text = s.delete,
                    color = MaterialTheme.colorScheme.error
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = FoliumIcons.DeleteOutline,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.error
                )
            },
            onClick = onDeleteClick,
            modifier = Modifier.testTag("delete_book_${book.id}")
        )
    }
}

@Composable
private fun MatteLibraryNoteCard(
    item: AnnotationWithBook,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val ann = item.annotation
    val book = item.book
    val tone = HighlightTone.fromId(ann.toneId)

    Surface(
        modifier = modifier
            .widthIn(max = 680.dp)
            .fillMaxWidth()
            .testTag("library_note_card_${ann.id}")
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(tone.swatch)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = ann.unitLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    MatteFormatBadge(label = book.documentFormat.label)
                }

                if (ann.selectedText.isNotBlank()) {
                    Text(
                        text = "«${ann.selectedText}»",
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = NewsreaderFontFamily,
                            fontStyle = FontStyle.Italic
                        ),
                        maxLines = 5,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (ann.note.isNotBlank()) {
                    Text(
                        text = ann.note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = book.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyNotesState(
    hasSearch: Boolean,
    modifier: Modifier = Modifier
) {
    val s = LocalFolioStrings.current

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.widthIn(max = 360.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = FoliumIcons.BookmarkBorder,
                contentDescription = null,
                modifier = Modifier.size(44.dp),
                tint = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (hasSearch) s.noMatchesTitle else s.noNotesTitle,
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = if (hasSearch) s.noMatchesBody else s.noNotesBody,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EmptyLibraryState(
    hasSearchOrFilter: Boolean,
    modifier: Modifier = Modifier
) {
    val s = LocalFolioStrings.current

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.widthIn(max = 360.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = FoliumIcons.MenuBook,
                contentDescription = null,
                modifier = Modifier.size(44.dp),
                tint = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (hasSearchOrFilter) s.noMatchesTitle else s.emptyLibraryTitle,
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = if (hasSearchOrFilter) s.noMatchesBody else s.emptyLibraryBody,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
