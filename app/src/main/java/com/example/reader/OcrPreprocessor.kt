package com.example.reader

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Generates multiple high-contrast preprocessed variants of a manga/comic crop
 * (clean upscale, stretched grayscale, adaptive local binarization, and inverted contrast)
 * so ML Kit achieves high accuracy even on colored, outlined, textured, or white-on-dark bubbles.
 */
object OcrPreprocessor {

    private const val QUIET_MARGIN_PX = 36
    private const val MIN_SHORT_SIDE_PX = 760
    private const val MAX_LONG_SIDE_PX = 2200
    private const val MAX_UPSCALE_FACTOR = 3.5f

    data class PreprocessedVariant(
        val label: String,
        val bitmap: Bitmap,
        val passWeight: Float
    )

    fun buildVariants(rawCrop: Bitmap): List<PreprocessedVariant> {
        val base = prepareUpscaledWithMargin(rawCrop)
        val gray = createStretchedGrayscale(base, invert = false)
        val adaptive = createAdaptiveBinary(base)
        val inverted = createStretchedGrayscale(base, invert = true)

        return listOf(
            PreprocessedVariant("color_upscale", base, passWeight = 1.0f),
            PreprocessedVariant("grayscale_contrast", gray, passWeight = 1.04f),
            PreprocessedVariant("adaptive_binary", adaptive, passWeight = 1.08f),
            PreprocessedVariant("inverted_contrast", inverted, passWeight = 0.98f)
        )
    }

    /**
     * Converts to ARGB_8888, upscales small manga speech bubbles with bilinear filtering,
     * and adds a clean white quiet zone margin so edge characters are never clipped.
     */
    private fun prepareUpscaledWithMargin(source: Bitmap): Bitmap {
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
     * Converts to luminance grayscale, stretches dynamic range using p3..p97 percentiles
     * to handle washed-out or colored comic art, and optionally inverts for light-on-dark bubbles.
     */
    private fun createStretchedGrayscale(base: Bitmap, invert: Boolean): Bitmap {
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

        // Compute robust min/max ignoring extreme 3% outliers
        val lowTarget = (total * 0.03f).toInt()
        val highTarget = (total * 0.97f).toInt()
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
        val span = (pHigh - pLow).coerceAtLeast(16)

        val outPixels = IntArray(total)
        for (i in 0 until total) {
            var stretched = (((lum[i] - pLow) * 255) / span).coerceIn(0, 255)
            // Mild S-curve contrast boost
            stretched = if (stretched < 128) {
                (stretched * 0.90f).toInt().coerceIn(0, 255)
            } else {
                (128 + (stretched - 128) * 1.12f).toInt().coerceIn(0, 255)
            }
            if (invert) stretched = 255 - stretched
            outPixels[i] = (0xFF shl 24) or (stretched shl 16) or (stretched shl 8) or stretched
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(outPixels, 0, w, 0, 0, w, h)
        if (invert) {
            // Paint white outer quiet border so inverted pass doesn't frame text in solid black
            paintQuietMargin(out, QUIET_MARGIN_PX, Color.WHITE)
        }
        return out
    }

    /**
     * Fast integral-image adaptive thresholding (Bradley-Roth).
     * Excels on colored, textured, purple/pastel manga panels and white-outlined comic fonts
     * by suppressing background gradients while keeping letter strokes crisp black on pure white.
     */
    private fun createAdaptiveBinary(base: Bitmap): Bitmap {
        val w = base.width
        val h = base.height
        val total = w * h
        val pixels = IntArray(total)
        base.getPixels(pixels, 0, w, 0, 0, w, h)

        val lum = IntArray(total)
        for (i in 0 until total) {
            val c = pixels[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            lum[i] = ((r * 77 + g * 150 + b * 29) shr 8).coerceIn(0, 255)
        }

        // Build integral image with 1-px zero border
        val stride = w + 1
        val integral = LongArray(stride * (h + 1))
        for (y in 0 until h) {
            var rowSum = 0L
            val lumRow = y * w
            val curRow = (y + 1) * stride
            val prevRow = y * stride
            for (x in 0 until w) {
                rowSum += lum[lumRow + x]
                integral[curRow + x + 1] = integral[prevRow + x + 1] + rowSum
            }
        }

        // Window radius proportional to image size so bold comic strokes stay intact
        val radius = (min(w, h) / 22).coerceIn(12, 34)
        val outPixels = IntArray(total)
        val bias = 0.84f // Slightly aggressive to suppress textured/colored background grain

        for (y in 0 until h) {
            val y1 = (y - radius).coerceAtLeast(0)
            val y2 = (y + radius).coerceAtMost(h - 1)
            val rowTop = y1 * stride
            val rowBot = (y2 + 1) * stride
            val outRow = y * w
            for (x in 0 until w) {
                val x1 = (x - radius).coerceAtLeast(0)
                val x2 = (x + radius).coerceAtMost(w - 1)
                val count = ((x2 - x1 + 1) * (y2 - y1 + 1)).toLong()
                val sum = integral[rowBot + x2 + 1] -
                    integral[rowTop + x2 + 1] -
                    integral[rowBot + x1] +
                    integral[rowTop + x1]
                val localMean = sum / count.toFloat()
                val isInk = lum[outRow + x] < (localMean * bias)
                val v = if (isInk) 0 else 255
                outPixels[outRow + x] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
            }
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(outPixels, 0, w, 0, 0, w, h)
        paintQuietMargin(out, QUIET_MARGIN_PX, Color.WHITE)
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
