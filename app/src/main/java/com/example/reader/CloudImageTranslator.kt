package com.example.reader

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.util.Base64
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.roundToInt

private const val TAG = "CloudImageTranslator"
private const val PRIMARY_MODEL_NAME = "gemini-3.5-flash-lite"
private const val FALLBACK_MODEL_NAME = "gemini-4-hydrogen"
private const val PRIMARY_TIMEOUT_MS = 20_000L
private const val FALLBACK_TIMEOUT_MS = 25_000L
private const val MAX_IMAGE_DIM_PX = 1024
private const val JPEG_QUALITY = 85
internal const val NO_TEXT_SENTINEL = "[NO_TEXT]"
private val JSON_MEDIA_TYPE = "application/json; charset=UTF-8".toMediaType()

private const val MINIMAL_SYSTEM_PROMPT =
    "You translate text from manga, comic, and book page images. " +
        "Output ONLY the translated text in the requested target language. " +
        "NEVER echo or output untranslated source-language text unless the source text is already in the requested target language. " +
        "Ignore artwork and screentones, and use accurate natural punctuation (?, !, ...). " +
        "If there is no readable text, output exactly $NO_TEXT_SENTINEL."

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

enum class CloudTranslationStage {
    CROPPING,
    SENDING,
    TRANSLATING
}

data class CloudImageTranslation(
    val translatedText: String,
    val targetLanguageCode: String
)

sealed interface CloudTranslationResult {
    data class Success(val translation: CloudImageTranslation) : CloudTranslationResult
    data object NoTextDetected : CloudTranslationResult
    data class Error(val message: String) : CloudTranslationResult
}

private class CustomKeyHttpException(
    val statusCode: Int,
    override val message: String
) : Exception(message)

/**
 * Fast streaming translator for cropped manga/PDF regions inside Folium.
 * - Compresses crops to JPEG (<=1024px, quality 85) before upload.
 * - Uses a minimal direct prompt and streams tokens immediately to the UI.
 * - Reuses a singleton OkHttpClient (connection pool + keep-alive) for BYOK SSE streaming
 *   and lazy Firebase.ai model instances for default App Check mode.
 */
object CloudImageTranslator {

    private val sharedHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(ConnectionPool(5, 5, TimeUnit.MINUTES))
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    private val systemPrompt = content {
        text(MINIMAL_SYSTEM_PROMPT)
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 1024
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = buildConfig(level),
            systemInstruction = systemPrompt
        )

    private val primaryModel by lazy {
        createModel(modelName = PRIMARY_MODEL_NAME, level = ThinkingLevel.MINIMAL)
    }

    private val fallbackModel by lazy {
        // gemini-4-hydrogen rejects MINIMAL with HTTP 400; LOW keeps failover reliable.
        createModel(modelName = FALLBACK_MODEL_NAME, level = ThinkingLevel.LOW)
    }

    internal fun buildUserPromptText(targetLanguageCode: String): String {
        val normalizedLang = if (targetLanguageCode.equals("en", ignoreCase = true)) "en" else "es"
        return if (normalizedLang == "en") {
            "Target language: English.\n" +
                "Translate all comic, manga, or book text in this image into natural English. " +
                "Return ONLY the English translation (if already English, clean up casing and punctuation)."
        } else {
            "Idioma de destino obligatorio: ESPAÑOL.\n" +
                "Traduce todos los diálogos y textos de esta imagen al español natural. " +
                "PROHIBIDO devolver el texto original en inglés u otro idioma: responde ÚNICAMENTE con la traducción en español."
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException || e is SocketTimeoutException) {
            return true
        }
        if (e is CustomKeyHttpException) {
            return e.statusCode == 429 || e.statusCode == 503 || e.statusCode == 504
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model ($PRIMARY_MODEL_NAME) timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model ($PRIMARY_MODEL_NAME) hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun translateBitmap(
        source: Bitmap,
        targetLanguageCode: String,
        timeoutErrorMessage: String,
        genericErrorMessage: String,
        customApiKey: String? = null,
        onStageChanged: (CloudTranslationStage) -> Unit = {},
        onPartialText: (String) -> Unit = {}
    ): CloudTranslationResult {
        val normalizedLang = if (targetLanguageCode.equals("en", ignoreCase = true)) "en" else "es"
        val userPromptText = buildUserPromptText(normalizedLang)

        return try {
            onStageChanged(CloudTranslationStage.CROPPING)
            val jpegBytes = withContext(Dispatchers.Default) {
                compressBitmapToJpeg(source)
            }

            onStageChanged(CloudTranslationStage.SENDING)
            val trimmedKey = customApiKey?.trim().orEmpty()
            val fullText = if (trimmedKey.isNotEmpty()) {
                streamWithCustomKey(
                    jpegBytes = jpegBytes,
                    apiKey = trimmedKey,
                    userPromptText = userPromptText,
                    onFirstToken = { onStageChanged(CloudTranslationStage.TRANSLATING) },
                    onPartialText = onPartialText
                )
            } else {
                val prompt = content {
                    inlineData(jpegBytes, "image/jpeg")
                    text(userPromptText)
                }
                runWithFallback { model ->
                    val buffer = StringBuilder()
                    var emittedFirstToken = false
                    model.generateContentStream(prompt).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            if (!emittedFirstToken) {
                                emittedFirstToken = true
                                onStageChanged(CloudTranslationStage.TRANSLATING)
                            }
                            buffer.append(delta)
                            val preview = sanitizeStreamPreview(buffer.toString())
                            if (preview != null) {
                                onPartialText(preview)
                            }
                        }
                    }
                    buffer.toString()
                }
            }

            finalizeStreamResult(
                rawText = fullText,
                normalizedLang = normalizedLang,
                genericErrorMessage = genericErrorMessage
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Cloud image translation timed out after fallback attempt", e)
            CloudTranslationResult.Error(timeoutErrorMessage)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Cloud image translation failed", e)
            CloudTranslationResult.Error(formatAiError(e, genericErrorMessage))
        }
    }

    internal fun sanitizeStreamPreview(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        if (NO_TEXT_SENTINEL.startsWith(trimmed, ignoreCase = true) ||
            trimmed.equals(NO_TEXT_SENTINEL, ignoreCase = true)
        ) {
            return null
        }
        return trimmed
    }

    internal fun finalizeStreamResult(
        rawText: String,
        normalizedLang: String,
        genericErrorMessage: String
    ): CloudTranslationResult {
        val cleaned = rawText.trim()
        if (cleaned.isEmpty()) {
            return CloudTranslationResult.Error(genericErrorMessage)
        }
        if (cleaned.equals(NO_TEXT_SENTINEL, ignoreCase = true)) {
            return CloudTranslationResult.NoTextDetected
        }
        return CloudTranslationResult.Success(
            CloudImageTranslation(
                translatedText = cleaned,
                targetLanguageCode = normalizedLang
            )
        )
    }

    private suspend fun streamWithCustomKey(
        jpegBytes: ByteArray,
        apiKey: String,
        userPromptText: String,
        onFirstToken: () -> Unit,
        onPartialText: (String) -> Unit
    ): String {
        val jpegBase64 = withContext(Dispatchers.Default) {
            Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
        }

        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) {
                executeOkHttpSseStream(
                    modelName = PRIMARY_MODEL_NAME,
                    thinkingLevel = "MINIMAL",
                    apiKey = apiKey,
                    jpegBase64 = jpegBase64,
                    userPromptText = userPromptText,
                    onFirstToken = onFirstToken,
                    onPartialText = onPartialText
                )
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Custom-key stream ($PRIMARY_MODEL_NAME) timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Custom-key stream ($PRIMARY_MODEL_NAME) hit transient error; falling back", e)
        }

        return withTimeout(FALLBACK_TIMEOUT_MS) {
            executeOkHttpSseStream(
                modelName = FALLBACK_MODEL_NAME,
                thinkingLevel = "LOW",
                apiKey = apiKey,
                jpegBase64 = jpegBase64,
                userPromptText = userPromptText,
                onFirstToken = onFirstToken,
                onPartialText = onPartialText
            )
        }
    }

    private suspend fun executeOkHttpSseStream(
        modelName: String,
        thinkingLevel: String,
        apiKey: String,
        jpegBase64: String,
        userPromptText: String,
        onFirstToken: () -> Unit,
        onPartialText: (String) -> Unit
    ): String = withContext(Dispatchers.IO) {
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$modelName:streamGenerateContent?alt=sse"
        val payload = buildCustomKeyPayload(jpegBase64, userPromptText, thinkingLevel)
        val request = Request.Builder()
            .url(url)
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .header("x-goog-api-key", apiKey)
            .header("Accept", "text/event-stream")
            .build()

        val call = sharedHttpClient.newCall(request)
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    val errorBody = response.body?.string().orEmpty()
                    val parsedErr = runCatching {
                        JSONObject(errorBody).optJSONObject("error")?.optString("message").orEmpty()
                    }.getOrDefault("")
                    val detail = parsedErr.ifBlank { errorBody.take(180).ifBlank { "HTTP ${response.code}" } }
                    throw CustomKeyHttpException(response.code, "HTTP ${response.code}: $detail")
                }

                val source = response.body?.source() ?: return@withContext ""
                val accumulated = StringBuilder()
                var emittedFirstToken = false

                while (!source.exhausted()) {
                    currentCoroutineContext().ensureActive()
                    val line = source.readUtf8Line() ?: break
                    if (!line.startsWith("data:")) continue
                    val data = line.removePrefix("data:").trim()
                    if (data.isEmpty() || data == "[DONE]") continue

                    val delta = extractTextFromRestChunk(data)
                    if (delta.isNotEmpty()) {
                        if (!emittedFirstToken) {
                            emittedFirstToken = true
                            onFirstToken()
                        }
                        accumulated.append(delta)
                        val preview = sanitizeStreamPreview(accumulated.toString())
                        if (preview != null) {
                            onPartialText(preview)
                        }
                    }
                }
                accumulated.toString()
            }
        } catch (e: CancellationException) {
            call.cancel()
            throw e
        }
    }

    private fun buildCustomKeyPayload(
        jpegBase64: String,
        userPromptText: String,
        thinkingLevel: String
    ): String {
        val parts = JSONArray()
            .put(
                JSONObject().put(
                    "inlineData",
                    JSONObject()
                        .put("mimeType", "image/jpeg")
                        .put("data", jpegBase64)
                )
            )
            .put(JSONObject().put("text", userPromptText))

        return JSONObject()
            .put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", MINIMAL_SYSTEM_PROMPT)))
            )
            .put(
                "contents",
                JSONArray().put(JSONObject().put("role", "user").put("parts", parts))
            )
            .put(
                "generationConfig",
                JSONObject()
                    .put("maxOutputTokens", 1024)
                    .put("thinkingConfig", JSONObject().put("thinkingLevel", thinkingLevel))
            )
            .toString()
    }

    private fun extractTextFromRestChunk(jsonChunk: String): String {
        return runCatching {
            val root = JSONObject(jsonChunk)
            val candidates = root.optJSONArray("candidates") ?: return@runCatching ""
            if (candidates.length() == 0) return@runCatching ""
            val content = candidates.optJSONObject(0)?.optJSONObject("content") ?: return@runCatching ""
            val parts = content.optJSONArray("parts") ?: return@runCatching ""
            val buffer = StringBuilder()
            for (i in 0 until parts.length()) {
                val part = parts.optJSONObject(i) ?: continue
                if (part.optBoolean("thought", false)) continue
                val text = part.optString("text", "")
                if (text.isNotEmpty()) buffer.append(text)
            }
            buffer.toString()
        }.getOrDefault("")
    }

    private fun compressBitmapToJpeg(source: Bitmap): ByteArray {
        val w = source.width.coerceAtLeast(1)
        val h = source.height.coerceAtLeast(1)
        val maxSide = max(w, h)
        val scale = if (maxSide > MAX_IMAGE_DIM_PX) {
            MAX_IMAGE_DIM_PX.toFloat() / maxSide.toFloat()
        } else {
            1f
        }
        val targetW = (w * scale).roundToInt().coerceAtLeast(1)
        val targetH = (h * scale).roundToInt().coerceAtLeast(1)

        val needsCopy = scale < 1f || source.hasAlpha() || source.config != Bitmap.Config.ARGB_8888
        val working = if (needsCopy) {
            val copy = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(copy)
            canvas.drawColor(Color.WHITE)
            val srcRect = android.graphics.Rect(0, 0, w, h)
            val dstRect = android.graphics.Rect(0, 0, targetW, targetH)
            canvas.drawBitmap(source, srcRect, dstRect, null)
            copy
        } else {
            source
        }

        return try {
            val out = ByteArrayOutputStream()
            working.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            out.toByteArray()
        } finally {
            if (working !== source && !working.isRecycled) {
                working.recycle()
            }
        }
    }

    private fun formatAiError(error: Throwable, fallback: String): String {
        val topMessage = error.localizedMessage?.trim().orEmpty()
        val isOpaque = topMessage.isEmpty() ||
            topMessage.equals("Something unexpected happened.", ignoreCase = true)

        var deepestCause: Throwable? = error.cause
        var depth = 0
        while (deepestCause?.cause != null && deepestCause.cause !== deepestCause && depth < 5) {
            deepestCause = deepestCause.cause
            depth++
        }

        val causeMessage = deepestCause?.localizedMessage?.trim()
            ?.ifEmpty { deepestCause.message?.trim().orEmpty() }
            .orEmpty()
        val causeName = deepestCause?.javaClass?.simpleName.orEmpty()

        return when {
            isOpaque && causeMessage.isNotEmpty() -> {
                if (causeName.isNotEmpty() && !causeMessage.contains(causeName)) {
                    "$causeName: $causeMessage"
                } else {
                    causeMessage
                }
            }
            isOpaque && causeName.isNotEmpty() -> {
                val topName = error.javaClass.simpleName
                "$topName ($causeName)"
            }
            isOpaque -> {
                val topName = error.javaClass.simpleName
                if (topName.isNotEmpty()) "$fallback ($topName)" else fallback
            }
            causeMessage.isNotEmpty() && !topMessage.contains(causeMessage) -> {
                "$topMessage ($causeMessage)"
            }
            else -> topMessage
        }
    }
}
