package com.example.reader

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.compose.ui.geometry.Rect
import com.google.mlkit.common.sdkinternal.MlKitContext
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

object ImageTextScanner {

    suspend fun recognizeTextFromUri(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                ensureMlKitReady(context)
                val decoded = decodeUriBitmap(context, uri)
                if (decoded != null) {
                    try {
                        recognizeFromSafeBitmap(decoded)
                    } finally {
                        if (!decoded.isRecycled) decoded.recycle()
                    }
                } else {
                    val image = InputImage.fromFilePath(context, uri)
                    recognize(image)
                }
            }
        }

    suspend fun recognizeTextFromBitmap(
        context: Context,
        bitmap: Bitmap,
        normCrop: Rect? = null
    ): Result<String> =
        withContext(Dispatchers.Default) {
            runCatching {
                ensureMlKitReady(context)
                val workingBitmap = if (normCrop != null) {
                    cropBitmapNormalized(bitmap, normCrop)
                } else {
                    bitmap
                }
                try {
                    recognizeFromSafeBitmap(workingBitmap)
                } finally {
                    if (workingBitmap !== bitmap && !workingBitmap.isRecycled) {
                        workingBitmap.recycle()
                    }
                }
            }
        }

    private fun cropBitmapNormalized(source: Bitmap, norm: Rect): Bitmap {
        val srcW = source.width
        val srcH = source.height
        val minW = minOf(8, srcW).coerceAtLeast(1)
        val minH = minOf(8, srcH).coerceAtLeast(1)
        val left = kotlin.math.round(norm.left * srcW).toInt().coerceIn(0, (srcW - minW).coerceAtLeast(0))
        val top = kotlin.math.round(norm.top * srcH).toInt().coerceIn(0, (srcH - minH).coerceAtLeast(0))
        val right = kotlin.math.round(norm.right * srcW).toInt().coerceIn((left + minW).coerceAtMost(srcW), srcW)
        val bottom = kotlin.math.round(norm.bottom * srcH).toInt().coerceIn((top + minH).coerceAtMost(srcH), srcH)
        val width = (right - left).coerceAtLeast(1)
        val height = (bottom - top).coerceAtLeast(1)

        return Bitmap.createBitmap(source, left, top, width, height)
    }

    private fun ensureMlKitReady(context: Context) {
        runCatching {
            MlKitContext.initializeIfNeeded(context.applicationContext)
        }
    }

    private suspend fun recognizeFromSafeBitmap(source: Bitmap): String {
        require(!source.isRecycled && source.width > 0 && source.height > 0) {
            "Image is empty or no longer available"
        }
        val needsCopy = source.config == null ||
            source.config == Bitmap.Config.HARDWARE ||
            source.config != Bitmap.Config.ARGB_8888
        val working = if (needsCopy) {
            source.copy(Bitmap.Config.ARGB_8888, false)
                ?: throw IllegalStateException("Could not convert image for OCR")
        } else {
            source
        }
        return try {
            val image = InputImage.fromBitmap(working, 0)
            recognize(image)
        } finally {
            if (working !== source && !working.isRecycled) {
                working.recycle()
            }
        }
    }

    private fun decodeUriBitmap(context: Context, uri: Uri): Bitmap? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val maxDim = 2200
                val w = info.size.width
                val h = info.size.height
                if (w > maxDim || h > maxDim) {
                    val scale = maxDim.toFloat() / maxOf(w, h).toFloat()
                    decoder.setTargetSize(
                        (w * scale).toInt().coerceAtLeast(1),
                        (h * scale).toInt().coerceAtLeast(1)
                    )
                }
            }
        } else {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                android.graphics.BitmapFactory.decodeStream(
                    stream,
                    null,
                    android.graphics.BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
                )
            }
        }
    }.getOrNull()

    private suspend fun recognize(image: InputImage): String {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        return try {
            val result = suspendCancellableCoroutine<Text> { continuation ->
                recognizer.process(image)
                    .addOnSuccessListener { text ->
                        if (continuation.isActive) {
                            continuation.resume(text)
                        }
                    }
                    .addOnFailureListener { error ->
                        if (continuation.isActive) {
                            continuation.resumeWith(Result.failure(error))
                        }
                    }
            }
            formatRecognizedText(result)
        } finally {
            runCatching { recognizer.close() }
        }
    }

    internal fun formatRecognizedText(visionText: Text): String {
        val blocks = visionText.textBlocks
            .mapNotNull { block ->
                val lines = block.lines
                    .map { it.text.trim() }
                    .filter { it.isNotEmpty() }
                if (lines.isEmpty()) null else lines.joinToString("\n")
            }
        return if (blocks.isNotEmpty()) {
            blocks.joinToString("\n\n")
        } else {
            visionText.text.trim()
        }
    }
}
