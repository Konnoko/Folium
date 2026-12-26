package com.example.reader

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipFile

data class CbzMetadata(
    val title: String,
    val author: String,
    val pageCount: Int
)

data class CbzImportInfo(
    val metadata: CbzMetadata,
    val hasCover: Boolean
)

object CbzEngine {

    private const val DEFAULT_MAX_DIM_PX = 1800
    private const val COVER_MAX_DIM_PX = 850

    private val imageExtensions = setOf(
        "jpg", "jpeg", "jfif", "png", "webp", "bmp", "gif", "heic", "heif", "avif"
    )

    // Bounded in-memory bitmap cache (up to 48 MB or 1/8 of heap, whichever is smaller).
    // Cached bitmaps are never manually recycled because Compose may still draw them on the UI thread.
    private val maxCacheKb: Int = minOf(
        (Runtime.getRuntime().maxMemory() / 1024L).toInt() / 8,
        48 * 1024
    ).coerceAtLeast(8 * 1024)

    private val pageCache = object : LruCache<String, Bitmap>(maxCacheKb) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    // Cache of sorted entry names per file signature to avoid re-scanning/sorting on every page turn.
    private val entryListCache = object : LruCache<String, List<String>>(24) {}

    // Single reusable open ZipFile handle for the active CBZ to avoid central-directory re-parsing on every turn.
    private val zipLock = Any()
    private var activeZipKey: String? = null
    private var activeZipFile: ZipFile? = null

    private val inFlightKeys = ConcurrentHashMap.newKeySet<String>()

    private fun fileSignature(file: File): String =
        "${file.absolutePath}|${file.lastModified()}|${file.length()}"

    private fun pageCacheKey(file: File, pageIndex: Int, maxDimensionPx: Int): String =
        "${fileSignature(file)}|$pageIndex|$maxDimensionPx"

    fun getCachedPage(
        file: File,
        pageIndex: Int,
        maxDimensionPx: Int = DEFAULT_MAX_DIM_PX
    ): Bitmap? {
        val key = pageCacheKey(file, pageIndex, maxDimensionPx)
        return pageCache.get(key)?.takeIf { !it.isRecycled }
    }

    suspend fun extractMetadata(file: File): CbzMetadata = withContext(Dispatchers.IO) {
        val count = runCatching {
            getSortedEntryNames(file).size
        }.getOrDefault(1).coerceAtLeast(1)

        CbzMetadata(
            title = file.nameWithoutExtension,
            author = "Archivo CBZ",
            pageCount = count
        )
    }

    /**
     * Opens the CBZ once during import to extract both page count and cover thumbnail.
     */
    suspend fun extractMetadataAndCover(
        file: File,
        targetCoverFile: File
    ): CbzImportInfo = withContext(Dispatchers.IO) {
        var pageCount = 1
        var hasCover = false
        runCatching {
            ZipFile(file).use { zip ->
                val names = extractSortedImageNames(zip)
                pageCount = names.size.coerceAtLeast(1)
                entryListCache.put(fileSignature(file), names)

                val firstName = names.firstOrNull()
                if (firstName != null) {
                    val bytes = readZipEntryBytes(zip, firstName)
                    if (bytes != null) {
                        val bitmap = decodeHighQualityCover(bytes, maxDimensionPx = COVER_MAX_DIM_PX)
                        if (bitmap != null) {
                            targetCoverFile.parentFile?.mkdirs()
                            BufferedOutputStream(FileOutputStream(targetCoverFile), 32 * 1024).use { out ->
                                bitmap.compress(Bitmap.CompressFormat.JPEG, 86, out)
                            }
                            bitmap.recycle()
                            hasCover = targetCoverFile.exists() && targetCoverFile.length() > 0L
                        }
                    }
                }
            }
        }
        CbzImportInfo(
            metadata = CbzMetadata(
                title = file.nameWithoutExtension,
                author = "Archivo CBZ",
                pageCount = pageCount
            ),
            hasCover = hasCover
        )
    }

    suspend fun renderPageBitmap(
        file: File,
        pageIndex: Int,
        maxDimensionPx: Int = DEFAULT_MAX_DIM_PX
    ): Bitmap? = withContext(Dispatchers.IO) {
        val key = pageCacheKey(file, pageIndex, maxDimensionPx)
        pageCache.get(key)?.takeIf { !it.isRecycled }?.let { return@withContext it }

        val bytes = readPageBytes(file, pageIndex) ?: return@withContext null
        val decoded = decodeBytesBitmap(bytes, maxDimensionPx) ?: return@withContext null
        pageCache.put(key, decoded)
        decoded
    }

    /**
     * Extracts a normalized region [0..1] from the FULL native-resolution CBZ page image in ARGB_8888
     * for maximum OCR accuracy on small, colored, or outlined manga speech bubbles.
     */
    suspend fun renderPageRegionBitmap(
        file: File,
        pageIndex: Int,
        normCrop: NormRect,
        maxDimensionPx: Int = 4096
    ): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = readPageBytes(file, pageIndex) ?: return@runCatching null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val origW = bounds.outWidth
            val origH = bounds.outHeight
            if (origW <= 0 || origH <= 0) return@runCatching null

            val minW = minOf(8, origW).coerceAtLeast(1)
            val minH = minOf(8, origH).coerceAtLeast(1)
            val left = kotlin.math.round(normCrop.left * origW).toInt().coerceIn(0, (origW - minW).coerceAtLeast(0))
            val top = kotlin.math.round(normCrop.top * origH).toInt().coerceIn(0, (origH - minH).coerceAtLeast(0))
            val right = kotlin.math.round(normCrop.right * origW).toInt().coerceIn((left + minW).coerceAtMost(origW), origW)
            val bottom = kotlin.math.round(normCrop.bottom * origH).toInt().coerceIn((top + minH).coerceAtMost(origH), origH)

            val regionRect = android.graphics.Rect(left, top, right, bottom)
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
                val regionMax = maxOf(right - left, bottom - top)
                var sample = 1
                while ((regionMax / sample) > maxDimensionPx) sample *= 2
                inSampleSize = sample
            }

            // Fast native region decode (JPG/PNG/WebP/HEIF)
            val regionBmp = runCatching {
                val decoder = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                    android.graphics.BitmapRegionDecoder.newInstance(bytes, 0, bytes.size)
                } else {
                    @Suppress("DEPRECATION")
                    android.graphics.BitmapRegionDecoder.newInstance(bytes, 0, bytes.size, false)
                }
                try {
                    decoder?.decodeRegion(regionRect, opts)
                } finally {
                    decoder?.recycle()
                }
            }.getOrNull()

            if (regionBmp != null) return@runCatching regionBmp

            // Fallback for formats not supported by BitmapRegionDecoder (e.g., GIF/AVIF)
            val full = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return@runCatching null
            try {
                val fW = full.width
                val fH = full.height
                val fLeft = kotlin.math.round(normCrop.left * fW).toInt().coerceIn(0, (fW - 1).coerceAtLeast(0))
                val fTop = kotlin.math.round(normCrop.top * fH).toInt().coerceIn(0, (fH - 1).coerceAtLeast(0))
                val fRight = kotlin.math.round(normCrop.right * fW).toInt().coerceIn((fLeft + 1).coerceAtMost(fW), fW)
                val fBottom = kotlin.math.round(normCrop.bottom * fH).toInt().coerceIn((fTop + 1).coerceAtMost(fH), fH)
                Bitmap.createBitmap(full, fLeft, fTop, (fRight - fLeft).coerceAtLeast(1), (fBottom - fTop).coerceAtLeast(1))
            } finally {
                if (!full.isRecycled) full.recycle()
            }
        }.getOrNull()
    }

    suspend fun preloadPage(
        file: File,
        pageIndex: Int,
        maxDimensionPx: Int = DEFAULT_MAX_DIM_PX
    ) = withContext(Dispatchers.IO) {
        if (pageIndex < 0) return@withContext
        val key = pageCacheKey(file, pageIndex, maxDimensionPx)
        if (pageCache.get(key)?.takeIf { !it.isRecycled } != null) return@withContext
        if (!inFlightKeys.add(key)) return@withContext
        try {
            val count = getSortedEntryNames(file).size
            if (pageIndex >= count) return@withContext
            val bytes = readPageBytes(file, pageIndex) ?: return@withContext
            val decoded = decodeBytesBitmap(bytes, maxDimensionPx) ?: return@withContext
            pageCache.put(key, decoded)
        } catch (_: Throwable) {
            // Prefetch failures are non-fatal; user-triggered load will retry if needed.
        } finally {
            inFlightKeys.remove(key)
        }
    }

    suspend fun extractCoverThumbnail(file: File, targetCoverFile: File): Boolean = withContext(Dispatchers.IO) {
        extractMetadataAndCover(file, targetCoverFile).hasCover
    }

    fun releaseActiveZip() {
        synchronized(zipLock) {
            runCatching { activeZipFile?.close() }
            activeZipFile = null
            activeZipKey = null
        }
    }

    fun evictBook(file: File) {
        val prefix = "${file.absolutePath}|"
        pageCache.snapshot().keys
            .filter { it.startsWith(prefix) }
            .forEach { pageCache.remove(it) }
        entryListCache.snapshot().keys
            .filter { it.startsWith(prefix) }
            .forEach { entryListCache.remove(it) }
    }

    fun trimMemory() {
        pageCache.evictAll()
    }

    private fun getSortedEntryNames(file: File): List<String> {
        val sig = fileSignature(file)
        entryListCache.get(sig)?.let { return it }
        return synchronized(zipLock) {
            entryListCache.get(sig)?.let { return it }
            val zip = openOrReuseZipLocked(file, sig) ?: return emptyList()
            val names = extractSortedImageNames(zip)
            entryListCache.put(sig, names)
            names
        }
    }

    private fun readPageBytes(file: File, pageIndex: Int): ByteArray? = runCatching {
        val sig = fileSignature(file)
        synchronized(zipLock) {
            val zip = openOrReuseZipLocked(file, sig) ?: return@runCatching null
            val names = entryListCache.get(sig) ?: extractSortedImageNames(zip).also {
                entryListCache.put(sig, it)
            }
            if (names.isEmpty()) return@runCatching null
            val entryName = names[pageIndex.coerceIn(0, names.lastIndex)]
            readZipEntryBytes(zip, entryName)
        }
    }.getOrNull()

    private fun openOrReuseZipLocked(file: File, sig: String): ZipFile? {
        if (activeZipKey == sig && activeZipFile != null) {
            return activeZipFile
        }
        runCatching { activeZipFile?.close() }
        activeZipFile = null
        activeZipKey = null
        val opened = runCatching { ZipFile(file) }.getOrNull() ?: return null
        activeZipFile = opened
        activeZipKey = sig
        return opened
    }

    private fun extractSortedImageNames(zip: ZipFile): List<String> {
        val names = ArrayList<String>()
        val entries = zip.entries()
        while (entries.hasMoreElements()) {
            val entry = entries.nextElement()
            if (entry.isDirectory) continue
            val name = entry.name
            if (name.startsWith("__MACOSX")) continue
            val slashIdx = name.lastIndexOf('/')
            val base = if (slashIdx >= 0) name.substring(slashIdx + 1) else name
            if (base.startsWith(".")) continue
            val dotIdx = base.lastIndexOf('.')
            if (dotIdx < 0 || dotIdx == base.lastIndex) continue
            val ext = base.substring(dotIdx + 1).lowercase()
            if (ext in imageExtensions) {
                names.add(name)
            }
        }
        names.sortWith { a, b -> naturalCompare(a, b) }
        return names
    }

    private fun readZipEntryBytes(zip: ZipFile, entryName: String): ByteArray? {
        val entry = zip.getEntry(entryName) ?: return null
        return zip.getInputStream(entry).use { stream ->
            stream.readBytes()
        }
    }

    private fun decodeBytesBitmap(bytes: ByteArray, maxDimensionPx: Int): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
        val origW = boundsOpts.outWidth
        val origH = boundsOpts.outHeight
        if (origW <= 0 || origH <= 0) return null

        var sampleSize = 1
        while ((origW / sampleSize) > maxDimensionPx || (origH / sampleSize) > maxDimensionPx) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            // Halves RAM & GPU upload cost for opaque manga pages (JPG/WebP); Android keeps alpha if present in PNG.
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
    }

    private fun decodeHighQualityCover(bytes: ByteArray, maxDimensionPx: Int): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
        val origW = boundsOpts.outWidth
        val origH = boundsOpts.outHeight
        if (origW <= 0 || origH <= 0) return null

        // Keep decoded dimension >= maxDimensionPx before smooth bilinear downscaling.
        var sampleSize = 1
        while (maxOf(origW, origH) / (sampleSize * 2) >= maxDimensionPx) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts) ?: return null
        val maxSide = maxOf(decoded.width, decoded.height)
        val scaled = if (maxSide > maxDimensionPx) {
            val scale = maxDimensionPx.toFloat() / maxSide.toFloat()
            val dstW = (decoded.width * scale).toInt().coerceAtLeast(1)
            val dstH = (decoded.height * scale).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, dstW, dstH, true).also {
                if (it !== decoded && !decoded.isRecycled) decoded.recycle()
            }
        } else {
            decoded
        }

        if (!scaled.hasAlpha()) return scaled

        val opaque = Bitmap.createBitmap(scaled.width, scaled.height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(opaque)
        canvas.drawColor(android.graphics.Color.WHITE)
        canvas.drawBitmap(scaled, 0f, 0f, null)
        if (!scaled.isRecycled) scaled.recycle()
        return opaque
    }

    /**
     * Zero-allocation natural sort comparator (handles "page_2.jpg" < "page_10.jpg").
     */
    internal fun naturalCompare(a: String, b: String): Int {
        var ia = 0
        var ib = 0
        val lenA = a.length
        val lenB = b.length

        while (ia < lenA && ib < lenB) {
            val ca = a[ia]
            val cb = b[ib]
            val digitA = ca in '0'..'9'
            val digitB = cb in '0'..'9'

            if (digitA && digitB) {
                val startA = ia
                while (ia < lenA && a[ia] in '0'..'9') ia++
                val startB = ib
                while (ib < lenB && b[ib] in '0'..'9') ib++

                var trimA = startA
                while (trimA < ia - 1 && a[trimA] == '0') trimA++
                var trimB = startB
                while (trimB < ib - 1 && b[trimB] == '0') trimB++

                val sigLenA = ia - trimA
                val sigLenB = ib - trimB
                if (sigLenA != sigLenB) return sigLenA.compareTo(sigLenB)

                for (k in 0 until sigLenA) {
                    val da = a[trimA + k]
                    val db = b[trimB + k]
                    if (da != db) return da.compareTo(db)
                }
                // Tie-break by raw digit length (e.g., "01" vs "1")
                val rawLenCmp = (ia - startA).compareTo(ib - startB)
                if (rawLenCmp != 0) return rawLenCmp
            } else {
                val la = ca.lowercaseChar()
                val lb = cb.lowercaseChar()
                if (la != lb) return la.compareTo(lb)
                ia++
                ib++
            }
        }
        return (lenA - ia).compareTo(lenB - ib)
    }
}
