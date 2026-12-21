package com.example

import com.example.reader.OcrCropGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class OcrCropGeometryTest {

    @Test
    fun fitRect_letterboxesPortraitPageInsideLandscapeViewport() {
        val fit = OcrCropGeometry.computeFitRect(
            viewportW = 1000f,
            viewportH = 600f,
            padLeft = 0f,
            padTop = 0f,
            padRight = 0f,
            padBottom = 0f,
            contentW = 500f,
            contentH = 1000f
        )
        assertEquals(300f, fit.width, 0.01f)
        assertEquals(600f, fit.height, 0.01f)
        assertEquals(350f, fit.left, 0.01f)
        assertEquals(0f, fit.top, 0.01f)
    }

    @Test
    fun screenRect_unzoomedWithPadding_mapsExactBitmapRegion() {
        // Viewport 1000x2000, pad 0x0, bitmap 1000x1000 -> fitted centered at y=[500..1500]
        val norm = OcrCropGeometry.screenRectToBitmapNormalized(
            cropLeft = 250f,
            cropTop = 750f,
            cropRight = 750f,
            cropBottom = 1250f,
            viewportW = 1000f,
            viewportH = 2000f,
            padLeft = 0f,
            padTop = 0f,
            padRight = 0f,
            padBottom = 0f,
            bitmapW = 1000f,
            bitmapH = 1000f,
            scale = 1f,
            offsetX = 0f,
            offsetY = 0f
        )
        assertNotNull(norm)
        assertEquals(0.25f, norm!!.left, 0.001f)
        assertEquals(0.25f, norm.top, 0.001f)
        assertEquals(0.75f, norm.right, 0.001f)
        assertEquals(0.75f, norm.bottom, 0.001f)
    }

    @Test
    fun screenRect_zoomedAndPanned_invertsGraphicsLayerTransform() {
        // Viewport 1000x1000, bitmap 1000x1000 -> fit fills viewport [0..1000]
        // Scale 2x around center (500,500), offset (+100, -200).
        // Bitmap point (0.5, 0.5) -> screen (600, 300)
        // Bitmap point (0.6, 0.7) -> unscaled (600, 700) -> scaled (700, 900) -> offset (800, 700)
        val norm = OcrCropGeometry.screenRectToBitmapNormalized(
            cropLeft = 600f,
            cropTop = 300f,
            cropRight = 800f,
            cropBottom = 700f,
            viewportW = 1000f,
            viewportH = 1000f,
            padLeft = 0f,
            padTop = 0f,
            padRight = 0f,
            padBottom = 0f,
            bitmapW = 1000f,
            bitmapH = 1000f,
            scale = 2f,
            offsetX = 100f,
            offsetY = -200f
        )
        assertNotNull(norm)
        assertEquals(0.5f, norm!!.left, 0.001f)
        assertEquals(0.5f, norm.top, 0.001f)
        assertEquals(0.6f, norm.right, 0.001f)
        assertEquals(0.7f, norm.bottom, 0.001f)
    }

    @Test
    fun screenRect_outsideLetterbox_returnsNull() {
        // Bitmap centered at y=[500..1500] in 1000x2000 viewport
        val norm = OcrCropGeometry.screenRectToBitmapNormalized(
            cropLeft = 100f,
            cropTop = 50f,
            cropRight = 900f,
            cropBottom = 400f,
            viewportW = 1000f,
            viewportH = 2000f,
            padLeft = 0f,
            padTop = 0f,
            padRight = 0f,
            padBottom = 0f,
            bitmapW = 1000f,
            bitmapH = 1000f,
            scale = 1f,
            offsetX = 0f,
            offsetY = 0f
        )
        assertNull(norm)
    }

    @Test
    fun screenRect_partiallyOverlappingLetterbox_clampsToBitmapBounds() {
        // Bitmap centered at y=[500..1500] in 1000x2000 viewport
        val norm = OcrCropGeometry.screenRectToBitmapNormalized(
            cropLeft = 0f,
            cropTop = 300f,
            cropRight = 500f,
            cropBottom = 1000f,
            viewportW = 1000f,
            viewportH = 2000f,
            padLeft = 0f,
            padTop = 0f,
            padRight = 0f,
            padBottom = 0f,
            bitmapW = 1000f,
            bitmapH = 1000f,
            scale = 1f,
            offsetX = 0f,
            offsetY = 0f
        )
        assertNotNull(norm)
        assertEquals(0f, norm!!.left, 0.001f)
        assertEquals(0f, norm.top, 0.001f)
        assertEquals(0.5f, norm.right, 0.001f)
        assertEquals(0.5f, norm.bottom, 0.001f)
    }
}
