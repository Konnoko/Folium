package com.example.reader

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

data class CbzMetadata(
    val title: String,
    val author: String,
    val pageCount: Int
)

object CbzEngine {

    private val imageExtensions = setOf(
        "jpg", "jpeg", "jfif", "png", "webp", "bmp", "gif", "heic", "heif", "avif"
    )

    suspend fun extractMetadata(file: File): CbzMetadata = withContext(Dispatchers.IO) {
        val count = runCatching {
            ZipFile(file).use { zip -> sortedImageEntries(zip).size }
        }.getOrDefault(1).coerceAtLeast(1)

        CbzMetadata(
            title = file.nameWithoutExtension,
            author = "Archivo CBZ",
            pageCount = count
        )
    }

    suspend fun renderPageBitmap(
        file: File,
        pageIndex: Int,
        maxDimensionPx: Int = 1800
    ): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            ZipFile(file).use { zip ->
                val entries = sortedImageEntries(zip)
                if (entries.isEmpty()) return@use null
                val entry = entries[pageIndex.coerceIn(0, entries.lastIndex)]
                decodeZipEntryBitmap(zip, entry, maxDimensionPx)
            }
        }.getOrNull()
    }

    suspend fun extractCoverThumbnail(file: File, targetCoverFile: File): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = ZipFile(file).use { zip ->
                val entries = sortedImageEntries(zip)
                val first = entries.firstOrNull() ?: return@use null
                decodeZipEntryBitmap(zip, first, maxDimensionPx = 480)
            } ?: return@runCatching false

            targetCoverFile.parentFile?.mkdirs()
            FileOutputStream(targetCoverFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 86, out)
            }
            bitmap.recycle()
            targetCoverFile.exists() && targetCoverFile.length() > 0L
        }.getOrDefault(false)
    }

    private fun sortedImageEntries(zip: ZipFile): List<ZipEntry> {
        return zip.entries().asSequence()
            .filter { !it.isDirectory }
            .filter { entry ->
                val name = entry.name
                val base = name.substringAfterLast('/')
                val ext = base.substringAfterLast('.', "").lowercase()
                !name.startsWith("__MACOSX") &&
                    !base.startsWith(".") &&
                    ext in imageExtensions
            }
            .sortedWith { a, b -> naturalCompare(a.name, b.name) }
            .toList()
    }

    private fun decodeZipEntryBitmap(zip: ZipFile, entry: ZipEntry, maxDimensionPx: Int): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        zip.getInputStream(entry).use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val origW = boundsOpts.outWidth
        val origH = boundsOpts.outHeight
        if (origW <= 0 || origH <= 0) return null

        var sampleSize = 1
        while ((origW / sampleSize) > maxDimensionPx || (origH / sampleSize) > maxDimensionPx) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return zip.getInputStream(entry).use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        }
    }

    private fun naturalCompare(a: String, b: String): Int {
        val chunksA = splitNatural(a.lowercase())
        val chunksB = splitNatural(b.lowercase())
        val limit = minOf(chunksA.size, chunksB.size)
        for (i in 0 until limit) {
            val ca = chunksA[i]
            val cb = chunksB[i]
            val na = ca.toLongOrNull()
            val nb = cb.toLongOrNull()
            val cmp = if (na != null && nb != null) {
                na.compareTo(nb)
            } else {
                ca.compareTo(cb)
            }
            if (cmp != 0) return cmp
        }
        return chunksA.size.compareTo(chunksB.size)
    }

    private fun splitNatural(text: String): List<String> =
        Regex("(\\d+|\\D+)").findAll(text).map { it.value }.toList()
}
