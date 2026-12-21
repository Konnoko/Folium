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
                        recognizeWithMultiPass(decoded)
                    } finally {
                        if (!decoded.isRecycled) decoded.recycle()
                    }
                } else {
                    val image = InputImage.fromFilePath(context, uri)
                    recognizeSingle(image)
                }
            }
        }

    suspend fun recognizeTextFromBitmap(
        context: Context,
        bitmap: Bitmap,
        normCrop: Rect? = null,
        useMultiPassMangaMode: Boolean = true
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
                    if (useMultiPassMangaMode) {
                        recognizeWithMultiPass(workingBitmap)
                    } else {
                        recognizeSafeSingle(workingBitmap)
                    }
                } finally {
                    if (workingBitmap !== bitmap && !workingBitmap.isRecycled) {
                        workingBitmap.recycle()
                    }
                }
            }
        }

    /**
     * Runs ML Kit across preprocessed variants (upscaled color, stretched grayscale,
     * adaptive binary for colored/outlined manga panels, and inverted contrast) using
     * a single TextRecognizer instance, selecting the highest-scoring clean result.
     */
    private suspend fun recognizeWithMultiPass(source: Bitmap): String {
        require(!source.isRecycled && source.width > 0 && source.height > 0) {
            "Image is empty or no longer available"
        }
        val variants = OcrPreprocessor.buildVariants(source)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            var bestText = ""
            var bestScore = Float.NEGATIVE_INFINITY

            for (variant in variants) {
                val visionText = runCatching {
                    processWithRecognizer(recognizer, InputImage.fromBitmap(variant.bitmap, 0))
                }.getOrNull() ?: continue

                val candidate = toCandidate(visionText, variant.passWeight)
                val score = OcrTextPostProcessor.scoreCandidate(candidate)
                val formatted = formatRecognizedText(visionText)
                if (formatted.isNotBlank() && score > bestScore) {
                    bestScore = score
                    bestText = formatted
                }
            }
            return bestText
        } finally {
            runCatching { recognizer.close() }
            for (variant in variants) {
                if (!variant.bitmap.isRecycled) {
                    variant.bitmap.recycle()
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

    private suspend fun recognizeSafeSingle(source: Bitmap): String {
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
            recognizeSingle(InputImage.fromBitmap(working, 0))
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
                val maxDim = 2400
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

    private suspend fun recognizeSingle(image: InputImage): String {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        return try {
            val result = processWithRecognizer(recognizer, image)
            formatRecognizedText(result)
        } finally {
            runCatching { recognizer.close() }
        }
    }

    private suspend fun processWithRecognizer(
        recognizer: com.google.mlkit.vision.text.TextRecognizer,
        image: InputImage
    ): Text = suspendCancellableCoroutine { continuation ->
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

    private fun toCandidate(visionText: Text, passWeight: Float): OcrTextPostProcessor.RecognizedCandidate {
        val blocks = visionText.textBlocks.map { block ->
            block.lines.map { line ->
                OcrTextPostProcessor.RecognizedLine(
                    text = line.text,
                    confidence = runCatching { line.confidence }.getOrNull()
                )
            }
        }
        return OcrTextPostProcessor.RecognizedCandidate(
            blocks = blocks,
            rawText = visionText.text,
            passWeight = passWeight
        )
    }

    internal fun formatRecognizedText(visionText: Text): String {
        val blocks = visionText.textBlocks.map { block ->
            block.lines.map { it.text }
        }
        return OcrTextPostProcessor.formatAndClean(blocks, visionText.text)
    }
}
