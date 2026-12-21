package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.ui.i18n.LocalFolioStrings
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageOcrCropSheet(
    pageBitmap: Bitmap,
    isScanning: Boolean,
    onCropAndScan: (Rect) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalFolioStrings.current
    val bitmapWidth = pageBitmap.width.toFloat()
    val bitmapHeight = pageBitmap.height.toFloat()

    // Initial crop rect covering center 70% width and 35% height of the page
    var normLeft by remember { mutableFloatStateOf(0.15f) }
    var normTop by remember { mutableFloatStateOf(0.32f) }
    var normRight by remember { mutableFloatStateOf(0.85f) }
    var normBottom by remember { mutableFloatStateOf(0.68f) }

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

            // Interactive crop viewfinder over page bitmap
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(Color.Black)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
            ) {
                val boxWidth = constraints.maxWidth.toFloat()
                val boxHeight = constraints.maxHeight.toFloat()

                // Render page bitmap scaled to fit
                val imageAspect = bitmapWidth / bitmapHeight
                val boxAspect = boxWidth / boxHeight
                var renderW = boxWidth
                var renderH = boxHeight
                var renderX = 0f
                var renderY = 0f

                if (imageAspect > boxAspect) {
                    renderH = boxWidth / imageAspect
                    renderY = (boxHeight - renderH) / 2f
                } else {
                    renderW = boxHeight * imageAspect
                    renderX = (boxWidth - renderW) / 2f
                }

                Box(
                    modifier = Modifier
                        .size(renderW.dp, renderH.dp)
                        .offset { IntOffset(renderX.roundToInt(), renderY.roundToInt()) }
                ) {
                    Image(
                        bitmap = pageBitmap.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Crop overlay canvas & drag handles
                    val cropPxLeft = renderX + normLeft * renderW
                    val cropPxTop = renderY + normTop * renderH
                    val cropPxRight = renderX + normRight * renderW
                    val cropPxBottom = renderY + normBottom * renderH

                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cLeft = cropPxLeft - renderX
                        val cTop = cropPxTop - renderY
                        val cRight = cropPxRight - renderX
                        val cBottom = cropPxBottom - renderY

                        // Dark translucent background outside selection box
                        drawRect(color = Color.Black.copy(alpha = 0.55f))

                        // Clear cutout for selection box
                        drawRect(
                            color = Color.Transparent,
                            topLeft = Offset(cLeft, cTop),
                            size = Size(cRight - cLeft, cBottom - cTop),
                            blendMode = androidx.compose.ui.graphics.BlendMode.Clear
                        )

                        // Primary selection border
                        drawRect(
                            color = Color.White,
                            topLeft = Offset(cLeft, cTop),
                            size = Size(cRight - cLeft, cBottom - cTop),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.5f)
                        )
                    }

                    // Draggable container gesture handler covering entire box
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(renderW, renderH) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    val dNormX = dragAmount.x / renderW
                                    val dNormY = dragAmount.y / renderH

                                    val currentW = normRight - normLeft
                                    val currentH = normBottom - normTop

                                    val newLeft = (normLeft + dNormX).coerceIn(0f, 1f - currentW)
                                    val newTop = (normTop + dNormY).coerceIn(0f, 1f - currentH)
                                    val newRight = newLeft + currentW
                                    val newBottom = newTop + currentH

                                    normLeft = newLeft
                                    normTop = newTop
                                    normRight = newRight
                                    normBottom = newBottom
                                }
                            }
                    ) {
                        // Corner resize handles
                        // Bottom-Right Handle
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .align(Alignment.TopStart)
                                .offset {
                                    IntOffset(
                                        (renderX + normRight * renderW - 18.dp.toPx()).roundToInt(),
                                        (renderY + normBottom * renderH - 18.dp.toPx()).roundToInt()
                                    )
                                }
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .pointerInput(renderW, renderH) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        val dNormX = dragAmount.x / renderW
                                        val dNormY = dragAmount.y / renderH
                                        normRight = (normRight + dNormX).coerceIn(normLeft + 0.1f, 1.0f)
                                        normBottom = (normBottom + dNormY).coerceIn(normTop + 0.1f, 1.0f)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(12.dp)
                            ) {}
                        }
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
                        val pixelRect = Rect(
                            left = (normLeft * bitmapWidth).coerceIn(0f, bitmapWidth - 10f),
                            top = (normTop * bitmapHeight).coerceIn(0f, bitmapHeight - 10f),
                            right = (normRight * bitmapWidth).coerceIn(10f, bitmapWidth),
                            bottom = (normBottom * bitmapHeight).coerceIn(10f, bitmapHeight)
                        )
                        onCropAndScan(pixelRect)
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
