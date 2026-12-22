package com.example.reader

import com.example.data.model.DocumentFormat
import java.io.File
import java.util.concurrent.ConcurrentHashMap

data class ExternalPreviewDoc(
    val token: String,
    val tempFile: File,
    val displayName: String,
    val format: DocumentFormat
)

data class MangaSeriesTarget(
    val displayName: String,
    val folderName: String,
    val chapterCount: Int
)

/**
 * In-memory registry for externally opened documents (ACTION_VIEW) so Folium can
 * preview them immediately without importing them into Room or scanning their source directory.
 */
object ExternalDocumentBridge {
    private val docs = ConcurrentHashMap<String, ExternalPreviewDoc>()
    private val ILLEGAL_NAME_CHARS = Regex("[/\\\\:*?\"<>|\\p{Cntrl}]")
    private val MULTI_SPACE_REGEX = Regex("\\s+")
    private const val MAX_BASE_NAME_LENGTH = 100

    fun put(doc: ExternalPreviewDoc) {
        docs[doc.token] = doc
    }

    fun get(token: String): ExternalPreviewDoc? =
        docs[token]?.takeIf { it.tempFile.exists() }

    fun remove(token: String): ExternalPreviewDoc? = docs.remove(token)

    /**
     * Strips extension when it matches a known document format (.pdf, .epub, .cbz).
     */
    fun cleanDisplayBaseName(displayName: String, format: DocumentFormat): String {
        val trimmed = displayName.trim()
        val extSuffix = ".${format.extension}"
        val withoutExt = if (trimmed.endsWith(extSuffix, ignoreCase = true)) {
            trimmed.dropLast(extSuffix.length)
        } else {
            trimmed.substringBeforeLast('.', trimmed)
        }
        return sanitizeFileBaseName(withoutExt)
    }

    /**
     * Strictly sanitizes a user-provided filename or folder segment to prevent path traversal
     * or invalid characters across Android filesystems and SAF providers.
     */
    fun sanitizeFileBaseName(raw: String, fallback: String = "Documento"): String {
        val cleaned = raw
            .replace("..", " ")
            .replace(ILLEGAL_NAME_CHARS, " ")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim(' ', '.', '-', '_')
            .take(MAX_BASE_NAME_LENGTH)
            .trim(' ', '.')
        return cleaned.ifBlank { fallback }
    }
}
