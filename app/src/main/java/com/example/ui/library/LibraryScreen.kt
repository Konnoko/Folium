package com.example.ui.library

import android.app.Activity
import android.content.Intent
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.util.FoliumPerfMonitor
import java.io.File
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import com.example.ui.components.FoliumIcons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FavoriteBorder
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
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
import com.example.reader.TranslatorAvailability
import com.example.reader.TranslatorLauncher
import com.example.ui.components.LibrarySettingsSheet
import com.example.ui.components.MatteFormatBadge
import com.example.ui.components.TranslatorSettingsSheet
import com.example.ui.i18n.LocalFolioStrings
import com.example.ui.theme.FoliumMotion

private data class LibraryScreenMode(
    val isSeriesDetail: Boolean,
    val series: MangaSeriesGroup?
)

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
    var bookToRename by remember { mutableStateOf<BookEntity?>(null) }
    var seriesToRename by remember { mutableStateOf<MangaSeriesGroup?>(null) }
    var bookPendingCover by remember { mutableStateOf<BookEntity?>(null) }
    var savedItemToDelete by remember { mutableStateOf<AnnotationWithBook?>(null) }
    var selectedSeriesKey by rememberSaveable { mutableStateOf<String?>(null) }
    var favoritesExpanded by rememberSaveable { mutableStateOf(true) }
    var mangaTranslationsExpanded by rememberSaveable { mutableStateOf(false) }
    var mangaCropsExpanded by rememberSaveable { mutableStateOf(false) }

    val activeSeries = remember(
        uiState.favoriteDisplayItems,
        uiState.allDisplayItems,
        uiState.mangaDisplayItems,
        selectedSeriesKey
    ) {
        selectedSeriesKey?.let { key ->
            uiState.favoriteDisplayItems.asSequence()
                .filterIsInstance<LibraryDisplayItem.Series>()
                .firstOrNull { it.group.key == key }?.group
                ?: uiState.allDisplayItems.asSequence()
                    .filterIsInstance<LibraryDisplayItem.Series>()
                    .firstOrNull { it.group.key == key }?.group
                ?: uiState.mangaDisplayItems.asSequence()
                    .filterIsInstance<LibraryDisplayItem.Series>()
                    .firstOrNull { it.group.key == key }?.group
        }
    }
    LaunchedEffect(activeSeries, selectedSeriesKey) {
        if (selectedSeriesKey != null && activeSeries == null) {
            selectedSeriesKey = null
        }
    }

    var selectedTabIndex by rememberSaveable { mutableIntStateOf(uiState.selectedFilter.ordinal) }
    var displayedTabIndex by rememberSaveable { mutableIntStateOf(selectedTabIndex) }
    val indicatorPos = remember { Animatable(selectedTabIndex.toFloat()) }
    val transitionScrimAlpha = remember { Animatable(0f) }
    val contentRisePx = remember { Animatable(0f) }
    var tabTransitionJob by remember { mutableStateOf<Job?>(null) }
    val tabScope = rememberCoroutineScope()
    val allGridState = rememberLazyGridState()
    val booksGridState = rememberLazyGridState()
    val mangaGridState = rememberLazyGridState()
    val notesListState = rememberLazyListState()
    val density = LocalDensity.current

    val topRestThresholdPx = with(density) { 12.dp.roundToPx() }
    val hideOffsetThresholdPx = with(density) { 56.dp.roundToPx() }
    val showUpThresholdPx = with(density) { 24.dp.toPx() }
    val downTriggerSlopPx = with(density) { 6.dp.toPx() }
    val riseDistancePx = with(density) { 10.dp.toPx() }
    val swipeThresholdPx = with(density) { 48.dp.toPx() }
    val subfilterGuardHeightPx = with(density) { 58.dp.toPx() }
    val currentSelectedTabIndex by rememberUpdatedState(selectedTabIndex)

    val selectTab: (Int) -> Unit = { targetPage ->
        val clamped = targetPage.coerceIn(0, LibraryFilter.entries.lastIndex)
        if (clamped != selectedTabIndex) {
            val fromLabel = LibraryFilter.entries.getOrNull(selectedTabIndex)?.name ?: "?"
            val toLabel = LibraryFilter.entries.getOrNull(clamped)?.name ?: "?"
            selectedTabIndex = clamped
            viewModel.recordActiveFilter(LibraryFilter.entries[clamped])
            val activity = context as? Activity
            tabTransitionJob?.cancel()
            tabTransitionJob = tabScope.launch {
                FoliumPerfMonitor.startTabTransition(activity, "$fromLabel->$toLabel")
                try {
                    coroutineScope {
                        // Continuous calm underline glide across the full transition.
                        launch {
                            indicatorPos.animateTo(
                                targetValue = clamped.toFloat(),
                                animationSpec = tween(
                                    durationMillis = FoliumMotion.NOTION_TAB_INDICATOR_MS,
                                    easing = FoliumMotion.NotionGlideEasing
                                )
                            )
                        }
                        // Two-beat paper dissolve: flat background veil (zero offscreen saveLayer)
                        // -> silent swap between already-warm grids -> calm lift & 10dp settle.
                        val remainingOutMs = ((1f - transitionScrimAlpha.value) * FoliumMotion.NOTION_TAB_OUT_MS)
                            .toInt()
                            .coerceAtLeast(40)
                        transitionScrimAlpha.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(
                                durationMillis = remainingOutMs,
                                easing = FoliumMotion.NotionExitEasing
                            )
                        )
                        displayedTabIndex = clamped
                        contentRisePx.snapTo(riseDistancePx)
                        withFrameNanos { }
                        coroutineScope {
                            launch {
                                transitionScrimAlpha.animateTo(
                                    targetValue = 0f,
                                    animationSpec = tween(
                                        durationMillis = FoliumMotion.NOTION_TAB_IN_MS,
                                        easing = FoliumMotion.NotionGlideEasing
                                    )
                                )
                            }
                            launch {
                                contentRisePx.animateTo(
                                    targetValue = 0f,
                                    animationSpec = tween(
                                        durationMillis = FoliumMotion.NOTION_TAB_IN_MS,
                                        easing = FoliumMotion.NotionGlideEasing
                                    )
                                )
                            }
                        }
                    }
                } finally {
                    FoliumPerfMonitor.stopTabTransition()
                }
            }
        }
    }
    val currentSelectTab by rememberUpdatedState(selectTab)

    var isMenuHidden by rememberSaveable { mutableStateOf(false) }
    var upScrollAccumPx by remember { mutableFloatStateOf(0f) }
    var downScrollAccumPx by remember { mutableFloatStateOf(0f) }

    val currentIsAtTop by remember(uiState.booksSubFilter, topRestThresholdPx) {
        derivedStateOf {
            val filter = LibraryFilter.entries[selectedTabIndex]
            when {
                filter == LibraryFilter.ALL ->
                    allGridState.firstVisibleItemIndex == 0 &&
                        allGridState.firstVisibleItemScrollOffset <= topRestThresholdPx
                filter == LibraryFilter.BOOKS && uiState.booksSubFilter == BooksSubFilter.NOTES ->
                    notesListState.firstVisibleItemIndex == 0 &&
                        notesListState.firstVisibleItemScrollOffset <= topRestThresholdPx
                filter == LibraryFilter.BOOKS ->
                    booksGridState.firstVisibleItemIndex == 0 &&
                        booksGridState.firstVisibleItemScrollOffset <= topRestThresholdPx
                else ->
                    mangaGridState.firstVisibleItemIndex == 0 &&
                        mangaGridState.firstVisibleItemScrollOffset <= topRestThresholdPx
            }
        }
    }

    val currentPastHidePoint by remember(uiState.booksSubFilter, hideOffsetThresholdPx) {
        derivedStateOf {
            val filter = LibraryFilter.entries[selectedTabIndex]
            val (index, offset) = when {
                filter == LibraryFilter.ALL ->
                    allGridState.firstVisibleItemIndex to allGridState.firstVisibleItemScrollOffset
                filter == LibraryFilter.BOOKS && uiState.booksSubFilter == BooksSubFilter.NOTES ->
                    notesListState.firstVisibleItemIndex to notesListState.firstVisibleItemScrollOffset
                filter == LibraryFilter.BOOKS ->
                    booksGridState.firstVisibleItemIndex to booksGridState.firstVisibleItemScrollOffset
                else ->
                    mangaGridState.firstVisibleItemIndex to mangaGridState.firstVisibleItemScrollOffset
            }
            index >= 2 || (index >= 1 && offset >= hideOffsetThresholdPx)
        }
    }

    LaunchedEffect(currentIsAtTop, activeSeries) {
        if (currentIsAtTop || activeSeries != null) {
            isMenuHidden = false
            upScrollAccumPx = 0f
            downScrollAccumPx = 0f
        }
    }

    val collapsibleHeaderNestedScroll = remember(showUpThresholdPx, downTriggerSlopPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val dy = available.y
                if (dy < -0.5f) {
                    upScrollAccumPx = 0f
                    downScrollAccumPx += -dy
                    if (downScrollAccumPx >= downTriggerSlopPx && currentPastHidePoint) {
                        isMenuHidden = true
                    }
                } else if (dy > 0.5f) {
                    downScrollAccumPx = 0f
                    upScrollAccumPx += dy
                    if (upScrollAccumPx >= showUpThresholdPx) {
                        isMenuHidden = false
                    }
                }
                return Offset.Zero
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.recordActiveFilter(LibraryFilter.entries[selectedTabIndex])
    }

    val snackbarHostState = remember { SnackbarHostState() }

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

    val coverImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val target = bookPendingCover
        bookPendingCover = null
        if (uri != null && target != null) {
            viewModel.setCustomBookCover(
                book = target,
                imageUri = uri,
                successMessage = s.coverUpdatedMsg,
                errorMessage = s.coverUpdateErrorMsg
            )
        }
    }

    val launchCoverPicker: (BookEntity) -> Unit = remember(coverImagePicker) {
        { target ->
            bookPendingCover = target
            coverImagePicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
    }

    val folderTreePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            val rwFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            val persisted = runCatching {
                context.contentResolver.takePersistableUriPermission(treeUri, rwFlags)
                true
            }.getOrDefault(false)
            if (!persisted) {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        treeUri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
            viewModel.linkFoliumFolder(
                treeUri = treeUri,
                readyMsg = s.foliumFolderCreatedMsg,
                foundMsg = s.foliumFolderNewFoundMsg
            )
        }
    }

    var cachedAvailability by remember { mutableStateOf(TranslatorAvailability(false, false)) }
    var cachedFoliumPath by remember { mutableStateOf("") }
    var customKeyMasked by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(showSettingsSheet, showTranslatorSheet, prefs.foliumFolderUri) {
        if (showSettingsSheet || showTranslatorSheet) {
            cachedAvailability = withContext(Dispatchers.IO) {
                TranslatorLauncher.checkAvailability(context)
            }
        }
        if (showSettingsSheet) {
            val (path, masked) = withContext(Dispatchers.IO) {
                viewModel.foliumFolderDisplayPath(prefs.foliumFolderUri) to
                    com.example.data.local.UserGeminiKeyStore.maskedKey(context)
            }
            cachedFoliumPath = path
            customKeyMasked = masked
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            AnimatedVisibility(
                visible = activeSeries == null,
                enter = fadeIn(animationSpec = tween(180, easing = FoliumMotion.EditorialDecelEasing)),
                exit = fadeOut(animationSpec = tween(130, easing = FoliumMotion.EditorialExitEasing))
            ) {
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
        }
    ) { innerPadding ->
        val screenMode = remember(activeSeries) {
            LibraryScreenMode(
                isSeriesDetail = activeSeries != null,
                series = activeSeries
            )
        }
        val openSavedItem: (AnnotationWithBook) -> Unit = remember(onOpenBookAtUnit, viewModel, s.fileDeletedOpenError) {
            { savedItem ->
                val targetBook = savedItem.book
                if (savedItem.isBookAvailable && targetBook != null) {
                    onOpenBookAtUnit(targetBook.id, savedItem.annotation.unitIndex)
                } else {
                    viewModel.showStatus(s.fileDeletedOpenError)
                }
            }
        }
        val moveBookWithToast: (BookEntity, LibrarySection) -> Unit = remember(viewModel, s) {
            { book, targetSection ->
                val msg = if (targetSection == LibrarySection.BOOKS) {
                    s.movedToBooks(book.title)
                } else {
                    s.movedToManga(book.title)
                }
                viewModel.moveBookToSection(book, targetSection, msg)
            }
        }
        val onOpenSeriesCallback: (MangaSeriesGroup) -> Unit = remember { { selectedSeriesKey = it.key } }
        val onRenameSeriesCallback: (MangaSeriesGroup) -> Unit = remember { { seriesToRename = it } }
        val onChangeSeriesCoverCallback: (MangaSeriesGroup) -> Unit = remember(launchCoverPicker) {
            { group -> group.items.firstOrNull()?.item?.book?.let(launchCoverPicker) }
        }
        val onRenameBookCallback: (BookEntity) -> Unit = remember { { bookToRename = it } }
        val onDeleteBookCallback: (BookEntity) -> Unit = remember { { bookToDelete = it } }
        val onToggleSearchCallback: () -> Unit = remember(viewModel) {
            {
                showSearch = !showSearch
                if (!showSearch) viewModel.setSearchQuery("")
            }
        }
        val onOpenSettingsCallback: () -> Unit = remember { { showSettingsSheet = true } }

        AnimatedContent(
            targetState = screenMode,
            contentKey = { if (it.isSeriesDetail) "series_${it.series?.key}" else "library_main" },
            transitionSpec = {
                if (targetState.isSeriesDetail) {
                    (fadeIn(tween(200, easing = FoliumMotion.EditorialDecelEasing)) +
                        slideInHorizontally(tween(220, easing = FoliumMotion.EditorialDecelEasing)) { it / 10 })
                        .togetherWith(
                            fadeOut(tween(140, easing = FoliumMotion.EditorialExitEasing)) +
                                slideOutHorizontally(tween(160, easing = FoliumMotion.EditorialExitEasing)) { -it / 16 }
                        )
                } else {
                    (fadeIn(tween(200, easing = FoliumMotion.EditorialDecelEasing)) +
                        slideInHorizontally(tween(220, easing = FoliumMotion.EditorialDecelEasing)) { -it / 16 })
                        .togetherWith(
                            fadeOut(tween(140, easing = FoliumMotion.EditorialExitEasing)) +
                                slideOutHorizontally(tween(160, easing = FoliumMotion.EditorialExitEasing)) { it / 10 }
                        )
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .clipToBounds(),
            label = "library_root_transition"
        ) { mode ->
            val currentSeries = mode.series
            if (mode.isSeriesDetail && currentSeries != null) {
                MangaSeriesDetailView(
                    group = currentSeries,
                    onBack = { selectedSeriesKey = null },
                    onOpenBook = onOpenBook,
                    onToggleSeriesFavorite = { viewModel.toggleSeriesFavorite(currentSeries) },
                    onToggleFavorite = viewModel::toggleFavorite,
                    onMoveToSection = moveBookWithToast,
                    onRenameBook = onRenameBookCallback,
                    onChangeCover = launchCoverPicker,
                    onRequestDelete = onDeleteBookCallback,
                    onBulkDelete = { selected ->
                        viewModel.deleteBooks(selected, s.bulkDeleteSuccessMsg(selected.size))
                    }
                )
            } else {
                var tabBarHeightPx by remember { mutableIntStateOf(0) }
                val collapseState = animateFloatAsState(
                    targetValue = if (isMenuHidden) 1f else 0f,
                    animationSpec = FoliumMotion.CollapseSpring,
                    label = "tab_bar_collapse"
                )

                Column(modifier = Modifier.fillMaxSize()) {
                    // Fixed centered editorial "Folium" wordmark header — always stays visible
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .zIndex(2f)
                            .background(MaterialTheme.colorScheme.background)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = s.libraryTitle,
                                style = MaterialTheme.typography.displaySmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        HorizontalDivider(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .graphicsLayer { alpha = collapseState.value },
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                    }

                    // Pure GPU-driven collapse for All/Books/Manga: zero HorizontalPager or LazyGrid re-layout, zero offscreen saveLayer
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clipToBounds()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .zIndex(1f)
                                .onSizeChanged { size ->
                                    if (tabBarHeightPx != size.height) {
                                        tabBarHeightPx = size.height
                                    }
                                }
                                .graphicsLayer {
                                    translationY = -collapseState.value * tabBarHeightPx
                                }
                                .background(MaterialTheme.colorScheme.background)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                SlidingFilterTabBar(
                                    labels = listOf(s.filterAll, s.filterBooks, s.filterCbz),
                                    indicatorPositionProvider = { indicatorPos.value },
                                    onSelectTab = { targetPage ->
                                        if (!isMenuHidden) {
                                            selectTab(targetPage)
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 10.dp)
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    translationY = (1f - collapseState.value) * tabBarHeightPx
                                }
                        ) {
                            AnimatedVisibility(
                                visible = showSearch,
                                enter = expandVertically(animationSpec = tween(190, easing = FoliumMotion.EditorialDecelEasing)) +
                                    fadeIn(animationSpec = tween(160, easing = FoliumMotion.EditorialDecelEasing)),
                                exit = shrinkVertically(animationSpec = tween(150, easing = FoliumMotion.EditorialExitEasing)) +
                                    fadeOut(animationSpec = tween(120, easing = FoliumMotion.EditorialExitEasing))
                            ) {
                                OutlinedTextField(
                                    value = uiState.searchQuery,
                                    onValueChange = viewModel::setSearchQuery,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 8.dp)
                                        .testTag("library_search_input"),
                                    placeholder = { Text(s.searchPlaceholder) },
                                    singleLine = true,
                                    trailingIcon = {
                                        IconButton(
                                            onClick = {
                                                if (uiState.searchQuery.isNotEmpty()) {
                                                    viewModel.setSearchQuery("")
                                                } else {
                                                    showSearch = false
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Close,
                                                contentDescription = s.close,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    },
                                    shape = MaterialTheme.shapes.medium,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer
                                    )
                                )
                            }

                            val isGrid = prefs.libraryViewMode == LibraryViewMode.GRID
                            var pagerWidthPx by remember { mutableIntStateOf(0) }
                            val pagerWidthDp = with(density) { pagerWidthPx.toDp() }
                            val gridColumns = when {
                                isGrid && pagerWidthDp >= 720.dp -> 3
                                isGrid -> 2
                                pagerWidthDp >= 680.dp -> 2
                                else -> 1
                            }

                            val pageBgColor = MaterialTheme.colorScheme.background
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clipToBounds()
                                    .nestedScroll(collapsibleHeaderNestedScroll)
                                    .onSizeChanged { size ->
                                        if (pagerWidthPx != size.width) {
                                            pagerWidthPx = size.width
                                        }
                                    }
                                    .pointerInput(swipeThresholdPx, subfilterGuardHeightPx) {
                                        val touchSlop = viewConfiguration.touchSlop
                                        awaitEachGesture {
                                            val down = awaitFirstDown(
                                                requireUnconsumed = false,
                                                pass = PointerEventPass.Initial
                                            )
                                            // Yield to horizontal subfilter chip scrolling near the top of the Books tab
                                            val onBooksTopRow = currentSelectedTabIndex == LibraryFilter.BOOKS.ordinal &&
                                                booksGridState.firstVisibleItemIndex == 0 &&
                                                booksGridState.firstVisibleItemScrollOffset < subfilterGuardHeightPx.toInt() &&
                                                down.position.y < subfilterGuardHeightPx
                                            if (onBooksTopRow) {
                                                return@awaitEachGesture
                                            }
                                            val pointerId = down.id
                                            var totalDx = 0f
                                            var totalDy = 0f
                                            var isHorizontalSwipe = false
                                            var isVerticalScroll = false
                                            val maxIndex = LibraryFilter.entries.lastIndex
                                            val peekDenominator = (size.width * 0.45f).coerceAtLeast(1f)

                                            while (true) {
                                                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                                                val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                                if (!change.pressed) break
                                                val delta = change.position - change.previousPosition
                                                totalDx += delta.x
                                                totalDy += delta.y

                                                if (!isHorizontalSwipe && !isVerticalScroll) {
                                                    val absX = kotlin.math.abs(totalDx)
                                                    val absY = kotlin.math.abs(totalDy)
                                                    if (absX > touchSlop && absX > absY * 1.2f) {
                                                        isHorizontalSwipe = true
                                                        tabTransitionJob?.cancel()
                                                    } else if (absY > touchSlop && absY > absX * 1.2f) {
                                                        isVerticalScroll = true
                                                    }
                                                }

                                                if (isHorizontalSwipe) {
                                                    change.consume()
                                                    val base = currentSelectedTabIndex.toFloat()
                                                    val rawPeek = (-totalDx / peekDenominator).coerceIn(-0.32f, 0.32f)
                                                    val targetPos = (base + rawPeek).coerceIn(0f, maxIndex.toFloat())
                                                    tabScope.launch {
                                                        indicatorPos.snapTo(targetPos)
                                                    }
                                                }
                                            }

                                            if (isHorizontalSwipe) {
                                                val base = currentSelectedTabIndex
                                                val target = when {
                                                    kotlin.math.abs(totalDx) >= swipeThresholdPx && totalDx < 0f -> base + 1
                                                    kotlin.math.abs(totalDx) >= swipeThresholdPx && totalDx > 0f -> base - 1
                                                    else -> base
                                                }.coerceIn(0, maxIndex)

                                                if (target != base) {
                                                    currentSelectTab(target)
                                                } else {
                                                    tabScope.launch {
                                                        coroutineScope {
                                                            launch {
                                                                indicatorPos.animateTo(
                                                                    targetValue = base.toFloat(),
                                                                    animationSpec = tween(
                                                                        durationMillis = 220,
                                                                        easing = FoliumMotion.NotionGlideEasing
                                                                    )
                                                                )
                                                            }
                                                            if (transitionScrimAlpha.value > 0f) {
                                                                launch {
                                                                    transitionScrimAlpha.animateTo(
                                                                        targetValue = 0f,
                                                                        animationSpec = tween(
                                                                            durationMillis = 180,
                                                                            easing = FoliumMotion.NotionGlideEasing
                                                                        )
                                                                    )
                                                                }
                                                            }
                                                            if (contentRisePx.value > 0f) {
                                                                launch {
                                                                    contentRisePx.animateTo(
                                                                        targetValue = 0f,
                                                                        animationSpec = tween(
                                                                            durationMillis = 180,
                                                                            easing = FoliumMotion.NotionGlideEasing
                                                                        )
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                            ) {
                        LibraryFilter.entries.forEachIndexed { page, filter ->
                            val isDisplayed = displayedTabIndex == page
                            val isActivePage = isDisplayed
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .zIndex(if (isDisplayed) 1f else 0f)
                                    .graphicsLayer {
                                        translationY = if (isDisplayed) contentRisePx.value else 0f
                                    }
                                    .layout { measurable, constraints ->
                                        val placeable = measurable.measure(constraints)
                                        layout(placeable.width, placeable.height) {
                                            // Keep all 3 grids warm & measured so scroll positions persist,
                                            // but skip placing inactive tabs (0 draw cost, 0 hit-testing).
                                            if (isDisplayed) {
                                                placeable.place(0, 0)
                                            }
                                        }
                                    }
                            ) {
                        when (filter) {
                            LibraryFilter.ALL -> {
                                val allEmpty = uiState.allDisplayItems.isEmpty() &&
                                    uiState.favoriteDisplayItems.isEmpty()
                                if (allEmpty) {
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 20.dp, end = 20.dp, top = 8.dp),
                                            horizontalArrangement = Arrangement.End,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            LibraryActionControls(
                                                showSearch = showSearch,
                                                onToggleSearch = onToggleSearchCallback,
                                                isGrid = isGrid,
                                                onToggleGrid = viewModel::toggleLibraryViewMode,
                                                onOpenSettings = onOpenSettingsCallback,
                                                isActivePage = isActivePage
                                            )
                                        }
                                        EmptyLibraryState(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxWidth()
                                                .padding(32.dp),
                                            hasSearchOrFilter = uiState.searchQuery.isNotBlank()
                                        )
                                    }
                                } else {
                                    LazyVerticalGrid(
                                        state = allGridState,
                                        columns = GridCells.Fixed(gridColumns),
                                        modifier = Modifier.fillMaxSize(),
                                            contentPadding = PaddingValues(
                                                start = 20.dp,
                                                end = 20.dp,
                                                top = 8.dp,
                                                bottom = 128.dp
                                            ),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            if (uiState.favoriteDisplayItems.isNotEmpty()) {
                                                item(
                                                    key = "favorites_header",
                                                    span = { GridItemSpan(maxLineSpan) },
                                                    contentType = "section_header"
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        CollapsibleSectionHeader(
                                                            title = s.filterFavorites,
                                                            count = uiState.favoriteDisplayItems.size,
                                                            icon = Icons.Filled.Favorite,
                                                            expanded = favoritesExpanded,
                                                            onToggle = { favoritesExpanded = !favoritesExpanded },
                                                            testTag = "favorites_section_header",
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        LibraryActionControls(
                                                            showSearch = showSearch,
                                                            onToggleSearch = onToggleSearchCallback,
                                                            isGrid = isGrid,
                                                            onToggleGrid = viewModel::toggleLibraryViewMode,
                                                            onOpenSettings = onOpenSettingsCallback,
                                                            isActivePage = isActivePage
                                                        )
                                                    }
                                                }
                                                if (favoritesExpanded) {
                                                    items(
                                                        items = uiState.favoriteDisplayItems,
                                                        key = { "fav_${it.stableKey}" },
                                                        contentType = { if (it is LibraryDisplayItem.Series) "series_card" else "book_card" }
                                                    ) { displayItem ->
                                                        LibraryDisplayItemCard(
                                                            displayItem = displayItem,
                                                            isGrid = isGrid,
                                                            onOpenSeries = onOpenSeriesCallback,
                                                            onToggleSeriesFavorite = viewModel::toggleSeriesFavorite,
                                                            onRenameSeries = onRenameSeriesCallback,
                                                            onChangeSeriesCover = onChangeSeriesCoverCallback,
                                                            onOpenBook = onOpenBook,
                                                            onToggleFavorite = viewModel::toggleFavorite,
                                                            onMoveToSection = moveBookWithToast,
                                                            onRenameBook = onRenameBookCallback,
                                                            onChangeCover = launchCoverPicker,
                                                            onDeleteBook = onDeleteBookCallback
                                                        )
                                                    }
                                                }
                                                if (uiState.allDisplayItems.isNotEmpty()) {
                                                    item(
                                                        key = "favorites_divider",
                                                        span = { GridItemSpan(maxLineSpan) },
                                                        contentType = "divider"
                                                    ) {
                                                        HorizontalDivider(
                                                            modifier = Modifier.padding(vertical = 4.dp),
                                                            color = MaterialTheme.colorScheme.outlineVariant
                                                        )
                                                    }
                                                }
                                            } else {
                                                item(
                                                    key = "all_layout_header",
                                                    span = { GridItemSpan(maxLineSpan) },
                                                    contentType = "layout_toggle_header"
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.End,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        LibraryActionControls(
                                                            showSearch = showSearch,
                                                            onToggleSearch = onToggleSearchCallback,
                                                            isGrid = isGrid,
                                                            onToggleGrid = viewModel::toggleLibraryViewMode,
                                                            onOpenSettings = onOpenSettingsCallback,
                                                            isActivePage = isActivePage
                                                        )
                                                    }
                                                }
                                            }

                                            items(
                                                items = uiState.allDisplayItems,
                                                key = { it.stableKey },
                                                contentType = { if (it is LibraryDisplayItem.Series) "series_card" else "book_card" }
                                            ) { displayItem ->
                                                LibraryDisplayItemCard(
                                                    displayItem = displayItem,
                                                    isGrid = isGrid,
                                                    onOpenSeries = onOpenSeriesCallback,
                                                    onToggleSeriesFavorite = viewModel::toggleSeriesFavorite,
                                                    onRenameSeries = onRenameSeriesCallback,
                                                    onChangeSeriesCover = onChangeSeriesCoverCallback,
                                                    onOpenBook = onOpenBook,
                                                    onToggleFavorite = viewModel::toggleFavorite,
                                                    onMoveToSection = moveBookWithToast,
                                                    onRenameBook = onRenameBookCallback,
                                                    onChangeCover = launchCoverPicker,
                                                    onDeleteBook = onDeleteBookCallback
                                                )
                                            }
                                        }
                                    }
                                }

                            LibraryFilter.BOOKS -> {
                                // Books sub-filter row anchored INSIDE the Books page so All<->Books never shifts vertically!
                                Column(modifier = Modifier.fillMaxSize()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .horizontalScroll(rememberScrollState())
                                                .testTag("books_subfilter_row"),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            BooksSubFilter.entries.forEach { subFilter ->
                                                val subLabel = when (subFilter) {
                                                    BooksSubFilter.ALL -> s.filterAll
                                                    BooksSubFilter.PDF -> s.filterPdf
                                                    BooksSubFilter.EPUB -> s.filterEpub
                                                    BooksSubFilter.NOTES -> s.filterAnnotated
                                                }
                                                val subSelected = uiState.booksSubFilter == subFilter
                                                val subShape = MaterialTheme.shapes.small
                                                val subBg = if (subSelected) {
                                                    MaterialTheme.colorScheme.secondaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.surface
                                                }
                                                val subFg = if (subSelected) {
                                                    MaterialTheme.colorScheme.onSecondaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                                val subBorder = if (subSelected) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.outlineVariant
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("books_subfilter_${subFilter.name.lowercase()}")
                                                        .clip(subShape)
                                                        .background(subBg, subShape)
                                                        .border(1.dp, subBorder, subShape)
                                                        .clickable { viewModel.setBooksSubFilter(subFilter) },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = subLabel,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = if (subSelected) FontWeight.SemiBold else FontWeight.Medium,
                                                        color = subFg,
                                                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
                                                    )
                                                }
                                            }
                                        }

                                        LibraryActionControls(
                                            showSearch = showSearch,
                                            onToggleSearch = onToggleSearchCallback,
                                            isGrid = isGrid,
                                            onToggleGrid = viewModel::toggleLibraryViewMode,
                                            onOpenSettings = onOpenSettingsCallback,
                                            isActivePage = isActivePage
                                        )
                                    }

                                    val subFilter = uiState.booksSubFilter
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        if (subFilter == BooksSubFilter.NOTES) {
                                            if (uiState.bookNotes.isEmpty()) {
                                                EmptyNotesState(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .padding(32.dp),
                                                    hasSearch = uiState.searchQuery.isNotBlank()
                                                )
                                            } else {
                                                LazyColumn(
                                                    state = notesListState,
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .testTag("notes_vertical_list"),
                                                    contentPadding = PaddingValues(
                                                        start = 20.dp,
                                                        end = 20.dp,
                                                        top = 12.dp,
                                                        bottom = 128.dp
                                                    ),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                                ) {
                                                    listItems(
                                                        items = uiState.bookNotes,
                                                        key = { it.annotation.id },
                                                        contentType = { "note_card" }
                                                    ) { noteItem ->
                                                        SavedLibraryItemCard(
                                                            item = noteItem,
                                                            onClick = { openSavedItem(noteItem) },
                                                            onRequestDelete = { savedItemToDelete = noteItem }
                                                        )
                                                    }
                                                }
                                            }
                                        } else if (uiState.booksDisplayItems.isEmpty()) {
                                            EmptyLibraryState(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(32.dp),
                                                hasSearchOrFilter = true
                                            )
                                        } else {
                                            LazyVerticalGrid(
                                                state = booksGridState,
                                                columns = GridCells.Fixed(gridColumns),
                                                modifier = Modifier.fillMaxSize(),
                                                    contentPadding = PaddingValues(
                                                        start = 20.dp,
                                                        end = 20.dp,
                                                        top = 12.dp,
                                                        bottom = 128.dp
                                                    ),
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                                ) {
                                                    items(
                                                        items = uiState.booksDisplayItems,
                                                        key = { it.stableKey },
                                                        contentType = { "book_card" }
                                                    ) { displayItem ->
                                                        LibraryDisplayItemCard(
                                                            displayItem = displayItem,
                                                            isGrid = isGrid,
                                                            onOpenSeries = onOpenSeriesCallback,
                                                            onToggleSeriesFavorite = viewModel::toggleSeriesFavorite,
                                                            onRenameSeries = onRenameSeriesCallback,
                                                            onChangeSeriesCover = onChangeSeriesCoverCallback,
                                                            onOpenBook = onOpenBook,
                                                            onToggleFavorite = viewModel::toggleFavorite,
                                                            onMoveToSection = moveBookWithToast,
                                                            onRenameBook = onRenameBookCallback,
                                                            onChangeCover = launchCoverPicker,
                                                            onDeleteBook = onDeleteBookCallback
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                            LibraryFilter.MANGA -> {
                                val hasAnyMangaSaved = uiState.mangaTranslations.isNotEmpty() ||
                                    uiState.mangaCrops.isNotEmpty()
                                if (uiState.mangaDisplayItems.isEmpty() && !hasAnyMangaSaved) {
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 20.dp, end = 20.dp, top = 8.dp),
                                            horizontalArrangement = Arrangement.End,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            LibraryActionControls(
                                                showSearch = showSearch,
                                                onToggleSearch = onToggleSearchCallback,
                                                isGrid = isGrid,
                                                onToggleGrid = viewModel::toggleLibraryViewMode,
                                                onOpenSettings = onOpenSettingsCallback,
                                                isActivePage = isActivePage
                                            )
                                        }
                                        EmptyLibraryState(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxWidth()
                                                .padding(32.dp),
                                            hasSearchOrFilter = true
                                        )
                                    }
                                } else {
                                    LazyVerticalGrid(
                                        state = mangaGridState,
                                        columns = GridCells.Fixed(gridColumns),
                                        modifier = Modifier.fillMaxSize(),
                                            contentPadding = PaddingValues(
                                                start = 20.dp,
                                                end = 20.dp,
                                                top = 8.dp,
                                                bottom = 128.dp
                                            ),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            item(
                                                key = "manga_layout_header",
                                                span = { GridItemSpan(maxLineSpan) },
                                                contentType = "layout_toggle_header"
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.End,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    LibraryActionControls(
                                                        showSearch = showSearch,
                                                        onToggleSearch = onToggleSearchCallback,
                                                        isGrid = isGrid,
                                                        onToggleGrid = viewModel::toggleLibraryViewMode,
                                                        onOpenSettings = onOpenSettingsCallback,
                                                        isActivePage = isActivePage
                                                    )
                                                }
                                            }

                                            items(
                                                items = uiState.mangaDisplayItems,
                                                key = { it.stableKey },
                                                contentType = { if (it is LibraryDisplayItem.Series) "series_card" else "book_card" }
                                            ) { displayItem ->
                                                LibraryDisplayItemCard(
                                                    displayItem = displayItem,
                                                    isGrid = isGrid,
                                                    onOpenSeries = onOpenSeriesCallback,
                                                    onToggleSeriesFavorite = viewModel::toggleSeriesFavorite,
                                                    onRenameSeries = onRenameSeriesCallback,
                                                    onChangeSeriesCover = onChangeSeriesCoverCallback,
                                                    onOpenBook = onOpenBook,
                                                    onToggleFavorite = viewModel::toggleFavorite,
                                                    onMoveToSection = moveBookWithToast,
                                                    onRenameBook = onRenameBookCallback,
                                                    onChangeCover = launchCoverPicker,
                                                    onDeleteBook = onDeleteBookCallback
                                                )
                                            }

                                            item(
                                                key = "manga_saved_divider",
                                                span = { GridItemSpan(maxLineSpan) },
                                                contentType = "divider"
                                            ) {
                                                HorizontalDivider(
                                                    modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                                                    color = MaterialTheme.colorScheme.outlineVariant
                                                )
                                            }

                                            item(
                                                key = "manga_translations_header",
                                                span = { GridItemSpan(maxLineSpan) },
                                                contentType = "section_header"
                                            ) {
                                                CollapsibleSectionHeader(
                                                    title = s.mangaTranslationsSection,
                                                    count = uiState.mangaTranslations.size,
                                                    icon = FoliumIcons.Translate,
                                                    expanded = mangaTranslationsExpanded,
                                                    onToggle = { mangaTranslationsExpanded = !mangaTranslationsExpanded },
                                                    testTag = "manga_translations_section_header"
                                                )
                                            }
                                            if (mangaTranslationsExpanded) {
                                                if (uiState.mangaTranslations.isEmpty()) {
                                                    item(
                                                        key = "manga_translations_empty",
                                                        span = { GridItemSpan(maxLineSpan) },
                                                        contentType = "empty_inline"
                                                    ) {
                                                        InlineEmptySectionNote(text = s.emptyTranslationsBody)
                                                    }
                                                } else {
                                                    items(
                                                        items = uiState.mangaTranslations,
                                                        key = { "tr_${it.annotation.id}" },
                                                        span = { GridItemSpan(maxLineSpan) },
                                                        contentType = { "saved_item" }
                                                    ) { savedItem ->
                                                        SavedLibraryItemCard(
                                                            item = savedItem,
                                                            onClick = { openSavedItem(savedItem) },
                                                            onRequestDelete = { savedItemToDelete = savedItem }
                                                        )
                                                    }
                                                }
                                            }

                                            item(
                                                key = "manga_crops_header",
                                                span = { GridItemSpan(maxLineSpan) },
                                                contentType = "section_header"
                                            ) {
                                                CollapsibleSectionHeader(
                                                    title = s.mangaCropsSection,
                                                    count = uiState.mangaCrops.size,
                                                    icon = FoliumIcons.Crop,
                                                    expanded = mangaCropsExpanded,
                                                    onToggle = { mangaCropsExpanded = !mangaCropsExpanded },
                                                    testTag = "manga_crops_section_header"
                                                )
                                            }
                                            if (mangaCropsExpanded) {
                                                if (uiState.mangaCrops.isEmpty()) {
                                                    item(
                                                        key = "manga_crops_empty",
                                                        span = { GridItemSpan(maxLineSpan) },
                                                        contentType = "empty_inline"
                                                    ) {
                                                        InlineEmptySectionNote(text = s.emptyCropsBody)
                                                    }
                                                } else {
                                                    items(
                                                        items = uiState.mangaCrops,
                                                        key = { "crop_${it.annotation.id}" },
                                                        span = { GridItemSpan(maxLineSpan) },
                                                        contentType = { "saved_item" }
                                                    ) { savedItem ->
                                                        SavedLibraryItemCard(
                                                            item = savedItem,
                                                            onClick = { openSavedItem(savedItem) },
                                                            onRequestDelete = { savedItemToDelete = savedItem }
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
                            // Single flat background veil for Notion-style paper dissolve (zero offscreen saveLayer).
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .zIndex(2f)
                                    .drawBehind {
                                        val a = transitionScrimAlpha.value
                                        if (a > 0.001f) {
                                            drawRect(color = pageBgColor.copy(alpha = a))
                                        }
                                    }
                            )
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

    LibrarySettingsSheet(
        visible = showSettingsSheet,
        preferences = prefs,
        availability = cachedAvailability,
        foliumFolderPath = cachedFoliumPath,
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
        onToggleShowReaderOcrButton = viewModel::setShowReaderOcrButton,
        customGeminiKeyMasked = customKeyMasked,
        onSaveCustomGeminiKey = { rawKey ->
            val ok = com.example.data.local.UserGeminiKeyStore.saveKey(context, rawKey)
            if (ok) {
                customKeyMasked = com.example.data.local.UserGeminiKeyStore.maskedKey(context)
                viewModel.showStatus(s.customGeminiKeySavedMsg)
            }
            ok
        },
        onClearCustomGeminiKey = {
            com.example.data.local.UserGeminiKeyStore.clearKey(context)
            customKeyMasked = null
            viewModel.showStatus(s.customGeminiKeyClearedMsg)
        },
        onDismiss = { showSettingsSheet = false }
    )

    TranslatorSettingsSheet(
        visible = showTranslatorSheet,
        currentPreference = prefs.translatorPreference,
        availability = cachedAvailability,
        onSelectPreference = {
            viewModel.setTranslatorPreference(it)
            showTranslatorSheet = false
        },
        onDismiss = { showTranslatorSheet = false }
    )

    bookToRename?.let { pending ->
        RenameDocumentDialog(
            title = s.renameDialogTitle,
            initialValue = pending.title,
            onConfirm = { newTitle ->
                viewModel.renameBook(pending, newTitle, s.renamedSuccessMsg)
                bookToRename = null
            },
            onDismiss = { bookToRename = null }
        )
    }

    seriesToRename?.let { pendingSeries ->
        RenameDocumentDialog(
            title = s.renameSeriesDialogTitle,
            initialValue = pendingSeries.title,
            onConfirm = { newTitle ->
                viewModel.renameMangaSeries(
                    chapters = pendingSeries.items.map { it.item.book },
                    newSeriesTitle = newTitle,
                    successMessage = s.renamedSuccessMsg
                )
                seriesToRename = null
            },
            onDismiss = { seriesToRename = null }
        )
    }

    savedItemToDelete?.let { pending ->
        AlertDialog(
            onDismissRequest = { savedItemToDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(s.deleteSavedItemTitle, style = MaterialTheme.typography.titleLarge) },
            text = { Text(s.deleteSavedItemBody, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteSavedAnnotation(pending.annotation.id, s.annotationDeleted)
                        savedItemToDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_saved_item_button")
                ) {
                    Text(s.delete, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { savedItemToDelete = null }) {
                    Text(s.cancel)
                }
            }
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
                        viewModel.deleteBook(pending, s.documentDeleted)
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
}

@Composable
private fun SlidingFilterTabBar(
    labels: List<String>,
    indicatorPositionProvider: () -> Float,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val trackBg = MaterialTheme.colorScheme.surfaceContainer
    val trackBorder = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    val pillColor = MaterialTheme.colorScheme.primary
    val activeText = MaterialTheme.colorScheme.onPrimary
    val inactiveText = MaterialTheme.colorScheme.onSurfaceVariant
    val labelStyle = MaterialTheme.typography.labelLarge
    val count = labels.size.coerceAtLeast(1)
    val maxPageIndex = (count - 1).toFloat()

    // Full concentric stadium capsule track + sliding pill (draw-phase & graphicsLayer only: zero per-frame recomposition).
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .drawBehind {
                val trackHeightPx = 44.dp.toPx().coerceAtMost(size.height)
                val trackTopPx = (size.height - trackHeightPx) * 0.5f
                val trackRadiusPx = trackHeightPx * 0.5f
                val strokeWidthPx = 1.dp.toPx()
                val halfStrokePx = strokeWidthPx * 0.5f

                drawRoundRect(
                    color = trackBg,
                    topLeft = Offset(x = 0f, y = trackTopPx),
                    size = Size(width = size.width, height = trackHeightPx),
                    cornerRadius = CornerRadius(trackRadiusPx, trackRadiusPx)
                )
                drawRoundRect(
                    color = trackBorder,
                    topLeft = Offset(x = halfStrokePx, y = trackTopPx + halfStrokePx),
                    size = Size(
                        width = (size.width - strokeWidthPx).coerceAtLeast(1f),
                        height = (trackHeightPx - strokeWidthPx).coerceAtLeast(1f)
                    ),
                    cornerRadius = CornerRadius(trackRadiusPx, trackRadiusPx),
                    style = Stroke(width = strokeWidthPx)
                )

                val insetPx = 4.dp.toPx()
                val pillHeightPx = (trackHeightPx - insetPx * 2f).coerceAtLeast(1f)
                val pillRadiusPx = pillHeightPx * 0.5f
                val innerTrackWidthPx = (size.width - insetPx * 2f).coerceAtLeast(1f)
                val pillWidthPx = innerTrackWidthPx / count
                val clampedOffset = indicatorPositionProvider().coerceIn(0f, maxPageIndex)
                val pillLeftPx = insetPx + clampedOffset * pillWidthPx
                val pillTopPx = trackTopPx + insetPx

                drawRoundRect(
                    color = pillColor,
                    topLeft = Offset(x = pillLeftPx, y = pillTopPx),
                    size = Size(width = pillWidthPx, height = pillHeightPx),
                    cornerRadius = CornerRadius(pillRadiusPx, pillRadiusPx)
                )
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp)
        ) {
            labels.forEachIndexed { index, label ->
                val filter = LibraryFilter.entries.getOrNull(index)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("filter_chip_${filter?.name?.lowercase() ?: index}")
                        .clip(CircleShape)
                        .clickable { onSelectTab(index) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = labelStyle,
                        fontWeight = FontWeight.Medium,
                        color = inactiveText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(horizontal = 10.dp)
                            .graphicsLayer {
                                val pos = indicatorPositionProvider().coerceIn(0f, maxPageIndex)
                                alpha = kotlin.math.abs(pos - index).coerceIn(0f, 1f)
                            }
                    )
                    Text(
                        text = label,
                        style = labelStyle,
                        fontWeight = FontWeight.Medium,
                        color = activeText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(horizontal = 10.dp)
                            .clearAndSetSemantics {}
                            .graphicsLayer {
                                val pos = indicatorPositionProvider().coerceIn(0f, maxPageIndex)
                                alpha = (1f - kotlin.math.abs(pos - index)).coerceIn(0f, 1f)
                            }
                    )
                }
            }
        }
    }
}

@Composable
private fun LibraryActionControls(
    showSearch: Boolean,
    onToggleSearch: () -> Unit,
    isGrid: Boolean,
    onToggleGrid: () -> Unit,
    onOpenSettings: () -> Unit,
    isActivePage: Boolean,
    modifier: Modifier = Modifier
) {
    val s = LocalFolioStrings.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onToggleSearch,
            modifier = if (isActivePage) Modifier.testTag("search_toggle_button") else Modifier
        ) {
            Icon(
                imageVector = if (showSearch) Icons.Outlined.Close else Icons.Outlined.Search,
                contentDescription = s.search,
                modifier = Modifier.size(20.dp),
                tint = if (showSearch) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
        IconButton(
            onClick = onToggleGrid,
            modifier = if (isActivePage) Modifier.testTag("layout_toggle_button") else Modifier
        ) {
            Icon(
                imageVector = if (isGrid) FoliumIcons.ViewAgenda else FoliumIcons.GridView,
                contentDescription = if (isGrid) s.viewList else s.viewGrid,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(
            onClick = onOpenSettings,
            modifier = if (isActivePage) Modifier.testTag("library_settings_button") else Modifier
        ) {
            Icon(
                imageVector = Icons.Outlined.Settings,
                contentDescription = s.settings,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LibraryDisplayItemCard(
    displayItem: LibraryDisplayItem,
    isGrid: Boolean,
    modifier: Modifier = Modifier,
    onOpenSeries: (MangaSeriesGroup) -> Unit,
    onToggleSeriesFavorite: (MangaSeriesGroup) -> Unit,
    onRenameSeries: (MangaSeriesGroup) -> Unit,
    onChangeSeriesCover: (MangaSeriesGroup) -> Unit,
    onOpenBook: (Long) -> Unit,
    onToggleFavorite: (BookEntity) -> Unit,
    onMoveToSection: (BookEntity, LibrarySection) -> Unit,
    onRenameBook: (BookEntity) -> Unit,
    onChangeCover: (BookEntity) -> Unit,
    onDeleteBook: (BookEntity) -> Unit
) {
    when (displayItem) {
        is LibraryDisplayItem.Series -> {
            val group = displayItem.group
            if (isGrid) {
                MatteSeriesGridCard(
                    group = group,
                    modifier = modifier,
                    onClick = { onOpenSeries(group) },
                    onToggleFavorite = { onToggleSeriesFavorite(group) },
                    onRenameSeries = { onRenameSeries(group) },
                    onChangeCover = { onChangeSeriesCover(group) }
                )
            } else {
                MatteSeriesListCard(
                    group = group,
                    modifier = modifier,
                    onClick = { onOpenSeries(group) },
                    onToggleFavorite = { onToggleSeriesFavorite(group) },
                    onRenameSeries = { onRenameSeries(group) },
                    onChangeCover = { onChangeSeriesCover(group) }
                )
            }
        }
        is LibraryDisplayItem.Single -> {
            val item = displayItem.item
            if (isGrid) {
                MatteBookGridCard(
                    item = item,
                    modifier = modifier,
                    onClick = { onOpenBook(item.book.id) },
                    onToggleFavorite = { onToggleFavorite(item.book) },
                    onMoveToSection = { target -> onMoveToSection(item.book, target) },
                    onRenameClick = { onRenameBook(item.book) },
                    onChangeCoverClick = { onChangeCover(item.book) },
                    onDeleteClick = { onDeleteBook(item.book) }
                )
            } else {
                MatteBookListCard(
                    item = item,
                    modifier = modifier,
                    onClick = { onOpenBook(item.book.id) },
                    onToggleFavorite = { onToggleFavorite(item.book) },
                    onMoveToSection = { target -> onMoveToSection(item.book, target) },
                    onRenameClick = { onRenameBook(item.book) },
                    onChangeCoverClick = { onChangeCover(item.book) },
                    onDeleteClick = { onDeleteBook(item.book) }
                )
            }
        }
    }
}

@Composable
private fun InlineEmptySectionNote(text: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
        )
    }
}

@Composable
internal fun BookCoverThumbnail(
    coverPath: String?,
    title: String,
    formatLabel: String,
    modifier: Modifier = Modifier,
    maxDimPx: Int = 460
) {
    val context = LocalContext.current
    val shape = MaterialTheme.shapes.small
    var loadFailed by remember(coverPath) { mutableStateOf(false) }

    val imageRequest = remember(context, coverPath, maxDimPx) {
        coverPath?.takeIf { it.isNotBlank() }?.let { path ->
            ImageRequest.Builder(context)
                .data(File(path))
                .size(maxDimPx, maxDimPx)
                .precision(Precision.INEXACT)
                .allowRgb565(true)
                .memoryCacheKey("$path|$maxDimPx")
                .diskCacheKey(path)
                .build()
        }
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
    ) {
        if (imageRequest != null && !loadFailed) {
            AsyncImage(
                model = imageRequest,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                onError = { loadFailed = true },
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
internal fun NotePanelCaptureThumbnail(
    imagePath: String,
    modifier: Modifier = Modifier,
    maxHeight: androidx.compose.ui.unit.Dp = 180.dp
) {
    val s = LocalFolioStrings.current
    val context = LocalContext.current
    val shape = MaterialTheme.shapes.small
    var loadFailed by remember(imagePath) { mutableStateOf(false) }

    if (imagePath.isBlank() || loadFailed) return

    val imageRequest = remember(context, imagePath) {
        ImageRequest.Builder(context)
            .data(File(imagePath))
            .size(960, 960)
            .precision(Precision.INEXACT)
            .allowRgb565(true)
            .memoryCacheKey(imagePath)
            .diskCacheKey(imagePath)
            .build()
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(6.dp),
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = imageRequest,
            contentDescription = s.favoriteCropContentDesc,
            contentScale = ContentScale.Fit,
            onError = { loadFailed = true },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp, max = maxHeight)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MatteBookListCard(
    item: BookWithAnnotationCount,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMoveToSection: (LibrarySection) -> Unit,
    onRenameClick: () -> Unit,
    onChangeCoverClick: () -> Unit,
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
            .combinedClickable(
                onClick = onClick,
                onLongClick = { menuExpanded = true }
            ),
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
                maxDimPx = 320,
                modifier = Modifier
                    .width(74.dp)
                    .height(108.dp)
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
                                onRenameClick = {
                                    menuExpanded = false
                                    onRenameClick()
                                },
                                onChangeCoverClick = {
                                    menuExpanded = false
                                    onChangeCoverClick()
                                },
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MatteBookGridCard(
    item: BookWithAnnotationCount,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMoveToSection: (LibrarySection) -> Unit,
    onRenameClick: () -> Unit,
    onChangeCoverClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val book = item.book
    val s = LocalFolioStrings.current
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(328.dp)
            .testTag("book_card_${book.id}")
            .clip(MaterialTheme.shapes.medium)
            .combinedClickable(
                onClick = onClick,
                onLongClick = { menuExpanded = true }
            ),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Centered portrait cover preview area with format badge + favorite toggle
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(198.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.55f))
            ) {
                BookCoverThumbnail(
                    coverPath = book.coverPath,
                    title = book.title,
                    formatLabel = book.documentFormat.label,
                    maxDimPx = 460,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(top = 6.dp, bottom = 2.dp)
                        .width(118.dp)
                        .height(170.dp)
                )

                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 10.dp, top = 10.dp),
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
                        .padding(top = 2.dp, end = 2.dp)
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
                            onRenameClick = {
                                menuExpanded = false
                                onRenameClick()
                            },
                            onChangeCoverClick = {
                                menuExpanded = false
                                onChangeCoverClick()
                            },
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
    onRenameClick: () -> Unit,
    onChangeCoverClick: () -> Unit,
    onMoveToSection: (LibrarySection) -> Unit,
    onDeleteClick: () -> Unit
) {
    val s = LocalFolioStrings.current
    if (!expanded) return
    DropdownMenu(
        expanded = true,
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        DropdownMenuItem(
            text = { Text(s.renameAction) },
            leadingIcon = {
                Icon(
                    imageVector = FoliumIcons.Edit,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            },
            onClick = onRenameClick,
            modifier = Modifier.testTag("rename_book_${book.id}")
        )
        DropdownMenuItem(
            text = { Text(s.changeCoverAction) },
            leadingIcon = {
                Icon(
                    imageVector = FoliumIcons.PhotoLibrary,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            },
            onClick = onChangeCoverClick,
            modifier = Modifier.testTag("change_cover_${book.id}")
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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
