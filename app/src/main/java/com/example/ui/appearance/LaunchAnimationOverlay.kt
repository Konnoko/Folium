package com.example.ui.appearance

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.ui.theme.MatteBlackInk
import com.example.ui.theme.MatteIvory
import com.example.ui.theme.MatteObsidian
import com.example.ui.theme.MattePaper
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch

/**
 * Exact Set 53 smooth monoline leaf paths shared 1:1 with `ic_splash_icon_light.xml`,
 * `ic_splash_icon_dark.xml`, `ic_folium_mark.xml`, and launcher icons.
 */
private class CachedSet53FillPaths(val width: Float, val height: Float) {
    private fun px(nx: Float): Float = nx * width
    private fun py(ny: Float): Float = ny * height

    val strokeWidth: Float = width * 0.062f
    val center: Offset = Offset(width * 0.5f, height * 0.5f)
    val layerRect: Rect = Rect(0f, 0f, width, height)

    val stemPath: Path = Path().apply {
        moveTo(px(0.205f), py(0.875f))
        cubicTo(
            px(0.242f), py(0.680f),
            px(0.410f), py(0.488f),
            px(0.608f), py(0.355f)
        )
    }

    val bladePath: Path = Path().apply {
        moveTo(px(0.268f), py(0.700f))
        cubicTo(
            px(0.240f), py(0.440f),
            px(0.390f), py(0.145f),
            px(0.718f), py(0.132f)
        )
        cubicTo(
            px(0.772f), py(0.130f),
            px(0.794f), py(0.152f),
            px(0.798f), py(0.206f)
        )
        cubicTo(
            px(0.812f), py(0.382f),
            px(0.776f), py(0.548f),
            px(0.674f), py(0.662f)
        )
        cubicTo(
            px(0.582f), py(0.764f),
            px(0.468f), py(0.760f),
            px(0.392f), py(0.720f)
        )
    }

    val stemMeasure: PathMeasure = PathMeasure().apply { setPath(stemPath, false) }
    val bladeMeasure: PathMeasure = PathMeasure().apply { setPath(bladePath, false) }

    val segmentStemPath: Path = Path()
    val segmentBladePath: Path = Path()

    val guidePaint: Paint = Paint()
    val solidPaint: Paint = Paint()
    val stroke: Stroke = Stroke(
        width = strokeWidth,
        cap = StrokeCap.Round,
        join = StrokeJoin.Round
    )
}

/**
 * Pure Set 53 vector launch animation (zero blur on the icon, zero pixelation, no app title text):
 * 1. Matches the 132dp centered translucent (28% alpha) splash leaf 1:1 on frame 0.
 * 2. Smoothly synchronizes background & ink colors with the user's AppTheme (Light / Dark / Auto).
 * 3. Fills the translucent leaf progressively with solid 100% ink: Step 1 curved stem -> Step 2 outer blade.
 * 4. Fades cleanly without blurring the crisp leaf while revealing the library smoothly underneath.
 */
@Composable
fun LaunchAnimationOverlay(
    visible: Boolean,
    isReady: Boolean,
    isDarkMode: Boolean,
    onExitProgress: (Float) -> Unit,
    onFinished: () -> Unit
) {
    if (!visible) return

    val targetBg = if (isDarkMode) MatteObsidian else MattePaper
    val targetInk = if (isDarkMode) MatteIvory else MatteBlackInk
    val paperBg by animateColorAsState(
        targetValue = targetBg,
        animationSpec = tween(durationMillis = 180),
        label = "launch_bg"
    )
    val inkColor by animateColorAsState(
        targetValue = targetInk,
        animationSpec = tween(durationMillis = 180),
        label = "launch_ink"
    )

    val easeInk = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }
    val easeExit = remember { CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f) }
    val pathCacheHolder = remember { arrayOfNulls<CachedSet53FillPaths>(1) }

    val stemFill = remember { Animatable(0f) }
    val bladeFill = remember { Animatable(0f) }
    val leafScale = remember { Animatable(1.0f) }
    val exitProgress = remember { Animatable(0f) }

    LaunchedEffect(isReady) {
        if (!isReady) return@LaunchedEffect

        onExitProgress(0f)
        stemFill.snapTo(0f)
        bladeFill.snapTo(0f)
        leafScale.snapTo(1.0f)
        exitProgress.snapTo(0f)

        // Allow themed backdrop to settle before filling starts
        repeat(2) { withFrameNanos { } }

        // Step 1 & Step 2: fill the translucent Set 53 leaf with crisp 100% ink (stem -> outer contour)
        coroutineScope {
            val stemJob = launch {
                stemFill.animateTo(1f, tween(durationMillis = 360, easing = easeInk))
            }
            val bladeJob = launch {
                delay(180)
                bladeFill.animateTo(1f, tween(durationMillis = 620, easing = easeInk))
            }
            val settleJob = launch {
                delay(180)
                leafScale.animateTo(1.022f, tween(durationMillis = 340, easing = easeInk))
                leafScale.animateTo(1.0f, tween(durationMillis = 280, easing = easeInk))
            }
            joinAll(stemJob, bladeJob, settleJob)
        }

        // Calm editorial hold with the filled Set 53 leaf razor-sharp
        delay(280)

        // Smooth exit fade (leaf stays sharp; library dissolves gently into focus underneath)
        exitProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 500, easing = easeExit)
        ) {
            onExitProgress(value)
        }
        onExitProgress(1f)
        onFinished()
    }

    val exitFrac = exitProgress.value.coerceIn(0f, 1f)
    val contentAlpha = (1f - exitFrac).coerceIn(0f, 1f)
    val currentScale = leafScale.value * (1f + 0.045f * exitFrac)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(50f)
            .drawBehind {
                val bgAlpha = (1f - exitFrac * exitFrac * 0.25f - exitFrac * 0.75f).coerceIn(0f, 1f)
                if (bgAlpha > 0.001f) {
                    drawRect(color = paperBg, alpha = bgAlpha)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // 132dp pure Skia vector Canvas locked 1:1 with ic_splash_icon_* (zero blur, zero offscreen stretch)
        Canvas(modifier = Modifier.size(132.dp)) {
            val cache = getOrCreatePaths(pathCacheHolder, size)
            drawSet53FillLeaf(
                paths = cache,
                color = inkColor,
                scale = currentScale,
                globalAlpha = contentAlpha,
                stemFraction = if (isReady) stemFill.value else 0f,
                bladeFraction = if (isReady) bladeFill.value else 0f
            )
        }
    }
}

private fun getOrCreatePaths(holder: Array<CachedSet53FillPaths?>, size: Size): CachedSet53FillPaths {
    val existing = holder[0]
    if (existing != null && existing.width == size.width && existing.height == size.height) {
        return existing
    }
    return CachedSet53FillPaths(size.width, size.height).also { holder[0] = it }
}

private fun DrawScope.drawSet53FillLeaf(
    paths: CachedSet53FillPaths,
    color: Color,
    scale: Float,
    globalAlpha: Float,
    stemFraction: Float,
    bladeFraction: Float
) {
    if (globalAlpha <= 0.001f) return
    val stemFrac = stemFraction.coerceIn(0f, 1f)
    val bladeFrac = bladeFraction.coerceIn(0f, 1f)

    withTransform({
        if (scale != 1f) {
            scale(scaleX = scale, scaleY = scale, pivot = paths.center)
        }
    }) {
        // 1. Uniform 28% translucent leaf base (eliminates double-alpha dot at junction and matches splash 1:1)
        if (stemFrac < 0.999f || bladeFrac < 0.999f) {
            paths.guidePaint.alpha = 0.28f * globalAlpha
            drawIntoCanvas { canvas ->
                canvas.saveLayer(paths.layerRect, paths.guidePaint)
                drawPath(path = paths.stemPath, color = color, style = paths.stroke)
                drawPath(path = paths.bladePath, color = color, style = paths.stroke)
                canvas.restore()
            }
        }

        // 2. Solid 100% ink filling Step 1 (stem) -> Step 2 (outer leaf contour)
        if (globalAlpha < 0.999f && stemFrac >= 0.999f && bladeFrac >= 0.999f) {
            paths.solidPaint.alpha = globalAlpha
            drawIntoCanvas { canvas ->
                canvas.saveLayer(paths.layerRect, paths.solidPaint)
                drawPath(path = paths.stemPath, color = color, style = paths.stroke)
                drawPath(path = paths.bladePath, color = color, style = paths.stroke)
                canvas.restore()
            }
        } else {
            if (stemFrac > 0.005f) {
                paths.segmentStemPath.reset()
                paths.stemMeasure.getSegment(
                    startDistance = 0f,
                    stopDistance = paths.stemMeasure.length * stemFrac,
                    destination = paths.segmentStemPath,
                    startWithMoveTo = true
                )
                drawPath(
                    path = paths.segmentStemPath,
                    color = color,
                    alpha = globalAlpha,
                    style = paths.stroke
                )
            }

            if (bladeFrac > 0.005f) {
                paths.segmentBladePath.reset()
                paths.bladeMeasure.getSegment(
                    startDistance = 0f,
                    stopDistance = paths.bladeMeasure.length * bladeFrac,
                    destination = paths.segmentBladePath,
                    startWithMoveTo = true
                )
                drawPath(
                    path = paths.segmentBladePath,
                    color = color,
                    alpha = globalAlpha,
                    style = paths.stroke
                )
            }
        }
    }
}
