package com.example.reader

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class PdfMetadata(
    val title: String,
    val author: String,
    val pageCount: Int
)

object PdfEngine {

    private val PARAGRAPH_SPLIT_REGEX = Regex("\\r?\\n\\s*\\r?\\n")
    private val HYPHEN_BREAK_REGEX = Regex("-\\r?\\n")
    private val WHITESPACE_REGEX = Regex("\\s+")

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

    suspend fun extractMetadata(context: Context, file: File): PdfMetadata = withContext(Dispatchers.IO) {
        ensureInitialized(context)
        var pageCount = 1
        runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    pageCount = renderer.pageCount.coerceAtLeast(1)
                }
            }
        }

        var title = file.nameWithoutExtension
        var author = "Documento PDF"
        runCatching {
            PDDocument.load(file).use { doc ->
                val info = doc.documentInformation
                if (!info?.title.isNullOrBlank()) title = info.title.trim()
                if (!info?.author.isNullOrBlank()) author = info.author.trim()
                if (doc.numberOfPages > 0) pageCount = doc.numberOfPages
            }
        }
        PdfMetadata(title = title, author = author, pageCount = pageCount)
    }

    suspend fun renderPageBitmap(
        file: File,
        pageIndex: Int,
        targetWidthPx: Int = 1440
    ): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount == 0) return@use null
                    val safeIndex = pageIndex.coerceIn(0, renderer.pageCount - 1)
                    renderer.openPage(safeIndex).use { page ->
                        val aspect = page.height.toFloat() / page.width.toFloat().coerceAtLeast(1f)
                        val width = targetWidthPx.coerceIn(720, 2048)
                        val height = (width * aspect).toInt().coerceAtLeast(1)
                        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(bitmap)
                        canvas.drawColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                }
            }
        }.getOrNull()
    }

    suspend fun renderPageRegionBitmap(
        file: File,
        pageIndex: Int,
        normCrop: NormRect,
        maxDimensionPx: Int = 3600
    ): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount == 0) return@use null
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
            }
        }.getOrNull()
    }

    suspend fun extractPageText(
        context: Context,
        file: File,
        pageIndex: Int
    ): List<String> = withContext(Dispatchers.IO) {
        ensureInitialized(context)
        runCatching {
            PDDocument.load(file).use { doc ->
                val total = doc.numberOfPages
                if (total <= 0) return@use emptyList()
                val oneBased = (pageIndex + 1).coerceIn(1, total)
                val stripper = PDFTextStripper().apply {
                    startPage = oneBased
                    endPage = oneBased
                    sortByPosition = true
                }
                val raw = stripper.getText(doc) ?: ""
                raw.split(PARAGRAPH_SPLIT_REGEX)
                    .map { block ->
                        block.replace(HYPHEN_BREAK_REGEX, "")
                            .replace(WHITESPACE_REGEX, " ")
                            .trim()
                    }
                    .filter { it.isNotBlank() }
            }
        }.getOrElse { emptyList() }
    }

    suspend fun extractCoverThumbnail(file: File, targetCoverFile: File): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount == 0) return@use null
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
                }
            } ?: return@runCatching false

            targetCoverFile.parentFile?.mkdirs()
            java.io.FileOutputStream(targetCoverFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
            bitmap.recycle()
            targetCoverFile.exists() && targetCoverFile.length() > 0L
        }.getOrDefault(false)
    }
}
