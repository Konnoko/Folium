package com.example.reader

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Conservative manga OCR preprocessor.
 *
 * Avoids aggressive adaptive binarization on illustrated/textured panels because local
 * thresholding turns screentones, hatching, and artwork grain into phantom black strokes
 * that ML Kit hallucinates as extra letters.
 */
object OcrPreprocessor {

    private const val QUIET_MARGIN_PX = 36
    private const val MIN_SHORT_SIDE_PX = 520
    private const val MAX_LONG_SIDE_PX = 2200
    private const val MAX_UPSCALE_FACTOR = 2.5f

    data class PreprocessedVariant(
        val label: String,
        val bitmap: Bitmap,
        val passWeight: Float,
        val isFallbackOnly: Boolean = false
    )

    fun buildVariants(rawCrop: Bitmap): List<PreprocessedVariant> {
        val base = prepareCleanCropWithMargin(rawCrop)
        val medianLum = estimateForegroundMedianLuminance(base)
        val gentleGray = createGentleGrayscale(base, invert = false)

        val variants = mutableListOf(
            // Trust the faithful, un-distorted crop most to avoid hallucinated artifacts
            PreprocessedVariant("clean_color", base, passWeight = 1.12f, isFallbackOnly = false),
            PreprocessedVariant("gentle_gray", gentleGray, passWeight = 1.00f, isFallbackOnly = false)
        )

        // Only run an inverted pass when the crop is genuinely dark (white text on dark/black panel).
        // Running inversion on bright/normal pages only creates negative-edge artifacts.
        if (medianLum < 110) {
            val inverted = createGentleGrayscale(base, invert = true)
            variants += PreprocessedVariant("dark_inverted", inverted, passWeight = 1.02f, isFallbackOnly = false)
        } else {
            // Keep inverted as a strict fallback only if normal passes return almost no readable text.
            val invertedFallback = createGentleGrayscale(base, invert = true)
            variants += PreprocessedVariant("inverted_fallback", invertedFallback, passWeight = 0.88f, isFallbackOnly = true)
        }

        return variants
    }

    /**
     * Converts to ARGB_8888, moderately upscales very small crops without over-blurring halos,
     * and adds a clean white quiet margin so edge characters are never clipped.
     */
    private fun prepareCleanCropWithMargin(source: Bitmap): Bitmap {
        val srcW = source.width.coerceAtLeast(1)
        val srcH = source.height.coerceAtLeast(1)
        val shortSide = min(srcW, srcH).toFloat()
        val longSide = max(srcW, srcH).toFloat()

        var scale = 1f
        if (shortSide < MIN_SHORT_SIDE_PX) {
            scale = min(MIN_SHORT_SIDE_PX / shortSide, MAX_UPSCALE_FACTOR)
        }
        if (longSide * scale > MAX_LONG_SIDE_PX) {
            scale = MAX_LONG_SIDE_PX / longSide
        }
        scale = scale.coerceAtLeast(0.5f)

        val drawW = (srcW * scale).roundToInt().coerceAtLeast(1)
        val drawH = (srcH * scale).roundToInt().coerceAtLeast(1)
        val outW = drawW + QUIET_MARGIN_PX * 2
        val outH = drawH + QUIET_MARGIN_PX * 2

        val safeSource = if (source.config == Bitmap.Config.HARDWARE) {
            source.copy(Bitmap.Config.ARGB_8888, false) ?: source
        } else {
            source
        }

        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.WHITE)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val destRect = android.graphics.Rect(
            QUIET_MARGIN_PX,
            QUIET_MARGIN_PX,
            QUIET_MARGIN_PX + drawW,
            QUIET_MARGIN_PX + drawH
        )
        canvas.drawBitmap(safeSource, null, destRect, paint)

        if (safeSource !== source && !safeSource.isRecycled) {
            safeSource.recycle()
        }
        return out
    }

    /**
     * Samples the interior (excluding the white quiet margin) to detect whether a panel is mostly dark.
     */
    private fun estimateForegroundMedianLuminance(bmp: Bitmap): Int {
        val w = bmp.width
        val h = bmp.height
        val xStart = QUIET_MARGIN_PX.coerceAtMost(w / 4)
        val yStart = QUIET_MARGIN_PX.coerceAtMost(h / 4)
        val xEnd = (w - xStart).coerceAtLeast(xStart + 1)
        val yEnd = (h - yStart).coerceAtLeast(yStart + 1)

        val hist = IntArray(256)
        var samples = 0
        val stepX = ((xEnd - xStart) / 48).coerceAtLeast(1)
        val stepY = ((yEnd - yStart) / 48).coerceAtLeast(1)

        var y = yStart
        while (y < yEnd) {
            var x = xStart
            while (x < xEnd) {
                val c = bmp.getPixel(x, y)
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF
                val lum = ((r * 77 + g * 150 + b * 29) shr 8).coerceIn(0, 255)
                hist[lum]++
                samples++
                x += stepX
            }
            y += stepY
        }

        if (samples == 0) return 200
        val half = samples / 2
        var acc = 0
        for (v in 0..255) {
            acc += hist[v]
            if (acc >= half) return v
        }
        return 128
    }

    /**
     * Gentle luminance grayscale with soft dynamic range normalization (no harsh binarization or S-curve).
     */
    private fun createGentleGrayscale(base: Bitmap, invert: Boolean): Bitmap {
        val w = base.width
        val h = base.height
        val total = w * h
        val pixels = IntArray(total)
        base.getPixels(pixels, 0, w, 0, 0, w, h)

        val hist = IntArray(256)
        val lum = IntArray(total)
        for (i in 0 until total) {
            val c = pixels[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            val y = ((r * 77 + g * 150 + b * 29) shr 8).coerceIn(0, 255)
            lum[i] = y
            hist[y]++
        }

        // Gentle p1..p99 stretch preserves anti-aliasing and white halos cleanly
        val lowTarget = (total * 0.01f).toInt()
        val highTarget = (total * 0.99f).toInt()
        var acc = 0
        var pLow = 0
        var pHigh = 255
        for (v in 0..255) {
            acc += hist[v]
            if (acc >= lowTarget) {
                pLow = v
                break
            }
        }
        acc = 0
        for (v in 0..255) {
            acc += hist[v]
            if (acc >= highTarget) {
                pHigh = v
                break
            }
        }
        val span = (pHigh - pLow).coerceAtLeast(32)

        val outPixels = IntArray(total)
        for (i in 0 until total) {
            var v = (((lum[i] - pLow) * 255) / span).coerceIn(0, 255)
            if (invert) v = 255 - v
            outPixels[i] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(outPixels, 0, w, 0, 0, w, h)
        if (invert) {
            paintQuietMargin(out, QUIET_MARGIN_PX, Color.WHITE)
        }
        return out
    }

    private fun paintQuietMargin(bitmap: Bitmap, margin: Int, color: Int) {
        val canvas = Canvas(bitmap)
        val paint = Paint().apply { this.color = color }
        val w = bitmap.width.toFloat()
        val h = bitmap.height.toFloat()
        val m = margin.toFloat()
        canvas.drawRect(0f, 0f, w, m, paint)
        canvas.drawRect(0f, h - m, w, h, paint)
        canvas.drawRect(0f, m, m, h - m, paint)
        canvas.drawRect(w - m, m, w, h - m, paint)
    }
}
