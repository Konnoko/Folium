package com.example.reader

import kotlin.math.max
import kotlin.math.min

/**
 * Normalized rectangle in [0f, 1f] coordinates relative to a bitmap's natural width and height.
 */
data class NormRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
}

/**
 * Pixel rectangle where ContentScale.Fit places a bitmap inside a padded viewport before zoom/pan.
 */
data class FittedRect(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float
) {
    val right: Float get() = left + width
    val bottom: Float get() = top + height
}

object OcrCropGeometry {

    fun computeFitRect(
        viewportW: Float,
        viewportH: Float,
        padLeft: Float,
        padTop: Float,
        padRight: Float,
        padBottom: Float,
        contentW: Float,
        contentH: Float
    ): FittedRect {
        val availW = (viewportW - padLeft - padRight).coerceAtLeast(1f)
        val availH = (viewportH - padTop - padBottom).coerceAtLeast(1f)
        if (contentW <= 0f || contentH <= 0f) {
            return FittedRect(padLeft, padTop, availW, availH)
        }
        val fitScale = min(availW / contentW, availH / contentH)
        val drawW = contentW * fitScale
        val drawH = contentH * fitScale
        val drawLeft = padLeft + (availW - drawW) * 0.5f
        val drawTop = padTop + (availH - drawH) * 0.5f
        return FittedRect(drawLeft, drawTop, drawW, drawH)
    }

    /**
     * Converts a crop rectangle in viewer-viewport pixel coordinates into normalized [0f, 1f]
     * coordinates on the original bitmap, accounting for Image padding, ContentScale.Fit,
     * and Compose graphicsLayer scale/translation around the viewport center pivot.
     *
     * Returns null if the crop rectangle has no overlap with the displayed bitmap.
     */
    fun screenRectToBitmapNormalized(
        cropLeft: Float,
        cropTop: Float,
        cropRight: Float,
        cropBottom: Float,
        viewportW: Float,
        viewportH: Float,
        padLeft: Float,
        padTop: Float,
        padRight: Float,
        padBottom: Float,
        bitmapW: Float,
        bitmapH: Float,
        scale: Float,
        offsetX: Float,
        offsetY: Float
    ): NormRect? {
        if (viewportW <= 0f || viewportH <= 0f || bitmapW <= 0f || bitmapH <= 0f) return null
        val safeScale = if (scale.isFinite() && scale > 0.01f) scale else 1f
        val safeCropLeft = min(cropLeft, cropRight)
        val safeCropRight = max(cropLeft, cropRight)
        val safeCropTop = min(cropTop, cropBottom)
        val safeCropBottom = max(cropTop, cropBottom)

        val fit = computeFitRect(
            viewportW = viewportW,
            viewportH = viewportH,
            padLeft = padLeft,
            padTop = padTop,
            padRight = padRight,
            padBottom = padBottom,
            contentW = bitmapW,
            contentH = bitmapH
        )
        if (fit.width <= 0f || fit.height <= 0f) return null

        val cx = viewportW * 0.5f
        val cy = viewportH * 0.5f

        fun toNormX(screenX: Float): Float {
            val unscaledX = ((screenX - offsetX - cx) / safeScale) + cx
            return (unscaledX - fit.left) / fit.width
        }

        fun toNormY(screenY: Float): Float {
            val unscaledY = ((screenY - offsetY - cy) / safeScale) + cy
            return (unscaledY - fit.top) / fit.height
        }

        val rawLeft = toNormX(safeCropLeft)
        val rawRight = toNormX(safeCropRight)
        val rawTop = toNormY(safeCropTop)
        val rawBottom = toNormY(safeCropBottom)

        // No overlap with the actual bitmap image
        if (rawRight <= 0f || rawLeft >= 1f || rawBottom <= 0f || rawTop >= 1f) {
            return null
        }

        val left = rawLeft.coerceIn(0f, 1f)
        val top = rawTop.coerceIn(0f, 1f)
        val right = rawRight.coerceIn(0f, 1f)
        val bottom = rawBottom.coerceIn(0f, 1f)

        if (right - left < 0.005f || bottom - top < 0.005f) return null
        return NormRect(left, top, right, bottom)
    }
}
