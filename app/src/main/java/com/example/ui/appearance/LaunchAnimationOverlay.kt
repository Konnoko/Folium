package com.example.ui.appearance

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import com.example.ui.theme.NewsreaderFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Minimalist editorial launch animation showing only the two delicate Folium leaves
 * and serif wordmark over matte paper — no outer box or badge border.
 */
@Composable
fun LaunchAnimationOverlay(
    visible: Boolean,
    isDarkMode: Boolean,
    onFinished: () -> Unit
) {
    if (!visible) return

    val paperBg = MaterialTheme.colorScheme.background
    val inkColor = MaterialTheme.colorScheme.onBackground
    val easeOut = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }

    val drawProgress = remember { Animatable(0f) }
    val veinProgress = remember { Animatable(0f) }
    val titleAlpha = remember { Animatable(0f) }
    val exitAlpha = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        drawProgress.snapTo(0f)
        veinProgress.snapTo(0f)
        titleAlpha.snapTo(0f)
        exitAlpha.snapTo(1f)

        launch {
            drawProgress.animateTo(1f, tween(durationMillis = 540, easing = easeOut))
        }
        launch {
            delay(200)
            veinProgress.animateTo(1f, tween(durationMillis = 360, easing = easeOut))
        }
        launch {
            delay(180)
            titleAlpha.animateTo(1f, tween(durationMillis = 420, easing = easeOut))
        }
        delay(860)
        exitAlpha.animateTo(0f, tween(durationMillis = 280, easing = easeOut))
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(50f)
            .graphicsLayer { alpha = exitAlpha.value }
            .background(paperBg),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .size(72.dp)
                    .graphicsLayer {
                        val lift = (1f - drawProgress.value) * 14f
                        translationY = lift
                    }
            ) {
                drawFoliumSprout(
                    color = inkColor.copy(alpha = if (isDarkMode) 0.94f else 0.92f),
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
                modifier = Modifier
                    .alpha(titleAlpha.value)
                    .graphicsLayer {
                        translationY = (1f - titleAlpha.value) * 10f
                    }
            )
        }
    }
}

private fun DrawScope.drawFoliumSprout(
    color: Color,
    outlineFraction: Float,
    veinFraction: Float
) {
    val w = size.width
    val h = size.height
    val strokeW = (w * 0.044f).coerceAtLeast(2.2f)
    val strokeStyle = Stroke(
        width = strokeW,
        cap = StrokeCap.Round,
        join = StrokeJoin.Round
    )

    // Left stem rising gently from center base to left leaf base
    val leftStem = Path().apply {
        moveTo(w * 0.50f, h * 0.88f)
        cubicTo(
            w * 0.50f, h * 0.68f,
            w * 0.48f, h * 0.58f,
            w * 0.41f, h * 0.49f
        )
    }

    // Right stem branching symmetrically to right leaf base
    val rightStem = Path().apply {
        moveTo(w * 0.50f, h * 0.88f)
        cubicTo(
            w * 0.50f, h * 0.68f,
            w * 0.52f, h * 0.58f,
            w * 0.59f, h * 0.49f
        )
    }

    // Left leaf outline
    val leftLeaf = Path().apply {
        moveTo(w * 0.41f, h * 0.49f)
        cubicTo(
            w * 0.21f, h * 0.49f,
            w * 0.11f, h * 0.34f,
            w * 0.14f, h * 0.16f
        )
        cubicTo(
            w * 0.33f, h * 0.14f,
            w * 0.45f, h * 0.28f,
            w * 0.41f, h * 0.49f
        )
    }

    // Right leaf outline
    val rightLeaf = Path().apply {
        moveTo(w * 0.59f, h * 0.49f)
        cubicTo(
            w * 0.79f, h * 0.49f,
            w * 0.89f, h * 0.34f,
            w * 0.86f, h * 0.16f
        )
        cubicTo(
            w * 0.67f, h * 0.14f,
            w * 0.55f, h * 0.28f,
            w * 0.59f, h * 0.49f
        )
    }

    // Subtle center veins
    val leftVein = Path().apply {
        moveTo(w * 0.40f, h * 0.48f)
        lineTo(w * 0.27f, h * 0.32f)
    }
    val rightVein = Path().apply {
        moveTo(w * 0.60f, h * 0.48f)
        lineTo(w * 0.73f, h * 0.32f)
    }

    val measure = PathMeasure()
    val segment = Path()

    fun drawPartial(path: Path, fraction: Float) {
        if (fraction <= 0f) return
        if (fraction >= 0.999f) {
            drawPath(path = path, color = color, style = strokeStyle)
            return
        }
        measure.setPath(path, false)
        segment.reset()
        measure.getSegment(0f, measure.length * fraction, segment, true)
        drawPath(path = segment, color = color, style = strokeStyle)
    }

    val stemFrac = (outlineFraction / 0.45f).coerceIn(0f, 1f)
    val leafFrac = ((outlineFraction - 0.22f) / 0.78f).coerceIn(0f, 1f)

    drawPartial(leftStem, stemFrac)
    drawPartial(rightStem, stemFrac)
    drawPartial(leftLeaf, leafFrac)
    drawPartial(rightLeaf, leafFrac)
    drawPartial(leftVein, veinFraction)
    drawPartial(rightVein, veinFraction)
}
