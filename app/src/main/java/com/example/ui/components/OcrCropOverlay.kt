package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
fun OcrCropOverlay(
    onConfirmCrop: (Rect) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Initial normalized crop box coordinates over the current reader view
    var normLeft by remember { mutableFloatStateOf(0.12f) }
    var normTop by remember { mutableFloatStateOf(0.28f) }
    var normRight by remember { mutableFloatStateOf(0.88f) }
    var normBottom by remember { mutableFloatStateOf(0.62f) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                // Tapping outside or anywhere when not dragging could have actions, but let's let gestures drive the box
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val dNormX = dragAmount.x / size.width.toFloat()
                        val dNormY = dragAmount.y / size.height.toFloat()

                        val currentW = normRight - normLeft
                        val currentH = normBottom - normTop

                        normLeft = (normLeft + dNormX).coerceIn(0f, 1f - currentW)
                        normTop = (normTop + dNormY).coerceIn(0f, 1f - currentH)
                        normRight = normLeft + currentW
                        normBottom = normTop + currentH
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val boxW = size.width
                val boxH = size.height

                val cLeft = normLeft * boxW
                val cTop = normTop * boxH
                val cRight = normRight * boxW
                val cBottom = normBottom * boxH

                // Dark translucent overlay outside selection box
                drawRect(color = Color.Black.copy(alpha = 0.50f))

                // Clear cutout window over selected image area
                drawRect(
                    color = Color.Transparent,
                    topLeft = Offset(cLeft, cTop),
                    size = Size(cRight - cLeft, cBottom - cTop),
                    blendMode = androidx.compose.ui.graphics.BlendMode.Clear
                )

                // Crisp border around selection box
                drawRect(
                    color = Color.White,
                    topLeft = Offset(cLeft, cTop),
                    size = Size(cRight - cLeft, cBottom - cTop),
                    style = Stroke(width = 3.5f)
                )
            }
        }
    }
}
