package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.hypot

private enum class CropDragMode {
    NONE,
    MOVE_BOX,
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
    LEFT,
    RIGHT,
    TOP,
    BOTTOM,
    TRANSFORM_IMAGE
}

/**
 * Samsung Capture-style on-screen OCR crop viewfinder.
 *
 * Uses four translucent scrim rects (no BlendMode.Clear) so the selected area stays crystal clear
 * on all hardware-accelerated surfaces without black cutout artifacts.
 *
 * Gestures:
 * - Drag any corner bracket or edge handle to resize the box.
 * - Drag inside the box to move it freely.
 * - Drag outside the box, or pinch with two fingers anywhere, to pan and zoom the underlying page.
 */
@Composable
fun OcrCropOverlay(
    cropRect: Rect?,
    onCropRectChange: (rectPx: Rect, viewportW: Float, viewportH: Float) -> Unit,
    onTransformImage: (pan: Offset, zoom: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val cornerHitPx = with(density) { 36.dp.toPx() }
    val edgeHitPx = with(density) { 24.dp.toPx() }
    val minBoxPx = with(density) { 48.dp.toPx() }
    val bracketLenPx = with(density) { 22.dp.toPx() }
    val bracketOuterStrokePx = with(density) { 5.5.dp.toPx() }
    val bracketInnerStrokePx = with(density) { 3.2.dp.toPx() }
    val edgeBarLenPx = with(density) { 24.dp.toPx() }
    val borderStrokePx = with(density) { 1.dp.toPx() }
    val edgeMarginPx = with(density) { 4.dp.toPx() }

    val latestOnCropChange by rememberUpdatedState(onCropRectChange)
    val latestOnTransform by rememberUpdatedState(onTransformImage)
    val latestCropRect by rememberUpdatedState(cropRect)

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val viewW = with(density) { maxWidth.toPx() }
        val viewH = with(density) { maxHeight.toPx() }

        LaunchedEffect(viewW, viewH) {
            if (viewW > 0f && viewH > 0f && latestCropRect == null) {
                val initRect = Rect(
                    left = viewW * 0.14f,
                    top = viewH * 0.30f,
                    right = viewW * 0.86f,
                    bottom = viewH * 0.58f
                )
                latestOnCropChange(initRect, viewW, viewH)
            }
        }

        val activeRect = cropRect ?: Rect(
            left = viewW * 0.14f,
            top = viewH * 0.30f,
            right = viewW * 0.86f,
            bottom = viewH * 0.58f
        )

        var currentDragMode by remember { mutableStateOf(CropDragMode.NONE) }

        val gestureModifier = Modifier
            .fillMaxSize()
            .pointerInput(viewW, viewH) {
                if (viewW <= 0f || viewH <= 0f) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val rectAtDown = latestCropRect ?: Rect(
                        left = viewW * 0.14f,
                        top = viewH * 0.30f,
                        right = viewW * 0.86f,
                        bottom = viewH * 0.58f
                    )
                    var mode = hitTestCropRect(
                        point = down.position,
                        rect = rectAtDown,
                        cornerHit = cornerHitPx,
                        edgeHit = edgeHitPx
                    )
                    currentDragMode = mode
                    var workingRect = rectAtDown

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressedChanges = event.changes.filter { it.pressed }
                        if (pressedChanges.isEmpty()) break

                        // Two or more fingers anywhere always pan/zoom the underlying page smoothly.
                        if (pressedChanges.size >= 2) {
                            mode = CropDragMode.TRANSFORM_IMAGE
                            currentDragMode = mode
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val centroidSize = event.calculateCentroidSize(useCurrent = true)
                            if (zoomChange != 1f || panChange != Offset.Zero || centroidSize > 0f) {
                                latestOnTransform(panChange, zoomChange)
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                            continue
                        }

                        val single = pressedChanges.first()
                        val delta = single.position - single.previousPosition
                        if (delta == Offset.Zero) continue

                        if (mode == CropDragMode.TRANSFORM_IMAGE) {
                            latestOnTransform(delta, 1f)
                            single.consume()
                        } else {
                            workingRect = applyCropDrag(
                                rect = workingRect,
                                delta = delta,
                                mode = mode,
                                boundsW = viewW,
                                boundsH = viewH,
                                minSize = minBoxPx,
                                margin = edgeMarginPx
                            )
                            latestOnCropChange(workingRect, viewW, viewH)
                            single.consume()
                        }
                    }
                    currentDragMode = CropDragMode.NONE
                }
            }

        Canvas(modifier = gestureModifier) {
            val w = size.width
            val h = size.height
            val cLeft = activeRect.left.coerceIn(0f, w)
            val cTop = activeRect.top.coerceIn(0f, h)
            val cRight = activeRect.right.coerceIn(cLeft, w)
            val cBottom = activeRect.bottom.coerceIn(cTop, h)
            val cW = cRight - cLeft
            val cH = cBottom - cTop

            // Four translucent scrim regions leaving the selected cutout 100% clear (no BlendMode.Clear).
            val scrimColor = Color.Black.copy(alpha = 0.44f)
            if (cTop > 0f) {
                drawRect(scrimColor, topLeft = Offset.Zero, size = Size(w, cTop))
            }
            if (cBottom < h) {
                drawRect(scrimColor, topLeft = Offset(0f, cBottom), size = Size(w, h - cBottom))
            }
            if (cLeft > 0f && cH > 0f) {
                drawRect(scrimColor, topLeft = Offset(0f, cTop), size = Size(cLeft, cH))
            }
            if (cRight < w && cH > 0f) {
                drawRect(scrimColor, topLeft = Offset(cRight, cTop), size = Size(w - cRight, cH))
            }

            // Crisp hairline border around selection window
            drawRect(
                color = Color.White.copy(alpha = 0.85f),
                topLeft = Offset(cLeft, cTop),
                size = Size(cW, cH),
                style = Stroke(width = borderStrokePx)
            )

            val safeBracketLen = minOf(bracketLenPx, cW * 0.35f, cH * 0.35f).coerceAtLeast(8f)
            val cornersPath = Path().apply {
                // Top-left
                moveTo(cLeft, cTop + safeBracketLen)
                lineTo(cLeft, cTop)
                lineTo(cLeft + safeBracketLen, cTop)
                // Top-right
                moveTo(cRight - safeBracketLen, cTop)
                lineTo(cRight, cTop)
                lineTo(cRight, cTop + safeBracketLen)
                // Bottom-left
                moveTo(cLeft, cBottom - safeBracketLen)
                lineTo(cLeft, cBottom)
                lineTo(cLeft + safeBracketLen, cBottom)
                // Bottom-right
                moveTo(cRight - safeBracketLen, cBottom)
                lineTo(cRight, cBottom)
                lineTo(cRight, cBottom - safeBracketLen)
            }

            // Subtle dark backing stroke + bright white rounded L-brackets for contrast on both white paper and dark manga ink
            drawPath(
                path = cornersPath,
                color = Color.Black.copy(alpha = 0.48f),
                style = Stroke(width = bracketOuterStrokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = cornersPath,
                color = Color.White,
                style = Stroke(width = bracketInnerStrokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            // Center edge pill indicators when box is large enough
            val midX = (cLeft + cRight) * 0.5f
            val midY = (cTop + cBottom) * 0.5f
            val edgeHalfH = minOf(edgeBarLenPx * 0.5f, cW * 0.18f)
            val edgeHalfV = minOf(edgeBarLenPx * 0.5f, cH * 0.18f)

            val edgesPath = Path().apply {
                if (cW > edgeBarLenPx * 3.2f) {
                    moveTo(midX - edgeHalfH, cTop)
                    lineTo(midX + edgeHalfH, cTop)
                    moveTo(midX - edgeHalfH, cBottom)
                    lineTo(midX + edgeHalfH, cBottom)
                }
                if (cH > edgeBarLenPx * 3.2f) {
                    moveTo(cLeft, midY - edgeHalfV)
                    lineTo(cLeft, midY + edgeHalfV)
                    moveTo(cRight, midY - edgeHalfV)
                    lineTo(cRight, midY + edgeHalfV)
                }
            }
            drawPath(
                path = edgesPath,
                color = Color.Black.copy(alpha = 0.40f),
                style = Stroke(width = bracketOuterStrokePx * 0.85f, cap = StrokeCap.Round)
            )
            drawPath(
                path = edgesPath,
                color = Color.White,
                style = Stroke(width = bracketInnerStrokePx * 0.9f, cap = StrokeCap.Round)
            )
        }
    }
}

private fun hitTestCropRect(
    point: Offset,
    rect: Rect,
    cornerHit: Float,
    edgeHit: Float
): CropDragMode {
    val tl = Offset(rect.left, rect.top)
    val tr = Offset(rect.right, rect.top)
    val bl = Offset(rect.left, rect.bottom)
    val br = Offset(rect.right, rect.bottom)

    val cornerDistances = listOf(
        CropDragMode.TOP_LEFT to hypot(point.x - tl.x, point.y - tl.y),
        CropDragMode.TOP_RIGHT to hypot(point.x - tr.x, point.y - tr.y),
        CropDragMode.BOTTOM_LEFT to hypot(point.x - bl.x, point.y - bl.y),
        CropDragMode.BOTTOM_RIGHT to hypot(point.x - br.x, point.y - br.y)
    )
    val nearestCorner = cornerDistances.minByOrNull { it.second }
    if (nearestCorner != null && nearestCorner.second <= cornerHit) {
        return nearestCorner.first
    }

    val withinY = point.y in (rect.top - edgeHit)..(rect.bottom + edgeHit)
    val withinX = point.x in (rect.left - edgeHit)..(rect.right + edgeHit)
    if (withinY && abs(point.x - rect.left) <= edgeHit) return CropDragMode.LEFT
    if (withinY && abs(point.x - rect.right) <= edgeHit) return CropDragMode.RIGHT
    if (withinX && abs(point.y - rect.top) <= edgeHit) return CropDragMode.TOP
    if (withinX && abs(point.y - rect.bottom) <= edgeHit) return CropDragMode.BOTTOM

    return if (rect.contains(point)) CropDragMode.MOVE_BOX else CropDragMode.TRANSFORM_IMAGE
}

private fun applyCropDrag(
    rect: Rect,
    delta: Offset,
    mode: CropDragMode,
    boundsW: Float,
    boundsH: Float,
    minSize: Float,
    margin: Float
): Rect {
    val minX = margin
    val minY = margin
    val maxX = (boundsW - margin).coerceAtLeast(minX + minSize)
    val maxY = (boundsH - margin).coerceAtLeast(minY + minSize)

    var l = rect.left
    var t = rect.top
    var r = rect.right
    var b = rect.bottom

    when (mode) {
        CropDragMode.MOVE_BOX -> {
            val w = (r - l).coerceAtMost(maxX - minX)
            val h = (b - t).coerceAtMost(maxY - minY)
            l = (l + delta.x).coerceIn(minX, maxX - w)
            t = (t + delta.y).coerceIn(minY, maxY - h)
            r = l + w
            b = t + h
        }
        CropDragMode.TOP_LEFT -> {
            l = (l + delta.x).coerceIn(minX, r - minSize)
            t = (t + delta.y).coerceIn(minY, b - minSize)
        }
        CropDragMode.TOP_RIGHT -> {
            r = (r + delta.x).coerceIn(l + minSize, maxX)
            t = (t + delta.y).coerceIn(minY, b - minSize)
        }
        CropDragMode.BOTTOM_LEFT -> {
            l = (l + delta.x).coerceIn(minX, r - minSize)
            b = (b + delta.y).coerceIn(t + minSize, maxY)
        }
        CropDragMode.BOTTOM_RIGHT -> {
            r = (r + delta.x).coerceIn(l + minSize, maxX)
            b = (b + delta.y).coerceIn(t + minSize, maxY)
        }
        CropDragMode.LEFT -> {
            l = (l + delta.x).coerceIn(minX, r - minSize)
        }
        CropDragMode.RIGHT -> {
            r = (r + delta.x).coerceIn(l + minSize, maxX)
        }
        CropDragMode.TOP -> {
            t = (t + delta.y).coerceIn(minY, b - minSize)
        }
        CropDragMode.BOTTOM -> {
            b = (b + delta.y).coerceIn(t + minSize, maxY)
        }
        CropDragMode.NONE, CropDragMode.TRANSFORM_IMAGE -> Unit
    }
    return Rect(l, t, r, b)
}
