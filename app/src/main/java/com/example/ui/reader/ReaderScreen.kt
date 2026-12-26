package com.example.ui.reader

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import com.example.ui.components.FoliumIcons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.UserGeminiKeyStore
import com.example.data.model.AnnotationEntity
import com.example.data.model.DocumentFormat
import com.example.data.model.LibrarySection
import com.example.data.model.ReadingTheme
import com.example.reader.CloudImageTranslator
import com.example.reader.CloudTranslationResult
import com.example.reader.CloudTranslationStage
import com.example.reader.EpubBlockType
import com.example.reader.NormRect
import com.example.reader.OcrCropGeometry
import com.example.reader.SelectionGranularity
import com.example.reader.TranslatorAvailability
import com.example.reader.TranslatorLaunchResult
import com.example.reader.TranslatorLauncher
import com.example.reader.TranslatorTarget
import com.example.ui.components.CloudTranslationSheet
import com.example.ui.components.OcrCropOverlay
import com.example.ui.components.SaveExternalDocumentSheet
import com.example.ui.components.TranslatorNotInstalledDialog
import com.example.ui.components.TranslatorSettingsSheet
import com.example.ui.i18n.LocalFolioStrings
import com.example.ui.theme.FolioReaderTheme
import com.example.ui.theme.FoliumMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Matte black reading filter for PDF bitmaps: #FFFFFF -> #141414, #000000 -> #EAE7E0
private val MatteDarkPdfMatrix = ColorMatrix(
    floatArrayOf(
        -0.84f, 0f, 0f, 0f, 234f,
        0f, -0.83f, 0f, 0f, 231f,
        0f, 0f, -0.80f, 0f, 224f,
        0f, 0f, 0f, 1f, 0f
    )
)

// Pure AMOLED black reading filter for PDF bitmaps: #FFFFFF -> #000000, #000000 -> #E6E4DF
private val AmoledPdfMatrix = ColorMatrix(
    floatArrayOf(
        -0.90f, 0f, 0f, 0f, 230f,
        0f, -0.89f, 0f, 0f, 228f,
        0f, 0f, -0.87f, 0f, 223f,
        0f, 0f, 0f, 1f, 0f
    )
)

private enum class CropOverlayMode {
    TRANSLATE,
    CROP
}

private data class PendingExternalTranslation(
    val target: TranslatorTarget,
    val quote: String,
    val unitIndex: Int,
    val initialClipboard: String?
)

private fun readClipboardText(context: Context): String? = runCatching {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        ?: return@runCatching null
    val clip = clipboard.primaryClip ?: return@runCatching null
    if (clip.itemCount <= 0) return@runCatching null
    clip.getItemAt(0)?.coerceToText(context)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
}.getOrNull()

@Composable
fun ReaderScreen(
    viewModel: ReaderViewModel,
    onBack: () -> Unit,
    onExternalSaved: (Long, Int) -> Unit = { _, _ -> }
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val s = LocalFolioStrings.current

    var showAnnotationsSheet by remember { mutableStateOf(false) }
    var showTocSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showSaveExternalSheet by remember { mutableStateOf(false) }
    var saveExternalError by remember { mutableStateOf<String?>(null) }
    var showTranslatorSheet by remember { mutableStateOf(false) }
    var dismissedSelectionGuideThisSession by remember { mutableStateOf(false) }
    var showCloudTranslateSheet by remember { mutableStateOf(false) }
    var isCloudTranslating by remember { mutableStateOf(false) }
    var cloudStage by remember { mutableStateOf(CloudTranslationStage.CROPPING) }
    var cloudTranslatedText by remember { mutableStateOf("") }
    var cloudNoTextDetected by remember { mutableStateOf(false) }
    var cloudErrorMessage by remember { mutableStateOf<String?>(null) }
    var cloudTargetLang by remember { mutableStateOf("es") }
    var cloudTranslateJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var cloudRunId by remember { mutableIntStateOf(0) }
    var isSavingCloudFavorite by remember { mutableStateOf(false) }
    var isCloudFavoriteSaved by remember { mutableStateOf(false) }
    var cloudFavoriteJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var lastCropMapped by remember { mutableStateOf<NormRect?>(null) }
    var lastCropPageIndex by remember { mutableStateOf(0) }
    var lastCropIsCbz by remember { mutableStateOf(false) }
    var missingTranslatorPrompt by remember { mutableStateOf<Pair<TranslatorTarget, String>?>(null) }
    var pendingExternalTranslation by remember { mutableStateOf<PendingExternalTranslation?>(null) }
    var detectedClipboardTranslation by remember { mutableStateOf<String?>(null) }
    var pendingTranslateTipAction by remember { mutableStateOf<Pair<TranslatorTarget, String>?>(null) }
    var viewingSavedAnnotation by remember { mutableStateOf<AnnotationEntity?>(null) }
    var resumeCheckTick by remember { mutableIntStateOf(0) }

    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val density = LocalDensity.current
    val book = uiState.book
    val isPdf = book?.documentFormat == DocumentFormat.PDF
    val isCbz = book?.documentFormat == DocumentFormat.CBZ

    var pageScale by remember(uiState.currentUnit, isCbz, uiState.pdfViewMode) { mutableFloatStateOf(1f) }
    var pageOffset by remember(uiState.currentUnit, isCbz, uiState.pdfViewMode) { mutableStateOf(Offset.Zero) }
    val maxPageScale = if (isCbz) 3.8f else 3.5f

    val applyPageTransform: (Offset, Float) -> Unit = { pan, zoom ->
        val newScale = (pageScale * zoom).coerceIn(1f, maxPageScale)
        pageScale = newScale
        pageOffset = if (newScale <= 1.01f) {
            Offset.Zero
        } else {
            val next = pageOffset + pan
            val maxPanX = 1200f * (newScale - 1f)
            val maxPanY = 1800f * (newScale - 1f)
            Offset(
                x = next.x.coerceIn(-maxPanX, maxPanX),
                y = next.y.coerceIn(-maxPanY, maxPanY)
            )
        }
    }

    val togglePageDoubleTapZoom: () -> Unit = {
        if (pageScale > 1.2f) {
            pageScale = 1f
            pageOffset = Offset.Zero
        } else {
            pageScale = 2f
        }
    }

    LaunchedEffect(pageScale, isPdf, uiState.pdfViewMode) {
        if (!isPdf || uiState.pdfViewMode != PdfViewMode.PAGE) return@LaunchedEffect
        if (pageScale >= 1.45f) {
            kotlinx.coroutines.delay(120L)
        }
        viewModel.updatePdfZoomScale(pageScale)
    }

    var showOcrCropOverlay by remember { mutableStateOf(false) }
    var cropOverlayMode by remember { mutableStateOf(CropOverlayMode.TRANSLATE) }
    var isSavingCropOnly by remember { mutableStateOf(false) }
    var activeCropBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var cropRectPx by remember { mutableStateOf<Rect?>(null) }
    var cropViewportW by remember { mutableFloatStateOf(0f) }
    var cropViewportH by remember { mutableFloatStateOf(0f) }

    var showReaderChrome by remember { mutableStateOf(true) }
    var chromeAutoHideToken by remember { mutableIntStateOf(0) }
    val isOverlayOrSheetOpen = showAnnotationsSheet ||
        showTocSheet ||
        showSettingsSheet ||
        showSaveExternalSheet ||
        showTranslatorSheet ||
        showCloudTranslateSheet ||
        showOcrCropOverlay ||
        uiState.showAnnotationEditor ||
        uiState.activeSelection != null ||
        (prefs.tapTurnPagesEnabled && !prefs.hasSeenTapZonesGuide) ||
        missingTranslatorPrompt != null ||
        detectedClipboardTranslation != null ||
        pendingTranslateTipAction != null ||
        viewingSavedAnnotation != null

    LaunchedEffect(
        showReaderChrome,
        chromeAutoHideToken,
        isOverlayOrSheetOpen,
        uiState.isLoading,
        uiState.errorMessage
    ) {
        if (uiState.isLoading || uiState.errorMessage != null) return@LaunchedEffect
        if (isOverlayOrSheetOpen) {
            if (!showReaderChrome) showReaderChrome = true
            return@LaunchedEffect
        }
        if (showReaderChrome) {
            kotlinx.coroutines.delay(4_000L)
            showReaderChrome = false
        }
    }

    val revealReaderChrome: () -> Unit = {
        if (!showReaderChrome) {
            showReaderChrome = true
            chromeAutoHideToken++
        }
    }

    LaunchedEffect(uiState.currentUnit, uiState.pdfViewMode) {
        if (showOcrCropOverlay) {
            showOcrCropOverlay = false
            activeCropBitmap = null
        }
    }

    BackHandler(enabled = showOcrCropOverlay) {
        if (!isSavingCropOnly) showOcrCropOverlay = false
    }

    val runBitmapOcr: (Bitmap) -> Unit = { bitmap ->
        activeCropBitmap = bitmap
        cropRectPx = null
        cropOverlayMode = CropOverlayMode.TRANSLATE
        showOcrCropOverlay = true
    }

    val runBitmapCropOnly: (Bitmap) -> Unit = { bitmap ->
        if (uiState.isExternalUnsaved) {
            viewModel.showStatus(s.externalSaveRequiredMsg)
        } else {
            activeCropBitmap = bitmap
            cropRectPx = null
            cropOverlayMode = CropOverlayMode.CROP
            showOcrCropOverlay = true
        }
    }

    val mapCurrentCropNorm: () -> Pair<Bitmap, NormRect>? = {
        val bmp = activeCropBitmap
        val rectPx = cropRectPx
        if (bmp == null || bmp.isRecycled || rectPx == null || cropViewportW <= 0f || cropViewportH <= 0f) {
            null
        } else {
            val padH = with(density) { (if (isCbz) 4.dp else 12.dp).toPx() }
            val padV = with(density) { (if (isCbz) 6.dp else 12.dp).toPx() }
            val mapped = OcrCropGeometry.screenRectToBitmapNormalized(
                cropLeft = rectPx.left,
                cropTop = rectPx.top,
                cropRight = rectPx.right,
                cropBottom = rectPx.bottom,
                viewportW = cropViewportW,
                viewportH = cropViewportH,
                padLeft = padH,
                padTop = padV,
                padRight = padH,
                padBottom = padV,
                bitmapW = bmp.width.toFloat(),
                bitmapH = bmp.height.toFloat(),
                scale = pageScale,
                offsetX = pageOffset.x,
                offsetY = pageOffset.y
            )
            if (mapped == null) {
                viewModel.showStatus(s.cloudTranslateNoTextTitle)
                null
            } else {
                bmp to mapped
            }
        }
    }

    val extractHighResRegionOrFallback: suspend (Bitmap, NormRect, com.example.data.model.BookEntity?, Int, Boolean) -> Pair<Bitmap, Boolean> =
        { fallbackBmp, mapped, currentBook, currentPageIndex, isCbzBook ->
            val highRes = if (currentBook != null) {
                val bookFile = java.io.File(currentBook.localPath)
                when {
                    isCbzBook -> com.example.reader.CbzEngine.renderPageRegionBitmap(
                        file = bookFile,
                        pageIndex = currentPageIndex,
                        normCrop = mapped,
                        maxDimensionPx = 4096
                    )
                    currentBook.documentFormat == DocumentFormat.PDF ->
                        com.example.reader.PdfEngine.renderPageRegionBitmap(
                            file = bookFile,
                            pageIndex = currentPageIndex,
                            normCrop = mapped,
                            maxDimensionPx = 3600
                        )
                    else -> null
                }
            } else {
                null
            }
            if (highRes != null) {
                highRes to true
            } else {
                val srcW = fallbackBmp.width.coerceAtLeast(1)
                val srcH = fallbackBmp.height.coerceAtLeast(1)
                val left = kotlin.math.round(mapped.left * srcW).toInt().coerceIn(0, (srcW - 1).coerceAtLeast(0))
                val top = kotlin.math.round(mapped.top * srcH).toInt().coerceIn(0, (srcH - 1).coerceAtLeast(0))
                val right = kotlin.math.round(mapped.right * srcW).toInt().coerceIn((left + 1).coerceAtMost(srcW), srcW)
                val bottom = kotlin.math.round(mapped.bottom * srcH).toInt().coerceIn((top + 1).coerceAtMost(srcH), srcH)
                val cropped = Bitmap.createBitmap(
                    fallbackBmp,
                    left,
                    top,
                    (right - left).coerceAtLeast(1),
                    (bottom - top).coerceAtLeast(1)
                )
                cropped to (cropped !== fallbackBmp)
            }
        }

    val runCloudTranslation: (Bitmap, NormRect, com.example.data.model.BookEntity?, Int, Boolean, String) -> Unit =
        { fallbackBmp, mapped, currentBook, currentPageIndex, isCbzBook, targetLang ->
            cloudTranslateJob?.cancel()
            cloudFavoriteJob?.cancel()
            val activeRunId = ++cloudRunId
            showCloudTranslateSheet = true
            isCloudTranslating = true
            isSavingCloudFavorite = false
            isCloudFavoriteSaved = false
            cloudStage = CloudTranslationStage.CROPPING
            cloudErrorMessage = null
            cloudNoTextDetected = false
            cloudTranslatedText = ""
            lastCropMapped = mapped
            lastCropPageIndex = currentPageIndex
            lastCropIsCbz = isCbzBook
            cloudTargetLang = targetLang
            cloudTranslateJob = coroutineScope.launch {
                val (regionBmp, shouldRecycle) = extractHighResRegionOrFallback(
                    fallbackBmp, mapped, currentBook, currentPageIndex, isCbzBook
                )
                try {
                    val customKey = UserGeminiKeyStore.getKey(context)
                    when (
                        val result = CloudImageTranslator.translateBitmap(
                            source = regionBmp,
                            targetLanguageCode = targetLang,
                            timeoutErrorMessage = s.cloudTranslateTimeoutError,
                            genericErrorMessage = s.cloudTranslateGenericError,
                            customApiKey = customKey,
                            onStageChanged = { nextStage ->
                                coroutineScope.launch(kotlinx.coroutines.Dispatchers.Main.immediate) {
                                    if (activeRunId == cloudRunId && isCloudTranslating) {
                                        cloudStage = nextStage
                                    }
                                }
                            },
                            onPartialText = { partial ->
                                coroutineScope.launch(kotlinx.coroutines.Dispatchers.Main.immediate) {
                                    if (activeRunId == cloudRunId && isCloudTranslating) {
                                        cloudTranslatedText = partial
                                    }
                                }
                            }
                        )
                    ) {
                        is CloudTranslationResult.Success -> {
                            if (activeRunId == cloudRunId) {
                                cloudTranslatedText = result.translation.translatedText
                                cloudNoTextDetected = false
                                cloudErrorMessage = null
                            }
                        }
                        is CloudTranslationResult.NoTextDetected -> {
                            if (activeRunId == cloudRunId) {
                                cloudTranslatedText = ""
                                cloudNoTextDetected = true
                            }
                        }
                        is CloudTranslationResult.Error -> {
                            if (activeRunId == cloudRunId) {
                                cloudErrorMessage = result.message
                            }
                        }
                    }
                } finally {
                    if (activeRunId == cloudRunId) {
                        isCloudTranslating = false
                    }
                    if (shouldRecycle && !regionBmp.isRecycled) {
                        regionBmp.recycle()
                    }
                }
            }
        }

    val executeCropTranslate: () -> Unit = {
        val pair = mapCurrentCropNorm()
        if (pair != null && !isCloudTranslating) {
            val (bmp, mapped) = pair
            showOcrCropOverlay = false
            runCloudTranslation(bmp, mapped, book, uiState.currentUnit, isCbz, cloudTargetLang)
        }
    }

    val performCropSave: (Boolean) -> Unit = { exportToGallery ->
        val pair = mapCurrentCropNorm()
        if (pair != null && !isSavingCropOnly) {
            val (bmp, mapped) = pair
            val currentPageIndex = uiState.currentUnit
            isSavingCropOnly = true
            coroutineScope.launch {
                var regionBmp: Bitmap? = null
                var shouldRecycle = false
                try {
                    val extracted = extractHighResRegionOrFallback(
                        bmp, mapped, book, currentPageIndex, isCbz
                    )
                    regionBmp = extracted.first
                    shouldRecycle = extracted.second
                    val result = viewModel.savePanelCropOnly(
                        unitIndex = currentPageIndex,
                        panelBitmap = regionBmp,
                        exportToGallery = exportToGallery
                    )
                    if (result.savedInLibrary) {
                        showOcrCropOverlay = false
                        viewModel.showStatus(
                            if (result.savedToGallery) s.cropSavedMsg else s.cropSavedLocalOnlyMsg
                        )
                    } else {
                        viewModel.showStatus(s.cropSaveErrorMsg)
                    }
                } finally {
                    isSavingCropOnly = false
                    if (shouldRecycle && regionBmp != null && !regionBmp.isRecycled) {
                        regionBmp.recycle()
                    }
                }
            }
        }
    }

    val galleryWritePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        performCropSave(granted)
    }

    val executeCropSave: () -> Unit = {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            galleryWritePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            performCropSave(true)
        }
    }

    val retranslateLastCrop: (String) -> Unit = { newLang ->
        val bmp = activeCropBitmap
        val mapped = lastCropMapped
        if (bmp != null && !bmp.isRecycled && mapped != null && !isCloudTranslating && !isSavingCloudFavorite) {
            runCloudTranslation(bmp, mapped, book, lastCropPageIndex, lastCropIsCbz, newLang)
        }
    }

    val saveLastCropFavorite: (String, String) -> Unit = { translatedText, noteText ->
        val bmp = activeCropBitmap
        val mapped = lastCropMapped
        if (uiState.isExternalUnsaved) {
            viewModel.showStatus(s.externalSaveRequiredMsg)
        } else if (bmp != null && !bmp.isRecycled && mapped != null && !isCloudTranslating && !isSavingCloudFavorite) {
            cloudFavoriteJob?.cancel()
            isSavingCloudFavorite = true
            val activeRunId = cloudRunId
            cloudFavoriteJob = coroutineScope.launch {
                var regionBmp: Bitmap? = null
                var shouldRecycle = false
                try {
                    val extracted = extractHighResRegionOrFallback(
                        bmp, mapped, book, lastCropPageIndex, lastCropIsCbz
                    )
                    regionBmp = extracted.first
                    shouldRecycle = extracted.second
                    val saved = viewModel.saveTranslatedPanelFavorite(
                        unitIndex = lastCropPageIndex,
                        panelBitmap = regionBmp,
                        translatedText = translatedText,
                        note = noteText
                    )
                    if (activeRunId == cloudRunId) {
                        if (saved) {
                            isCloudFavoriteSaved = true
                            viewModel.showStatus(s.cloudTranslateFavoriteSavedMsg)
                        } else {
                            viewModel.showStatus(s.cloudTranslateFavoriteSaveError)
                        }
                    }
                } finally {
                    if (activeRunId == cloudRunId) {
                        isSavingCloudFavorite = false
                    }
                    if (shouldRecycle && regionBmp != null && !regionBmp.isRecycled) {
                        regionBmp.recycle()
                    }
                }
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

    val launchTranslatorAndTrack: (TranslatorTarget, String) -> Unit = { target, text ->
        val cleanText = text.trim()
        val initialClip = readClipboardText(context)
        when (val res = TranslatorLauncher.launchTranslator(context, cleanText, target)) {
            is TranslatorLaunchResult.Launched -> {
                if (!uiState.isExternalUnsaved && cleanText.isNotEmpty()) {
                    pendingExternalTranslation = PendingExternalTranslation(
                        target = target,
                        quote = cleanText,
                        unitIndex = uiState.currentUnit,
                        initialClipboard = initialClip
                    )
                    detectedClipboardTranslation = null
                }
            }
            is TranslatorLaunchResult.AppNotInstalled -> {
                missingTranslatorPrompt = res.target to text
            }
            is TranslatorLaunchResult.Error -> {
                viewModel.showStatus(res.message)
            }
        }
    }

    val handleTranslate: (TranslatorTarget, String) -> Unit = { target, text ->
        if (!prefs.hasSeenTranslateSaveTip && !uiState.isExternalUnsaved) {
            pendingTranslateTipAction = target to text
        } else {
            launchTranslatorAndTrack(target, text)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    val windowInfo = LocalWindowInfo.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                resumeCheckTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(uiState.currentUnit) {
        val pending = pendingExternalTranslation
        if (pending != null && pending.unitIndex != uiState.currentUnit) {
            pendingExternalTranslation = null
            detectedClipboardTranslation = null
        }
    }

    LaunchedEffect(pendingExternalTranslation, windowInfo.isWindowFocused, resumeCheckTick) {
        val pending = pendingExternalTranslation ?: return@LaunchedEffect
        if (!windowInfo.isWindowFocused || detectedClipboardTranslation != null) return@LaunchedEffect
        if (pending.unitIndex != uiState.currentUnit) return@LaunchedEffect
        kotlinx.coroutines.delay(140L)
        val clip = readClipboardText(context) ?: return@LaunchedEffect
        val isDifferentFromQuote = !clip.equals(pending.quote, ignoreCase = true)
        val isDifferentFromInitial = pending.initialClipboard == null || !clip.equals(pending.initialClipboard, ignoreCase = false)
        if (isDifferentFromQuote && isDifferentFromInitial) {
            detectedClipboardTranslation = clip
        }
    }

    val annotationsInUnit = remember(uiState.annotations, uiState.currentUnit) {
        uiState.annotations.filter { it.unitIndex == uiState.currentUnit }
    }

    val safeInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    val view = LocalView.current
    val systemDark = isSystemInDarkTheme()
    val appIsDark = prefs.resolvedIsDark(systemDark)

    DisposableEffect(prefs.readingTheme, appIsDark) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val lightReaderBars = !prefs.readingTheme.isDark
        controller?.isAppearanceLightStatusBars = lightReaderBars
        controller?.isAppearanceLightNavigationBars = lightReaderBars
        onDispose {
            val lightAppBars = !appIsDark
            controller?.isAppearanceLightStatusBars = lightAppBars
            controller?.isAppearanceLightNavigationBars = lightAppBars
        }
    }

    val showChrome = !showOcrCropOverlay && (
        showReaderChrome ||
            isOverlayOrSheetOpen ||
            uiState.isLoading ||
            uiState.errorMessage != null
    )
    val isPageViewerMode = !uiState.isLoading &&
        uiState.errorMessage == null &&
        (isCbz || (isPdf && uiState.pdfViewMode == PdfViewMode.PAGE))

    var cachedAvailability by remember { mutableStateOf(TranslatorAvailability(false, false)) }
    LaunchedEffect(showSettingsSheet, showTranslatorSheet) {
        if (showSettingsSheet || showTranslatorSheet) {
            cachedAvailability = withContext(Dispatchers.IO) {
                TranslatorLauncher.checkAvailability(context)
            }
        }
    }

    FolioReaderTheme(readingTheme = prefs.readingTheme) {
    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = safeInsets.only(WindowInsetsSides.Horizontal)
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val readerViewKey = when {
                uiState.isLoading -> "loading"
                uiState.errorMessage != null -> "error"
                isPdf -> "pdf_${uiState.pdfViewMode.name}"
                isCbz -> "cbz"
                else -> "epub_${uiState.currentUnit}"
            }

            AnimatedContent(
                targetState = readerViewKey,
                transitionSpec = FoliumMotion.contentTransition(),
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(0f),
                label = "reader_viewport_transition"
            ) { activeViewKey ->
                when {
                    activeViewKey == "loading" -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    activeViewKey == "error" -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = uiState.errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    activeViewKey.startsWith("pdf_") -> {
                        if (uiState.pdfViewMode == PdfViewMode.PAGE) {
                            PdfPageViewer(
                                uiState = uiState,
                                readingTheme = prefs.readingTheme,
                                applyDarkFilter = prefs.readingTheme.isDark && prefs.pdfDarkFilter,
                                showOcrButton = showChrome && prefs.showReaderOcrButton,
                                showCropButton = showChrome && book?.section == LibrarySection.MANGA,
                                showTextPill = showChrome,
                                scaleProvider = { pageScale },
                                offsetProvider = { pageOffset },
                                onTransform = applyPageTransform,
                                onDoubleTapZoom = togglePageDoubleTapZoom,
                                onRevealChrome = revealReaderChrome,
                                onSwitchToTextSelection = { viewModel.setPdfViewMode(PdfViewMode.TEXT) },
                                onScanPageText = { uiState.pdfBitmap?.let(runBitmapOcr) },
                                onCropPagePanel = { uiState.pdfBitmap?.let(runBitmapCropOnly) },
                                onViewportWidthChanged = viewModel::updatePdfViewportWidth
                            )
                        } else {
                            PdfTextReflowViewer(
                                paragraphs = uiState.pdfPageParagraphs,
                                fontSizeSp = prefs.fontSizeSp,
                                lineHeightMultiplier = prefs.lineHeightMultiplier,
                                isDarkMode = prefs.readingTheme.isDark,
                                annotationsInUnit = annotationsInUnit,
                                activeSelection = uiState.activeSelection,
                                onTapWord = { blockIdx, text, offset ->
                                    viewModel.selectAtOffset(blockIdx, text, offset, SelectionGranularity.WORD)
                                },
                                onDoubleTapSentence = { blockIdx, text, offset ->
                                    viewModel.selectAtOffset(blockIdx, text, offset, SelectionGranularity.SENTENCE)
                                },
                                onUpdateRange = { blockIdx, text, newRange ->
                                    viewModel.updateSelectionRange(blockIdx, text, newRange)
                                },
                                onTapAnnotation = { ann -> viewingSavedAnnotation = ann },
                                onBackToPageMode = { viewModel.setPdfViewMode(PdfViewMode.PAGE) }
                            )
                        }
                    }
                    activeViewKey == "cbz" -> {
                        CbzPageViewer(
                            uiState = uiState,
                            showOcrButton = showChrome && prefs.showReaderOcrButton,
                            showCropButton = showChrome,
                            scaleProvider = { pageScale },
                            offsetProvider = { pageOffset },
                            onTransform = applyPageTransform,
                            onDoubleTapZoom = togglePageDoubleTapZoom,
                            onRevealChrome = revealReaderChrome,
                            onScanPageText = { uiState.cbzBitmap?.let(runBitmapOcr) },
                            onCropPagePanel = { uiState.cbzBitmap?.let(runBitmapCropOnly) }
                        )
                    }
                    else -> {
                        val chapter = uiState.epubBook?.chapters?.getOrNull(uiState.currentUnit)
                        if (chapter != null) {
                            val listState = rememberLazyListState()
                            LaunchedEffect(uiState.currentUnit) {
                                listState.scrollToItem(0)
                            }
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier
                                        .widthIn(max = 680.dp)
                                        .fillMaxSize(),
                                    contentPadding = PaddingValues(
                                        start = 24.dp,
                                        end = 24.dp,
                                        top = 96.dp,
                                        bottom = 112.dp
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    item(key = "hint_banner") {
                                        Text(
                                            text = s.readerHint,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    itemsIndexed(
                                        items = chapter.blocks,
                                        key = { idx, _ -> "${uiState.currentUnit}_$idx" }
                                    ) { idx, block ->
                                        SelectableReaderParagraph(
                                            blockIndex = idx,
                                            text = block.text,
                                            blockType = block.type,
                                            fontSizeSp = prefs.fontSizeSp,
                                            lineHeightMultiplier = prefs.lineHeightMultiplier,
                                            isDarkMode = prefs.readingTheme.isDark,
                                            annotationsInUnit = annotationsInUnit,
                                            activeSelection = uiState.activeSelection,
                                            onTapWord = { offset ->
                                                viewModel.selectAtOffset(idx, block.text, offset, SelectionGranularity.WORD)
                                            },
                                            onDoubleTapSentence = { offset ->
                                                viewModel.selectAtOffset(idx, block.text, offset, SelectionGranularity.SENTENCE)
                                            },
                                            onUpdateRange = { newRange ->
                                                viewModel.updateSelectionRange(idx, block.text, newRange)
                                            },
                                            onTapAnnotation = { ann -> viewingSavedAnnotation = ann }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Invisible top/bottom reveal strips for scrollable text modes (behind CustomTapZoneOverlay)
            if (!showChrome && !isOverlayOrSheetOpen && !isPageViewerMode && !uiState.isLoading && uiState.errorMessage == null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .zIndex(1f)
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .height(76.dp)
                        .testTag("reader_reveal_top")
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = revealReaderChrome
                        )
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .zIndex(1f)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .height(76.dp)
                        .testTag("reader_reveal_bottom")
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = revealReaderChrome
                        )
                )
            }

            AnimatedVisibility(
                visible = prefs.tapTurnPagesEnabled &&
                    prefs.hasSeenTapZonesGuide &&
                    !uiState.isLoading &&
                    uiState.errorMessage == null &&
                    uiState.activeSelection == null &&
                    !showOcrCropOverlay,
                enter = FoliumMotion.panelEnter,
                exit = FoliumMotion.panelExit,
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(2f)
            ) {
                CustomTapZoneOverlay(
                    config = prefs.tapZoneConfig,
                    canGoPrev = uiState.currentUnit > 0,
                    canGoNext = uiState.currentUnit < uiState.totalUnits - 1,
                    onPrev = viewModel::previousUnit,
                    onNext = viewModel::nextUnit
                )
            }

            // Overlaid auto-hiding top bar (zero layout jump)
            AnimatedVisibility(
                visible = showChrome,
                enter = fadeIn(tween(180, easing = FoliumMotion.EditorialDecelEasing)) +
                    slideInVertically(tween(200, easing = FoliumMotion.EditorialDecelEasing)) { -it },
                exit = fadeOut(tween(140, easing = FoliumMotion.EditorialExitEasing)) +
                    slideOutVertically(tween(160, easing = FoliumMotion.EditorialExitEasing)) { -it },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .zIndex(4f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background.copy(alpha = 0.96f))
                        .windowInsetsPadding(safeInsets.only(WindowInsetsSides.Top))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("reader_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = stringResource(R.string.back),
                                modifier = Modifier.size(22.dp),
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp)
                        ) {
                            Text(
                                text = book?.title ?: s.loading,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            val subtitle = when {
                                isPdf -> "PDF · ${s.pageShort(uiState.currentUnit + 1, uiState.totalUnits)}"
                                isCbz -> "CBZ · ${s.pageShort(uiState.currentUnit + 1, uiState.totalUnits)}"
                                else -> {
                                    val chTitle = uiState.epubBook?.chapters?.getOrNull(uiState.currentUnit)?.title
                                    if (!chTitle.isNullOrBlank()) chTitle
                                    else s.chapterShort(uiState.currentUnit + 1, uiState.totalUnits)
                                }
                            }
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (isPdf) {
                            IconButton(
                                onClick = { viewModel.togglePdfViewMode() },
                                modifier = Modifier.testTag("toggle_pdf_mode_button")
                            ) {
                                Icon(
                                    imageVector = if (uiState.pdfViewMode == PdfViewMode.PAGE) {
                                        FoliumIcons.Article
                                    } else {
                                        FoliumIcons.PictureAsPdf
                                    },
                                    contentDescription = if (uiState.pdfViewMode == PdfViewMode.PAGE) {
                                        stringResource(R.string.pdf_text_mode)
                                    } else {
                                        stringResource(R.string.pdf_page_mode)
                                    },
                                    modifier = Modifier.size(21.dp),
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }

                        IconButton(
                            onClick = { viewModel.cycleReadingTheme() },
                            modifier = Modifier.testTag("reader_dark_mode_button")
                        ) {
                            val themeIcon = when (prefs.readingTheme) {
                                ReadingTheme.WHITE -> FoliumIcons.LightMode
                                ReadingTheme.BLACK -> FoliumIcons.DarkMode
                                ReadingTheme.AMOLED -> FoliumIcons.Contrast
                            }
                            Icon(
                                imageVector = themeIcon,
                                contentDescription = s.readingThemeName(prefs.readingTheme),
                                modifier = Modifier.size(21.dp),
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }

                        IconButton(
                            onClick = { showAnnotationsSheet = true },
                            modifier = Modifier.testTag("reader_annotations_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (uiState.annotations.isNotEmpty()) {
                                        Badge(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ) {
                                            Text("${uiState.annotations.size}")
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = FoliumIcons.BookmarkBorder,
                                    contentDescription = stringResource(R.string.annotations),
                                    modifier = Modifier.size(21.dp),
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }

                        IconButton(
                            onClick = { showSettingsSheet = true },
                            modifier = Modifier.testTag("reader_settings_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (uiState.isExternalUnsaved) {
                                        Badge(
                                            containerColor = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = FoliumIcons.Tune,
                                    contentDescription = if (uiState.isExternalUnsaved) {
                                        "${s.settings} · ${s.externalUnsavedBadgeDesc}"
                                    } else {
                                        s.settings
                                    },
                                    modifier = Modifier.size(21.dp),
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }

            // Overlaid auto-hiding bottom bar (zero layout jump)
            AnimatedVisibility(
                visible = showChrome,
                enter = fadeIn(tween(180, easing = FoliumMotion.EditorialDecelEasing)) +
                    slideInVertically(tween(200, easing = FoliumMotion.EditorialDecelEasing)) { it },
                exit = fadeOut(tween(140, easing = FoliumMotion.EditorialExitEasing)) +
                    slideOutVertically(tween(160, easing = FoliumMotion.EditorialExitEasing)) { it },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .zIndex(4f)
            ) {
                val activeSelection = uiState.activeSelection
                AnimatedContent(
                    targetState = activeSelection,
                    contentKey = { it != null },
                    transitionSpec = FoliumMotion.contentTransition(),
                    label = "reader_bottom_bar_transition"
                ) { currentSelection ->
                    if (currentSelection != null) {
                        SelectionActionDock(
                            selection = currentSelection,
                            translatorPreference = prefs.translatorPreference,
                            onGranularityChange = viewModel::setSelectionGranularity,
                            onExpandLeft = viewModel::expandSelectionLeft,
                            onShrinkLeft = viewModel::shrinkSelectionLeft,
                            onShrinkRight = viewModel::shrinkSelectionRight,
                            onExpandRight = viewModel::expandSelectionRight,
                            onTranslate = { target ->
                                handleTranslate(target, currentSelection.selectedText)
                            },
                            onHighlight = { toneId ->
                                if (uiState.isExternalUnsaved) {
                                    viewModel.showStatus(s.externalSaveRequiredMsg)
                                } else {
                                    viewModel.quickHighlightSelection(toneId, s.highlightedSavedMsg)
                                }
                            },
                            onAnnotate = {
                                if (uiState.isExternalUnsaved) {
                                    viewModel.showStatus(s.externalSaveRequiredMsg)
                                } else {
                                    viewModel.openAnnotationEditorForSelection()
                                }
                            },
                            onCopy = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("Folium", currentSelection.selectedText))
                                viewModel.showStatus(s.copiedToClipboard)
                            },
                            onDismiss = viewModel::clearSelection,
                            onPasteTranslation = if (
                                pendingExternalTranslation != null &&
                                detectedClipboardTranslation == null &&
                                !uiState.isExternalUnsaved
                            ) {
                                {
                                    val pending = pendingExternalTranslation
                                    val clip = readClipboardText(context)
                                    if (pending != null && !clip.isNullOrBlank() && !clip.equals(pending.quote, ignoreCase = true)) {
                                        detectedClipboardTranslation = clip
                                    } else {
                                        viewModel.openAnnotationEditorWithQuoteAndNote(
                                            quote = currentSelection.selectedText,
                                            note = clip.orEmpty()
                                        )
                                    }
                                }
                            } else null
                        )
                    } else {
                        ReaderBottomNavigator(
                            currentUnit = uiState.currentUnit,
                            totalUnits = uiState.totalUnits,
                            unitLabel = if (isPdf || isCbz) s.pageShort(uiState.currentUnit + 1, uiState.totalUnits)
                            else s.chapterShort(uiState.currentUnit + 1, uiState.totalUnits),
                            onPrev = viewModel::previousUnit,
                            onNext = viewModel::nextUnit,
                            onOpenToc = { showTocSheet = true }
                        )
                    }
                }
            }

            // Detected clipboard translation quick-save banner
            val pendingForBanner = pendingExternalTranslation
            val detectedForBanner = detectedClipboardTranslation
            AnimatedVisibility(
                visible = pendingForBanner != null && detectedForBanner != null && !uiState.showAnnotationEditor,
                enter = fadeIn(tween(180, easing = FoliumMotion.EditorialDecelEasing)) +
                    slideInVertically(tween(220, easing = FoliumMotion.EditorialDecelEasing)) { it },
                exit = fadeOut(tween(140, easing = FoliumMotion.EditorialExitEasing)) +
                    slideOutVertically(tween(160, easing = FoliumMotion.EditorialExitEasing)) { it },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .zIndex(6f)
            ) {
                if (pendingForBanner != null && detectedForBanner != null) {
                    PendingTranslationSaveBanner(
                        quote = pendingForBanner.quote,
                        translatedText = detectedForBanner,
                        onSave = { toneId ->
                            viewModel.saveQuickTranslation(
                                selectedText = pendingForBanner.quote,
                                translation = detectedForBanner,
                                toneId = toneId,
                                statusMessage = s.translationSavedMsg
                            )
                            pendingExternalTranslation = null
                            detectedClipboardTranslation = null
                        },
                        onEdit = {
                            viewModel.openAnnotationEditorWithQuoteAndNote(
                                quote = pendingForBanner.quote,
                                note = detectedForBanner
                            )
                            pendingExternalTranslation = null
                            detectedClipboardTranslation = null
                        },
                        onDismiss = {
                            pendingExternalTranslation = null
                            detectedClipboardTranslation = null
                        }
                    )
                }
            }

            // Snackbar positioned cleanly above overlaid bottom bar
            val snackbarBottomClearance by animateDpAsState(
                targetValue = if (showChrome) 76.dp else 16.dp,
                animationSpec = tween(190, easing = FoliumMotion.EditorialDecelEasing),
                label = "snackbar_bottom_clearance"
            )
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .zIndex(5f)
                    .navigationBarsPadding()
                    .padding(bottom = snackbarBottomClearance)
            )

            AnimatedVisibility(
                visible = prefs.tapTurnPagesEnabled &&
                    !prefs.hasSeenTapZonesGuide &&
                    !uiState.isLoading &&
                    uiState.errorMessage == null &&
                    !showOcrCropOverlay,
                enter = FoliumMotion.panelEnter,
                exit = FoliumMotion.panelExit,
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(6f)
            ) {
                TapZoneEditorOverlay(
                    initialConfig = prefs.tapZoneConfig,
                    onConfirm = viewModel::saveTapZoneAndDismissGuide
                )
            }

            // On-screen live OCR crop viewfinder overlay
            AnimatedVisibility(
                visible = showOcrCropOverlay,
                enter = FoliumMotion.panelEnter,
                exit = FoliumMotion.panelExit,
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(7f)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    OcrCropOverlay(
                        cropRect = cropRectPx,
                        onCropRectChange = { rect, vw, vh ->
                            cropRectPx = rect
                            cropViewportW = vw
                            cropViewportH = vh
                        },
                        onTransformImage = applyPageTransform,
                        modifier = Modifier.fillMaxSize()
                    )

                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 12.dp, vertical = 20.dp)
                            .clip(MaterialTheme.shapes.extraLarge),
                        shape = MaterialTheme.shapes.extraLarge,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shadowElevation = 6.dp
                    ) {
                        val isCropMode = cropOverlayMode == CropOverlayMode.CROP
                        val busy = if (isCropMode) isSavingCropOnly else isCloudTranslating
                        val controlsEnabled = cropRectPx != null && !busy
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { if (!busy) showOcrCropOverlay = false },
                                enabled = !busy,
                                modifier = Modifier.testTag("ocr_crop_close_button")
                            ) {
                                Icon(
                                    imageVector = FoliumIcons.Close,
                                    contentDescription = s.close,
                                    modifier = Modifier.size(20.dp),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            androidx.compose.material3.Button(
                                onClick = if (isCropMode) executeCropSave else executeCropTranslate,
                                enabled = controlsEnabled,
                                shape = MaterialTheme.shapes.medium,
                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag(if (isCropMode) "save_crop_confirm_button" else "ocr_crop_translate_button")
                            ) {
                                if (busy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    if (isCropMode) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = s.savingCropProgress,
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = if (isCropMode) FoliumIcons.Crop else FoliumIcons.Translate,
                                        contentDescription = null,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (isCropMode) s.saveCropButton else s.ocrTranslateImageLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Annotation Editor Sheet
    AnnotationEditorSheet(
        visible = uiState.showAnnotationEditor,
        initialQuote = uiState.draftAnnotationText,
        initialNote = uiState.draftAnnotationNote,
        existingAnnotation = uiState.editingAnnotation,
        onSave = viewModel::saveAnnotation,
        onDelete = viewModel::deleteAnnotation,
        onDismiss = viewModel::closeAnnotationEditor
    )

    // Annotations List Sheet
    AnnotationsListSheet(
        visible = showAnnotationsSheet,
        annotations = uiState.annotations,
        onJumpToAnnotation = { ann ->
            showAnnotationsSheet = false
            viewModel.goToUnit(ann.unitIndex)
            if (isPdf) viewModel.setPdfViewMode(PdfViewMode.TEXT)
        },
        onEditAnnotation = { ann ->
            showAnnotationsSheet = false
            viewModel.openEditAnnotation(ann)
        },
        onDeleteAnnotation = viewModel::deleteAnnotation,
        onExportAnnotations = {
            val exported = buildString {
                appendLine("# ${book?.title ?: "Anotaciones"}")
                appendLine()
                uiState.annotations.forEach { ann ->
                    appendLine("- [${ann.unitLabel}] \"${ann.selectedText}\"")
                    if (ann.note.isNotBlank()) appendLine("  Nota: ${ann.note}")
                }
            }
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, exported)
            }
            context.startActivity(Intent.createChooser(shareIntent, s.exportAnnotations))
        },
        onAddPageNote = {
            showAnnotationsSheet = false
            if (uiState.isExternalUnsaved) {
                viewModel.showStatus(s.externalSaveRequiredMsg)
            } else {
                viewModel.openNewPageNoteEditor()
            }
        },
        onDismiss = { showAnnotationsSheet = false }
    )

    // TOC Sheet
    val tocItems = remember(showTocSheet, isPdf, isCbz, uiState.totalUnits, uiState.epubBook, s) {
        if (!showTocSheet) {
            emptyList()
        } else if (isPdf || isCbz) {
            (1..uiState.totalUnits).map { s.pageLabel(it) }
        } else {
            uiState.epubBook?.chapters?.mapIndexed { index, ch ->
                ch.title.ifBlank { s.chapterLabel(index + 1) }
            }.orEmpty()
        }
    }
    TocSheet(
        visible = showTocSheet,
        title = if (isPdf || isCbz) s.goToPageTitle else s.tocTitle,
        items = tocItems,
        currentIndex = uiState.currentUnit,
        onSelectIndex = viewModel::goToUnit,
        onDismiss = { showTocSheet = false }
    )

    // Reader Settings Sheet
    ReaderSettingsSheet(
        visible = showSettingsSheet,
        preferences = prefs,
        isPdf = isPdf,
        isCbz = isCbz,
        isFavorite = book?.isFavorite == true,
        availability = cachedAvailability,
        onToggleFavorite = viewModel::toggleFavorite,
        onSelectReadingTheme = viewModel::setReadingTheme,
        onTogglePdfDarkFilter = viewModel::setPdfDarkFilter,
        onToggleTapTurnPages = viewModel::setTapTurnPagesEnabled,
        onTransparencyChange = viewModel::setTapZoneTransparency,
        onShowTapZonesGuide = {
            viewModel.resetTapZonesGuide()
            showSettingsSheet = false
        },
        onAdjustFontSize = viewModel::adjustFontSize,
        onSetLineHeight = viewModel::setLineHeight,
        onOpenTranslatorPicker = {
            showSettingsSheet = false
            showTranslatorSheet = true
        },
        onToggleShowReaderOcrButton = viewModel::setShowReaderOcrButton,
        isExternalUnsaved = uiState.isExternalUnsaved,
        onOpenSaveExternal = {
            showSettingsSheet = false
            saveExternalError = null
            viewModel.loadExistingMangaTargets()
            showSaveExternalSheet = true
        },
        onDismiss = { showSettingsSheet = false }
    )

    // Save External Document Sheet
    val extFormat = uiState.externalFormat ?: book?.documentFormat ?: DocumentFormat.CBZ
    SaveExternalDocumentSheet(
        visible = showSaveExternalSheet && uiState.isExternalUnsaved,
        initialBaseName = uiState.externalDisplayBaseName.ifBlank { book?.title.orEmpty() },
        format = extFormat,
        existingMangaTargets = uiState.existingMangaTargets,
        isSaving = uiState.isSavingExternal,
        errorMessage = saveExternalError,
        onSave = { renamedBaseName, section, attachToSeriesName ->
            saveExternalError = null
            viewModel.saveExternalToLibrary(
                renamedBaseName = renamedBaseName,
                section = section,
                attachToSeriesName = attachToSeriesName,
                onSaved = { newBookId, resumeUnit ->
                    showSaveExternalSheet = false
                    onExternalSaved(newBookId, resumeUnit)
                },
                onError = { err ->
                    saveExternalError = err
                }
            )
        },
        onDismiss = {
            if (!uiState.isSavingExternal) {
                showSaveExternalSheet = false
                saveExternalError = null
            }
        }
    )

    // Translator Settings Sheet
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

    // Missing translator fallback dialog
    missingTranslatorPrompt?.let { (target, text) ->
        val availability by produceState(
            initialValue = cachedAvailability,
            key1 = missingTranslatorPrompt
        ) {
            value = withContext(Dispatchers.IO) { TranslatorLauncher.checkAvailability(context) }
        }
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

    // OCR Crop Viewfinder Sheet removed in favor of on-screen overlay

    // Cloud image translation sheet (Gemini vision via Firebase AI Logic)
    val usingCustomKey by produceState(initialValue = false, key1 = showCloudTranslateSheet) {
        value = if (showCloudTranslateSheet) {
            withContext(Dispatchers.IO) { UserGeminiKeyStore.hasKey(context) }
        } else {
            false
        }
    }
    CloudTranslationSheet(
        visible = showCloudTranslateSheet,
        isTranslating = isCloudTranslating,
        stage = cloudStage,
        targetLanguageCode = cloudTargetLang,
        translatedText = cloudTranslatedText,
        errorMessage = cloudErrorMessage,
        noTextDetected = cloudNoTextDetected,
        usingCustomKey = usingCustomKey,
        isSavingFavorite = isSavingCloudFavorite,
        isFavoriteSaved = isCloudFavoriteSaved,
        onSelectTargetLanguage = { newLang ->
            cloudTargetLang = newLang
            retranslateLastCrop(newLang)
        },
        onRetry = { retranslateLastCrop(cloudTargetLang) },
        onSaveFavorite = saveLastCropFavorite,
        onCopy = { text ->
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("Folium", text))
            viewModel.showStatus(s.copiedToClipboard)
        },
        onAnnotate = { text ->
            cloudTranslateJob?.cancel()
            showCloudTranslateSheet = false
            if (uiState.isExternalUnsaved) {
                viewModel.showStatus(s.externalSaveRequiredMsg)
            } else {
                viewModel.openAnnotationEditorWithText(text)
            }
        },
        onDismiss = {
            cloudTranslateJob?.cancel()
            showCloudTranslateSheet = false
        }
    )

    // One-time (or until "Don't remind me again") pop-up explaining Start/End selection buttons
    if (uiState.activeSelection?.let { it.blockIndex >= 0 } == true &&
        !prefs.hasSeenSelectionAdjustGuide &&
        !dismissedSelectionGuideThisSession &&
        !uiState.showAnnotationEditor
    ) {
        SelectionAdjustGuideDialog(
            onDismiss = { dontRemindAgain ->
                dismissedSelectionGuideThisSession = true
                if (dontRemindAgain) {
                    viewModel.markSelectionAdjustGuideSeen()
                }
            }
        )
    }

    // First-time tip explaining how to copy & save translations back into Folium
    val tipAction = pendingTranslateTipAction
    if (tipAction != null) {
        TranslateSaveTipDialog(
            onConfirm = {
                pendingTranslateTipAction = null
                viewModel.markTranslateSaveTipSeen()
                launchTranslatorAndTrack(tipAction.first, tipAction.second)
            },
            onDismiss = {
                pendingTranslateTipAction = null
                viewModel.markTranslateSaveTipSeen()
            }
        )
    }

    // One-tap popup showing a saved translation or note directly on the highlighted sentence
    val activeSavedAnn = viewingSavedAnnotation
    if (activeSavedAnn != null) {
        SavedAnnotationPopupDialog(
            annotation = activeSavedAnn,
            isDarkMode = prefs.readingTheme.isDark,
            onCopyNote = {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("Folium", activeSavedAnn.note))
                viewModel.showStatus(s.copiedToClipboard)
            },
            onEdit = {
                viewingSavedAnnotation = null
                viewModel.openEditAnnotation(activeSavedAnn)
            },
            onDismiss = { viewingSavedAnnotation = null }
        )
    }
    }
    }
}

@Composable
private fun CbzPageViewer(
    uiState: ReaderUiState,
    showOcrButton: Boolean,
    showCropButton: Boolean,
    scaleProvider: () -> Float,
    offsetProvider: () -> Offset,
    onTransform: (Offset, Float) -> Unit,
    onDoubleTapZoom: () -> Unit,
    onRevealChrome: () -> Unit,
    onScanPageText: () -> Unit,
    onCropPagePanel: () -> Unit
) {
    val s = LocalFolioStrings.current
    val latestOnTransform by rememberUpdatedState(onTransform)
    val latestOnDoubleTapZoom by rememberUpdatedState(onDoubleTapZoom)
    val latestOnRevealChrome by rememberUpdatedState(onRevealChrome)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .background(MaterialTheme.colorScheme.background)
            .pointerInput(uiState.currentUnit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    latestOnTransform(pan, zoom)
                }
            }
            .pointerInput(uiState.currentUnit) {
                detectTapGestures(
                    onTap = { tapOffset ->
                        val h = size.height.toFloat()
                        if (h > 0f && (tapOffset.y <= h * 0.22f || tapOffset.y >= h * 0.78f)) {
                            latestOnRevealChrome()
                        }
                    },
                    onDoubleTap = { latestOnDoubleTapZoom() }
                )
            }
    ) {
        val bitmap = uiState.cbzBitmap
        val imageBitmap = remember(bitmap) { bitmap?.asImageBitmap() }
        if (uiState.isCbzPageLoading && imageBitmap == null) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = MaterialTheme.colorScheme.primary
            )
        } else if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = s.pageLabel(uiState.currentUnit + 1),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp, vertical = 6.dp)
                    .graphicsLayer {
                        val sVal = scaleProvider()
                        val offVal = offsetProvider()
                        scaleX = sVal
                        scaleY = sVal
                        translationX = offVal.x
                        translationY = offVal.y
                    }
            )
        }

        val pillEnter = remember {
            fadeIn(tween(170, easing = FoliumMotion.EditorialDecelEasing)) +
                slideInVertically(tween(190, easing = FoliumMotion.EditorialDecelEasing)) { it / 2 }
        }
        val pillExit = remember {
            fadeOut(tween(130, easing = FoliumMotion.EditorialExitEasing)) +
                slideOutVertically(tween(140, easing = FoliumMotion.EditorialExitEasing)) { it / 2 }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 78.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnimatedVisibility(
                visible = showCropButton && imageBitmap != null,
                enter = pillEnter,
                exit = pillExit
            ) {
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable(onClick = onCropPagePanel)
                        .testTag("cbz_crop_panel_pill"),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = FoliumIcons.Crop,
                            contentDescription = s.cropPanelActionLabel,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = s.cropPanelActionLabel,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = showOcrButton && imageBitmap != null,
                enter = pillEnter,
                exit = pillExit
            ) {
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable(onClick = onScanPageText)
                        .testTag("cbz_scan_ocr_pill"),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = FoliumIcons.Translate,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = s.ocrActionLabel,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfPageViewer(
    uiState: ReaderUiState,
    readingTheme: ReadingTheme,
    applyDarkFilter: Boolean,
    showOcrButton: Boolean,
    showCropButton: Boolean,
    showTextPill: Boolean,
    scaleProvider: () -> Float,
    offsetProvider: () -> Offset,
    onTransform: (Offset, Float) -> Unit,
    onDoubleTapZoom: () -> Unit,
    onRevealChrome: () -> Unit,
    onSwitchToTextSelection: () -> Unit,
    onScanPageText: () -> Unit,
    onCropPagePanel: () -> Unit,
    onViewportWidthChanged: (Int) -> Unit = {}
) {
    val s = LocalFolioStrings.current
    val latestOnTransform by rememberUpdatedState(onTransform)
    val latestOnDoubleTapZoom by rememberUpdatedState(onDoubleTapZoom)
    val latestOnRevealChrome by rememberUpdatedState(onRevealChrome)
    val latestOnViewportWidthChanged by rememberUpdatedState(onViewportWidthChanged)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .background(MaterialTheme.colorScheme.background)
            .onSizeChanged { size ->
                if (size.width > 0) {
                    latestOnViewportWidthChanged(size.width)
                }
            }
            .pointerInput(uiState.currentUnit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    latestOnTransform(pan, zoom)
                }
            }
            .pointerInput(uiState.currentUnit) {
                detectTapGestures(
                    onTap = { tapOffset ->
                        val h = size.height.toFloat()
                        if (h > 0f && (tapOffset.y <= h * 0.22f || tapOffset.y >= h * 0.78f)) {
                            latestOnRevealChrome()
                        }
                    },
                    onDoubleTap = { latestOnDoubleTapZoom() }
                )
            }
    ) {
        val bitmap = uiState.pdfBitmap
        val imageBitmap = remember(bitmap) { bitmap?.asImageBitmap() }
        if (uiState.isPdfPageLoading && imageBitmap == null) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = MaterialTheme.colorScheme.primary
            )
        } else if (imageBitmap != null) {
            val activePdfFilter = when {
                !applyDarkFilter -> null
                readingTheme == ReadingTheme.AMOLED -> ColorFilter.colorMatrix(AmoledPdfMatrix)
                readingTheme == ReadingTheme.BLACK -> ColorFilter.colorMatrix(MatteDarkPdfMatrix)
                else -> null
            }
            Image(
                bitmap = imageBitmap,
                contentDescription = "Página ${uiState.currentUnit + 1}",
                contentScale = ContentScale.Fit,
                colorFilter = activePdfFilter,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp)
                    .graphicsLayer {
                        val sVal = scaleProvider()
                        val offVal = offsetProvider()
                        scaleX = sVal
                        scaleY = sVal
                        translationX = offVal.x
                        translationY = offVal.y
                    }
            )
            if (uiState.isPdfPageLoading) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(2.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                )
            }
        }

        val pillEnter = remember {
            fadeIn(tween(170, easing = FoliumMotion.EditorialDecelEasing)) +
                slideInVertically(tween(190, easing = FoliumMotion.EditorialDecelEasing)) { it / 2 }
        }
        val pillExit = remember {
            fadeOut(tween(130, easing = FoliumMotion.EditorialExitEasing)) +
                slideOutVertically(tween(140, easing = FoliumMotion.EditorialExitEasing)) { it / 2 }
        }

        // Crisp matte pills for OCR image scan + text selection on this PDF page
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 78.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnimatedVisibility(
                visible = showCropButton && imageBitmap != null,
                enter = pillEnter,
                exit = pillExit
            ) {
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable(onClick = onCropPagePanel)
                        .testTag("pdf_crop_panel_pill"),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = FoliumIcons.Crop,
                            contentDescription = s.cropPanelActionLabel,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = showOcrButton && imageBitmap != null,
                enter = pillEnter,
                exit = pillExit
            ) {
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable(onClick = onScanPageText)
                        .testTag("pdf_scan_ocr_pill"),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = FoliumIcons.Translate,
                            contentDescription = s.ocrActionLabel,
                            modifier = Modifier.size(18.dp)
                        )
                        if (uiState.pdfPageParagraphs.isEmpty()) {
                            Text(
                                text = s.ocrActionLabel,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = showTextPill && uiState.pdfPageParagraphs.isNotEmpty(),
                enter = pillEnter,
                exit = pillExit
            ) {
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable(onClick = onSwitchToTextSelection)
                        .testTag("pdf_select_text_pill"),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = FoliumIcons.TextFields,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = s.selectTextPill,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfTextReflowViewer(
    paragraphs: List<String>,
    fontSizeSp: Float,
    lineHeightMultiplier: Float,
    isDarkMode: Boolean,
    annotationsInUnit: List<com.example.data.model.AnnotationEntity>,
    activeSelection: com.example.reader.ActiveTextSelection?,
    onTapWord: (Int, String, Int) -> Unit,
    onDoubleTapSentence: (Int, String, Int) -> Unit,
    onUpdateRange: (Int, String, IntRange) -> Unit,
    onTapAnnotation: ((AnnotationEntity) -> Unit)? = null,
    onBackToPageMode: () -> Unit
) {
    val s = LocalFolioStrings.current
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        if (paragraphs.isEmpty()) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = s.pdfNoTextBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(MaterialTheme.shapes.small)
                        .clickable(onClick = onBackToPageMode),
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Text(
                        text = s.backToPageMode,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 24.dp,
                    end = 24.dp,
                    top = 96.dp,
                    bottom = 112.dp
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item(key = "pdf_text_hint") {
                    Text(
                        text = s.pdfTextHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                itemsIndexed(paragraphs) { idx, para ->
                    SelectableReaderParagraph(
                        blockIndex = idx,
                        text = para,
                        blockType = EpubBlockType.PARAGRAPH,
                        fontSizeSp = fontSizeSp,
                        lineHeightMultiplier = lineHeightMultiplier,
                        isDarkMode = isDarkMode,
                        annotationsInUnit = annotationsInUnit,
                        activeSelection = activeSelection,
                        onTapWord = { offset -> onTapWord(idx, para, offset) },
                        onDoubleTapSentence = { offset -> onDoubleTapSentence(idx, para, offset) },
                        onUpdateRange = { newRange -> onUpdateRange(idx, para, newRange) },
                        onTapAnnotation = onTapAnnotation
                    )
                }
            }
        }
    }
}

@Composable
private fun ReaderBottomNavigator(
    currentUnit: Int,
    totalUnits: Int,
    unitLabel: String,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onOpenToc: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onPrev,
                    enabled = currentUnit > 0,
                    modifier = Modifier.testTag("prev_unit_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.prev_page),
                        modifier = Modifier.size(24.dp)
                    )
                }

                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(MaterialTheme.shapes.small)
                        .clickable(onClick = onOpenToc)
                        .testTag("toc_button"),
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = FoliumIcons.FormatListBulleted,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = unitLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                IconButton(
                    onClick = onNext,
                    enabled = currentUnit < totalUnits - 1,
                    modifier = Modifier.testTag("next_unit_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.next_page),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}
