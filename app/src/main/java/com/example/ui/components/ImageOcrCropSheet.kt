package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.ui.i18n.LocalFolioStrings
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageOcrCropSheet(
    isScanning: Boolean,
    onCropAndScan: (Rect) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalFolioStrings.current

    // Normalized coordinates over the reader page (0f to 1f)
    // Initial box centered over manga speech bubble area
    var normLeft by remember { mutableFloatStateOf(0.12f) }
    var normTop by remember { mutableFloatStateOf(0.28f) }
    var normRight by remember { mutableFloatStateOf(0.88f) }
    var normBottom by remember { mutableFloatStateOf(0.62f) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = s.ocrCropSheetTitle,
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = s.ocrCropSheetSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Clean interactive touch viewfinder box (representing the page dimensions)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
            ) {
                val boxWidth = constraints.maxWidth.toFloat()
                val boxHeight = constraints.maxHeight.toFloat()

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                val dNormX = dragAmount.x / boxWidth
                                val dNormY = dragAmount.y / boxHeight

                                val currentW = normRight - normLeft
                                val currentH = normBottom - normTop

                                normLeft = (normLeft + dNormX).coerceIn(0f, 1f - currentW)
                                normTop = (normTop + dNormY).coerceIn(0f, 1f - currentH)
                                normRight = normLeft + currentW
                                normBottom = normTop + currentH
                            }
                        }
                ) {
                    val cLeft = normLeft * boxWidth
                    val cTop = normTop * boxHeight
                    val cRight = normRight * boxWidth
                    val cBottom = normBottom * boxHeight

                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // Semi-translucent dark mask over outside areas
                        drawRect(color = Color.Black.copy(alpha = 0.45f))

                        // Clear cutout for selection box
                        drawRect(
                            color = Color.Transparent,
                            topLeft = Offset(cLeft, cTop),
                            size = Size(cRight - cLeft, cBottom - cTop),
                            blendMode = androidx.compose.ui.graphics.BlendMode.Clear
                        )

                        // Solid white border for selection box
                        drawRect(
                            color = Color.White,
                            topLeft = Offset(cLeft, cTop),
                            size = Size(cRight - cLeft, cBottom - cTop),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f)
                        )
                    }

                    // Bottom-right corner resize handle
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .offset {
                                IntOffset(
                                    (cRight - 20.dp.toPx()).roundToInt(),
                                    (cBottom - 20.dp.toPx()).roundToInt()
                                )
                            }
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .pointerInput(boxWidth, boxHeight) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    val dNormX = dragAmount.x / boxWidth
                                    val dNormY = dragAmount.y / boxHeight
                                    normRight = (normRight + dNormX).coerceIn(normLeft + 0.15f, 1.0f)
                                    normBottom = (normBottom + dNormY).coerceIn(normTop + 0.15f, 1.0f)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(14.dp)
                        ) {}
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(MaterialTheme.shapes.small)
                        .clickable(onClick = onDismiss)
                        .testTag("ocr_crop_cancel_button"),
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = s.close,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                Button(
                    onClick = {
                        val rect = Rect(normLeft, normTop, normRight, normBottom)
                        onCropAndScan(rect)
                    },
                    enabled = !isScanning,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ocr_crop_confirm_button"),
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    if (isScanning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text(
                            text = s.ocrCropConfirmButton,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
