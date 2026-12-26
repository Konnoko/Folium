package com.example.reader

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.LruCache
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class PdfMetadata(
    val title: String,
    val author: String,
    val pageCount: Int
)

object PdfEngine {

    const val DEFAULT_TARGET_WIDTH_PX = 1088
    private const val MIN_RENDER_WIDTH_PX = 576
    private const val MAX_NORMAL_WIDTH_PX = 1600
    private const val MAX_ZOOM_WIDTH_PX = 2048
    private const val WIDTH_BUCKET_PX = 64
    private const val MAX_NORMAL_HEIGHT_PX = 2200
    private const val MAX_ZOOM_HEIGHT_PX = 2800
    private const val MAX_NORMAL_PIXELS = 3_200_000L
    private const val MAX_ZOOM_PIXELS = 4_800_000L
    private const val TEXT_CHUNK_SIZE = 25
    private const val PAGING_QUIET_WINDOW_MS = 1_500L

    private val PARAGRAPH_SPLIT_REGEX = Regex("\\r?\\n\\s*\\r?\\n")
    private val HYPHEN_BREAK_REGEX = Regex("-\\r?\\n")
    private val WHITESPACE_REGEX = Regex("\\s+")

    // Dynamically sized bitmap cache proportional to device heap budget.
    // Bitmaps are NOT manually recycled on eviction because Compose/RenderThread may still
    // draw them asynchronously; GC reclaims evicted buffers safely (and trimMemory calls evictAll).
    private val defaultBudgetKb: Int = minOf(
        (Runtime.getRuntime().maxMemory() / 1024L).toInt() / 8,
        40 * 1024
    ).coerceAtLeast(12 * 1024)

    @Volatile
    private var pageCache = createPageCache(defaultBudgetKb)

    private fun createPageCache(maxKb: Int): LruCache<String, Bitmap> =
        object : LruCache<String, Bitmap>(maxKb) {
            override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
        }

    /**
     * Adjusts the PDF page bitmap cache budget dynamically to the device's real memory class
     * (low-RAM tablets vs. high-RAM flagships) without any device-specific hardcoding.
     */
    fun configureMemoryBudget(context: Context) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return
        val memClassMb = am.memoryClass.coerceAtLeast(128)
        val isLowRam = am.isLowRamDevice
        val fraction = if (isLowRam) 8 else 6
        val capKb = if (isLowRam) 24 * 1024 else 48 * 1024
        val computedKb = ((memClassMb * 1024) / fraction).coerceIn(12 * 1024, capKb)
        pageCache = createPageCache(computedKb)
    }

    private val pdfLock = Any()
    private var activePdfKey: String? = null
    private var activePdfPfd: ParcelFileDescriptor? = null
    private var activePdfRenderer: PdfRenderer? = null

    // Shared in-flight render registry so an active page request reuses an in-progress prefetch
    // instead of blocking on pdfLock and rendering the same page twice.
    private val inFlightRenders = ConcurrentHashMap<String, CompletableDeferred<Bitmap?>>()

    // Tracks the latest page actively requested by the user so background prefetches yield immediately.
    @Volatile
    private var activeRequestedPageIndex: Int = -1

    @Volatile
    private var lastPageTurnElapsedMs: Long = 0L

    // Single mutex serializing ALL PDFBox operations so multiple PDDocument.load() instances
    // can never pile up concurrently in RAM/CPU on large 300-650+ page PDFs.
    private val pdfBoxMutex = Mutex()

    @Volatile
    private var pdfBoxInitialized = false

    fun ensureInitialized(context: Context) {
        if (!pdfBoxInitialized) {
            synchronized(this) {
                if (!pdfBoxInitialized) {
                    PDFBoxResourceLoader.init(context.applicationContext)
                    pdfBoxInitialized = true
                }
            }
        }
    }

    /**
     * Rounds a dynamic viewport width to a bucket multiple of 64 px so minor inset/bar changes
     * reuse the exact same cache entries while still matching any phone or tablet screen width.
     */
    fun normalizeTargetWidthPx(rawWidthPx: Int, isZoomed: Boolean = false): Int {
        val maxW = if (isZoomed) MAX_ZOOM_WIDTH_PX else MAX_NORMAL_WIDTH_PX
        val clamped = rawWidthPx.coerceIn(MIN_RENDER_WIDTH_PX, maxW)
        val bucketed = (ceil(clamped.toDouble() / WIDTH_BUCKET_PX).toInt() * WIDTH_BUCKET_PX)
        return bucketed.coerceIn(MIN_RENDER_WIDTH_PX, maxW)
    }

    fun notifyUserPageTurn(pageIndex: Int) {
        activeRequestedPageIndex = pageIndex
        lastPageTurnElapsedMs = SystemClock.elapsedRealtime()
    }

    private fun fileSignature(file: File): String =
        "${file.absolutePath}|${file.lastModified()}|${file.length()}"

    private fun pageCacheKey(file: File, pageIndex: Int, targetWidthPx: Int): String =
        "${fileSignature(file)}|$pageIndex|$targetWidthPx"

    private fun createTempMemorySetting(context: Context): MemoryUsageSetting {
        val tempDir = File(context.applicationContext.cacheDir, "pdfbox_tmp").apply { mkdirs() }
        return MemoryUsageSetting.setupTempFileOnly().setTempDir(tempDir)
    }

    fun getCachedPage(
        file: File,
        pageIndex: Int,
        targetWidthPx: Int = DEFAULT_TARGET_WIDTH_PX
    ): Bitmap? {
        if (pageIndex < 0) return null
        val key = pageCacheKey(file, pageIndex, targetWidthPx)
        return pageCache.get(key)?.takeIf { !it.isRecycled }
    }

    /**
     * Releases the active native PdfRenderer/ParcelFileDescriptor.
     * When [file] is provided, releases only if it matches the currently active document so an
     * outgoing ReaderViewModel.onCleared() never disrupts a newly opened PDF reader.
     */
    fun releaseActivePdf(file: File? = null) {
        synchronized(pdfLock) {
            if (file != null && activePdfKey != null && activePdfKey != fileSignature(file)) {
                return
            }
            runCatching { activePdfRenderer?.close() }
            runCatching { activePdfPfd?.close() }
            activePdfRenderer = null
            activePdfPfd = null
            activePdfKey = null
        }
    }

    fun evictBook(file: File) {
        val prefix = "${file.absolutePath}|"
        pageCache.snapshot().keys
            .filter { it.startsWith(prefix) }
            .forEach { pageCache.remove(it) }
        releaseActivePdf(file)
    }

    fun trimMemory() {
        pageCache.evictAll()
    }

    private fun openOrReuseRendererLocked(file: File, sig: String): PdfRenderer? {
        if (activePdfKey == sig && activePdfRenderer != null) {
            return activePdfRenderer
        }
        runCatching { activePdfRenderer?.close() }
        runCatching { activePdfPfd?.close() }
        activePdfRenderer = null
        activePdfPfd = null
        activePdfKey = null

        val pfd = runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        }.getOrNull() ?: return null
        val renderer = runCatching { PdfRenderer(pfd) }.getOrNull()
        if (renderer == null) {
            runCatching { pfd.close() }
            return null
        }
        activePdfPfd = pfd
        activePdfRenderer = renderer
        activePdfKey = sig
        return renderer
    }

    /**
     * Fast native-only page count via PdfRenderer (no PDFBox load).
     * Used when opening the reader so even 600+ page PDFs open instantaneously.
     */
    suspend fun getPageCount(file: File): Int = withContext(Dispatchers.IO) {
        val sig = fileSignature(file)
        synchronized(pdfLock) {
            val renderer = openOrReuseRendererLocked(file, sig)
                ?: throw IllegalStateException("No se pudo abrir el archivo PDF.")
            renderer.pageCount.coerceAtLeast(1)
        }
    }

    /**
     * Extracts PDF metadata (title, author, pageCount). Uses PdfRenderer for page count and
     * disk-backed PDFBox only for info dictionary metadata (serialized via [pdfBoxMutex]).
     */
    suspend fun extractMetadata(context: Context, file: File): PdfMetadata = withContext(Dispatchers.IO) {
        var pageCount = 1
        val sig = fileSignature(file)
        runCatching {
            synchronized(pdfLock) {
                openOrReuseRendererLocked(file, sig)?.let { renderer ->
                    pageCount = renderer.pageCount.coerceAtLeast(1)
                }
            }
        }

        var title = file.nameWithoutExtension
        var author = "Documento PDF"
        runCatching {
            ensureInitialized(context)
            pdfBoxMutex.withLock {
                PDDocument.load(file, createTempMemorySetting(context)).use { doc ->
                    val info = doc.documentInformation
                    if (!info?.title.isNullOrBlank()) title = info.title.trim()
                    if (!info?.author.isNullOrBlank()) author = info.author.trim()
                    if (doc.numberOfPages > 0) pageCount = doc.numberOfPages
                }
            }
        }
        PdfMetadata(title = title, author = author, pageCount = pageCount)
    }

    private fun computeSafeRenderSize(
        pageWidth: Int,
        pageHeight: Int,
        targetWidthPx: Int,
        isZoomed: Boolean
    ): Pair<Int, Int> {
        val safePageW = pageWidth.toFloat().coerceAtLeast(1f)
        val safePageH = pageHeight.toFloat().coerceAtLeast(1f)
        val aspect = safePageH / safePageW

        val maxW = if (isZoomed) MAX_ZOOM_WIDTH_PX else MAX_NORMAL_WIDTH_PX
        val maxH = if (isZoomed) MAX_ZOOM_HEIGHT_PX else MAX_NORMAL_HEIGHT_PX
        val maxPixels = if (isZoomed) MAX_ZOOM_PIXELS else MAX_NORMAL_PIXELS

        var width = targetWidthPx.coerceIn(MIN_RENDER_WIDTH_PX, maxW).toFloat()
        var height = width * aspect

        if (height > maxH) {
            val scale = maxH / height
            width *= scale
            height *= scale
        }

        val totalPixels = width * height
        if (totalPixels > maxPixels) {
            val scale = sqrt(maxPixels.toDouble() / totalPixels.toDouble()).toFloat()
            width *= scale
            height *= scale
        }

        return width.roundToInt().coerceAtLeast(1) to height.roundToInt().coerceAtLeast(1)
    }

    suspend fun renderPageBitmap(
        file: File,
        pageIndex: Int,
        targetWidthPx: Int = DEFAULT_TARGET_WIDTH_PX,
        isZoomed: Boolean = false
    ): Bitmap? = withContext(Dispatchers.IO) {
        currentCoroutineContext().ensureActive()
        val key = pageCacheKey(file, pageIndex, targetWidthPx)
        pageCache.get(key)?.takeIf { !it.isRecycled }?.let { return@withContext it }

        val existing = inFlightRenders[key]
        if (existing != null) {
            return@withContext existing.await()
        }

        val deferred = CompletableDeferred<Bitmap?>()
        val raced = inFlightRenders.putIfAbsent(key, deferred)
        if (raced != null) {
            return@withContext raced.await()
        }

        try {
            val bmp = renderPageInternal(file, pageIndex, targetWidthPx, isZoomed)
            if (bmp != null) {
                pageCache.put(key, bmp)
            }
            deferred.complete(bmp)
            bmp
        } catch (t: Throwable) {
            deferred.complete(null)
            throw t
        } finally {
            inFlightRenders.remove(key, deferred)
        }
    }

    suspend fun preloadPage(
        file: File,
        pageIndex: Int,
        targetWidthPx: Int = DEFAULT_TARGET_WIDTH_PX,
        priorityForPage: Int = -1
    ) = withContext(Dispatchers.IO) {
        if (pageIndex < 0) return@withContext
        currentCoroutineContext().ensureActive()
        // Yield immediately if the user already jumped elsewhere.
        if (priorityForPage >= 0 && activeRequestedPageIndex >= 0 && activeRequestedPageIndex != priorityForPage) {
            return@withContext
        }
        val key = pageCacheKey(file, pageIndex, targetWidthPx)
        if (pageCache.get(key)?.takeIf { !it.isRecycled } != null) return@withContext
        if (inFlightRenders.containsKey(key)) return@withContext

        val deferred = CompletableDeferred<Bitmap?>()
        if (inFlightRenders.putIfAbsent(key, deferred) != null) return@withContext

        try {
            currentCoroutineContext().ensureActive()
            val bmp = renderPageInternal(file, pageIndex, targetWidthPx, isZoomed = false)
            if (bmp != null) {
                pageCache.put(key, bmp)
            }
            deferred.complete(bmp)
        } catch (_: Throwable) {
            deferred.complete(null)
            // Prefetch failures are non-fatal; user-triggered render will retry if needed.
        } finally {
            inFlightRenders.remove(key, deferred)
        }
    }

    private fun renderPageInternal(
        file: File,
        pageIndex: Int,
        targetWidthPx: Int,
        isZoomed: Boolean
    ): Bitmap? {
        val sig = fileSignature(file)
        return try {
            synchronized(pdfLock) {
                if (!file.exists()) return@synchronized null
                val renderer = openOrReuseRendererLocked(file, sig) ?: return@synchronized null
                if (renderer.pageCount == 0) return@synchronized null
                val safeIndex = pageIndex.coerceIn(0, renderer.pageCount - 1)
                renderer.openPage(safeIndex).use { page ->
                    val (width, height) = computeSafeRenderSize(page.width, page.height, targetWidthPx, isZoomed)
                    val bitmap = try {
                        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    } catch (_: OutOfMemoryError) {
                        pageCache.evictAll()
                        val fallbackW = min(targetWidthPx, 768)
                        val (smallW, smallH) = computeSafeRenderSize(page.width, page.height, fallbackW, isZoomed = false)
                        Bitmap.createBitmap(smallW, smallH, Bitmap.Config.ARGB_8888)
                    }
                    Canvas(bitmap).drawColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmap
                }
            }
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun renderPageRegionBitmap(
        file: File,
        pageIndex: Int,
        normCrop: NormRect,
        maxDimensionPx: Int = 3600
    ): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val sig = fileSignature(file)
            synchronized(pdfLock) {
                val renderer = openOrReuseRendererLocked(file, sig) ?: return@runCatching null
                if (renderer.pageCount == 0) return@runCatching null
                val safeIndex = pageIndex.coerceIn(0, renderer.pageCount - 1)
                renderer.openPage(safeIndex).use { page ->
                    val pageW = page.width.toFloat().coerceAtLeast(1f)
                    val pageH = page.height.toFloat().coerceAtLeast(1f)
                    val leftPt = normCrop.left.coerceIn(0f, 1f) * pageW
                    val topPt = normCrop.top.coerceIn(0f, 1f) * pageH
                    val rightPt = (normCrop.right.coerceIn(0f, 1f) * pageW).coerceAtLeast(leftPt + 1f)
                    val bottomPt = (normCrop.bottom.coerceIn(0f, 1f) * pageH).coerceAtLeast(topPt + 1f)
                    val cropW = (rightPt - leftPt).coerceAtLeast(1f)
                    val cropH = (bottomPt - topPt).coerceAtLeast(1f)

                    val targetMax = minOf(maxDimensionPx.toFloat(), maxOf(cropW, cropH) * 4f)
                        .coerceAtLeast(minOf(maxDimensionPx.toFloat(), 1440f))
                    val scale = (targetMax / maxOf(cropW, cropH)).coerceIn(1f, 8f)
                    val outW = kotlin.math.round(cropW * scale).toInt().coerceIn(1, maxDimensionPx)
                    val outH = kotlin.math.round(cropH * scale).toInt().coerceIn(1, maxDimensionPx)

                    val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                    Canvas(bitmap).drawColor(Color.WHITE)

                    val matrix = android.graphics.Matrix().apply {
                        postTranslate(-leftPt, -topPt)
                        postScale(scale, scale)
                    }
                    page.render(bitmap, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmap
                }
            }
        }.getOrNull()
    }

    /**
     * Incrementally extracts text from all PDF pages in chunks using a single disk-backed
     * PDDocument and a single reused PDFTextStripper, serialized under [pdfBoxMutex].
     * Automatically pauses whenever the user is actively turning pages so CPU and storage
     * remain dedicated to PdfRenderer.
     */
    suspend fun extractAllPagesTextChunked(
        context: Context,
        file: File,
        chunkSize: Int = TEXT_CHUNK_SIZE,
        onChunkReady: suspend (Map<Int, List<String>>) -> Unit
    ) = withContext(Dispatchers.IO) {
        ensureInitialized(context)
        val ctx = currentCoroutineContext()
        pdfBoxMutex.withLock {
            if (!file.exists()) return@withLock
            PDDocument.load(file, createTempMemorySetting(context)).use { doc ->
                val total = doc.numberOfPages
                if (total <= 0) return@use
                val stripper = PDFTextStripper().apply {
                    sortByPosition = true
                }
                val chunk = LinkedHashMap<Int, List<String>>(chunkSize)
                for (i in 0 until total) {
                    ctx.ensureActive()
                    waitForQuietReadingWindow(ctx)
                    stripper.startPage = i + 1
                    stripper.endPage = i + 1
                    val raw = runCatching { stripper.getText(doc) }.getOrNull().orEmpty()
                    chunk[i] = parseParagraphs(raw)
                    if (chunk.size >= chunkSize) {
                        onChunkReady(HashMap(chunk))
                        chunk.clear()
                    }
                }
                if (chunk.isNotEmpty()) {
                    onChunkReady(HashMap(chunk))
                }
            }
        }
    }

    private suspend fun waitForQuietReadingWindow(ctx: kotlin.coroutines.CoroutineContext) {
        while (true) {
            ctx.ensureActive()
            val lastTurn = lastPageTurnElapsedMs
            if (lastTurn == 0L) return
            val elapsed = SystemClock.elapsedRealtime() - lastTurn
            if (elapsed >= PAGING_QUIET_WINDOW_MS) return
            delay((PAGING_QUIET_WINDOW_MS - elapsed).coerceIn(150L, 450L))
        }
    }

    suspend fun extractPageText(
        context: Context,
        file: File,
        pageIndex: Int
    ): List<String> = withContext(Dispatchers.IO) {
        currentCoroutineContext().ensureActive()
        ensureInitialized(context)
        pdfBoxMutex.withLock {
            currentCoroutineContext().ensureActive()
            runCatching {
                PDDocument.load(file, createTempMemorySetting(context)).use { doc ->
                    val total = doc.numberOfPages
                    if (total <= 0) return@use emptyList()
                    val oneBased = (pageIndex + 1).coerceIn(1, total)
                    val stripper = PDFTextStripper().apply {
                        startPage = oneBased
                        endPage = oneBased
                        sortByPosition = true
                    }
                    val raw = stripper.getText(doc) ?: ""
                    parseParagraphs(raw)
                }
            }.getOrElse { emptyList() }
        }
    }

    private fun parseParagraphs(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return raw.split(PARAGRAPH_SPLIT_REGEX)
            .map { block ->
                block.replace(HYPHEN_BREAK_REGEX, "")
                    .replace(WHITESPACE_REGEX, " ")
                    .trim()
            }
            .filter { it.isNotBlank() }
    }

    suspend fun extractCoverThumbnail(file: File, targetCoverFile: File): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val sig = fileSignature(file)
            val bitmap = synchronized(pdfLock) {
                val renderer = openOrReuseRendererLocked(file, sig) ?: return@synchronized null
                if (renderer.pageCount == 0) return@synchronized null
                renderer.openPage(0).use { page ->
                    val aspect = page.height.toFloat() / page.width.toFloat().coerceAtLeast(1f)
                    val width = if (aspect > 1.5f) {
                        (1140f / aspect).toInt().coerceAtLeast(1)
                    } else {
                        760
                    }
                    val height = (width * aspect).toInt().coerceAtLeast(1)
                    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    Canvas(bmp).drawColor(Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bmp
                }
            } ?: return@runCatching false

            targetCoverFile.parentFile?.mkdirs()
            FileOutputStream(targetCoverFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
            bitmap.recycle()
            targetCoverFile.exists() && targetCoverFile.length() > 0L
        }.getOrDefault(false)
    }
}
