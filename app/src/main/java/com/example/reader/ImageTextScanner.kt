package com.example.reader

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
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
                val image = InputImage.fromFilePath(context, uri)
                recognize(image)
            }
        }

    suspend fun recognizeTextFromBitmap(bitmap: Bitmap): Result<String> =
        withContext(Dispatchers.Default) {
            runCatching {
                val image = InputImage.fromBitmap(bitmap, 0)
                recognize(image)
            }
        }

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
