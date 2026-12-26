package com.example.ui.appearance

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.ui.theme.MatteBlackInk
import com.example.ui.theme.MatteIvory
import com.example.ui.theme.MatteObsidian
import com.example.ui.theme.MattePaper
import com.example.ui.theme.NewsreaderFontFamily
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch

private class MeasuredPath(val path: Path) {
    val measure = PathMeasure().apply { setPath(path, false) }
    val length: Float = measure.length
}

private class CachedSproutPaths(val width: Float, val height: Float) {
    val strokeStyle = Stroke(
        width = (width * 0.044f).coerceAtLeast(2.2f),
        cap = StrokeCap.Round,
        join = StrokeJoin.Round
    )
    val leftStem = MeasuredPath(Path().apply {
        moveTo(width * 0.50f, height * 0.88f)
        cubicTo(width * 0.50f, height * 0.68f, width * 0.48f, height * 0.58f, width * 0.41f, height * 0.49f)
    })
    val rightStem = MeasuredPath(Path().apply {
        moveTo(width * 0.50f, height * 0.88f)
        cubicTo(width * 0.50f, height * 0.68f, width * 0.52f, height * 0.58f, width * 0.59f, height * 0.49f)
    })
    val leftLeaf = MeasuredPath(Path().apply {
        moveTo(width * 0.41f, height * 0.49f)
        cubicTo(width * 0.21f, height * 0.49f, width * 0.11f, height * 0.34f, width * 0.14f, height * 0.16f)
        cubicTo(width * 0.33f, height * 0.14f, width * 0.45f, height * 0.28f, width * 0.41f, height * 0.49f)
    })
    val rightLeaf = MeasuredPath(Path().apply {
        moveTo(width * 0.59f, height * 0.49f)
        cubicTo(width * 0.79f, height * 0.49f, width * 0.89f, height * 0.34f, width * 0.86f, height * 0.16f)
        cubicTo(width * 0.67f, height * 0.14f, width * 0.55f, height * 0.28f, width * 0.59f, height * 0.49f)
    })
    val leftVein = MeasuredPath(Path().apply {
        moveTo(width * 0.40f, height * 0.48f)
        lineTo(width * 0.27f, height * 0.32f)
    })
    val rightVein = MeasuredPath(Path().apply {
        moveTo(width * 0.60f, height * 0.48f)
        lineTo(width * 0.73f, height * 0.32f)
    })
    val segment = Path()
}

/**
 * Minimalist editorial launch animation matching the adaptive icon and system splash
 * palette exactly (#F5F3EE light / #121212 dark) with zero offscreen layer allocation.
 */
@Composable
fun LaunchAnimationOverlay(
    visible: Boolean,
    isDarkMode: Boolean,
    onFinished: () -> Unit
) {
    if (!visible) return

    // Match adaptive icon / Android 12+ splash colors pixel-for-pixel
    val paperBg = if (isDarkMode) MatteObsidian else MattePaper
    val inkColor = if (isDarkMode) MatteIvory else MatteBlackInk
    val easeSmooth = remember { CubicBezierEasing(0.18f, 0.9f, 0.24f, 1f) }
    val leafColor = remember(inkColor, isDarkMode) {
        inkColor.copy(alpha = if (isDarkMode) 0.94f else 0.92f)
    }
    val pathCacheHolder = remember { arrayOfNulls<CachedSproutPaths>(1) }

    val drawProgress = remember { Animatable(0f) }
    val veinProgress = remember { Animatable(0f) }
    val titleAlpha = remember { Animatable(0f) }
    val exitProgress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        drawProgress.snapTo(0f)
        veinProgress.snapTo(0f)
        titleAlpha.snapTo(0f)
        exitProgress.snapTo(0f)

        // Wait for initial composition and fonts to settle so frame 0 starts cleanly
        repeat(2) { withFrameNanos { } }

        coroutineScope {
            val leavesJob = launch {
                drawProgress.animateTo(1f, tween(durationMillis = 460, easing = easeSmooth))
            }
            val veinsJob = launch {
                delay(120)
                veinProgress.animateTo(1f, tween(durationMillis = 280, easing = easeSmooth))
            }
            val titleJob = launch {
                delay(100)
                titleAlpha.animateTo(1f, tween(durationMillis = 320, easing = easeSmooth))
            }
            joinAll(leavesJob, veinsJob, titleJob)
        }

        delay(120)
        exitProgress.animateTo(1f, tween(durationMillis = 240, easing = easeSmooth))
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(50f)
            .drawBehind {
                val bgAlpha = (1f - exitProgress.value).coerceIn(0f, 1f)
                if (bgAlpha > 0.001f) {
                    drawRect(color = paperBg, alpha = bgAlpha)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.graphicsLayer {
                val exitScale = 1f + exitProgress.value * 0.03f
                scaleX = exitScale
                scaleY = exitScale
            }
        ) {
            Canvas(
                modifier = Modifier
                    .size(72.dp)
                    .graphicsLayer {
                        alpha = (1f - exitProgress.value).coerceIn(0f, 1f)
                        translationY = (1f - drawProgress.value) * 10f
                    }
            ) {
                val cache = getOrCreatePaths(pathCacheHolder, size)
                drawFoliumSprout(
                    paths = cache,
                    color = leafColor,
                    outlineFraction = drawProgress.value,
                    veinFraction = veinProgress.value
                )
            }

            Text(
                text = "Folium",
                fontFamily = NewsreaderFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 34.sp,
                letterSpacing = 1.6.sp,
                color = inkColor,
                modifier = Modifier.graphicsLayer {
                    alpha = (titleAlpha.value * (1f - exitProgress.value)).coerceIn(0f, 1f)
                    translationY = (1f - titleAlpha.value) * 8f
                }
            )
        }
    }
}

private fun getOrCreatePaths(holder: Array<CachedSproutPaths?>, size: Size): CachedSproutPaths {
    val existing = holder[0]
    if (existing != null && existing.width == size.width && existing.height == size.height) {
        return existing
    }
    return CachedSproutPaths(size.width, size.height).also { holder[0] = it }
}

private fun DrawScope.drawFoliumSprout(
    paths: CachedSproutPaths,
    color: Color,
    outlineFraction: Float,
    veinFraction: Float
) {
    val strokeStyle = paths.strokeStyle
    val segment = paths.segment

    fun drawPartial(measured: MeasuredPath, fraction: Float) {
        if (fraction <= 0f) return
        if (fraction >= 0.999f) {
            drawPath(path = measured.path, color = color, style = strokeStyle)
            return
        }
        segment.reset()
        measured.measure.getSegment(0f, measured.length * fraction, segment, true)
        drawPath(path = segment, color = color, style = strokeStyle)
    }

    val stemFrac = (outlineFraction / 0.45f).coerceIn(0f, 1f)
    val leafFrac = ((outlineFraction - 0.22f) / 0.78f).coerceIn(0f, 1f)

    drawPartial(paths.leftStem, stemFrac)
    drawPartial(paths.rightStem, stemFrac)
    drawPartial(paths.leftLeaf, leafFrac)
    drawPartial(paths.rightLeaf, leafFrac)
    drawPartial(paths.leftVein, veinFraction)
    drawPartial(paths.rightVein, veinFraction)
}
