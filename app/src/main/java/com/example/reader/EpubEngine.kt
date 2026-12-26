package com.example.reader

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Xml
import androidx.core.text.HtmlCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.net.URLDecoder
import java.util.zip.ZipFile

enum class EpubBlockType {
    HEADING,
    PARAGRAPH,
    QUOTE
}

data class EpubBlock(
    val type: EpubBlockType,
    val text: String
)

data class EpubChapter(
    val index: Int,
    val title: String,
    val href: String,
    val blocks: List<EpubBlock>
)

data class EpubMetadata(
    val title: String,
    val author: String,
    val chapterCount: Int
)

data class EpubBook(
    val title: String,
    val author: String,
    val chapters: List<EpubChapter>
)

object EpubEngine {

    private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp")
    private val NAV_LINK_REGEX = Regex(
        "<a[^>]*href\\s*=\\s*[\"']([^\"'#]+)[^\"']*[\"'][^>]*>(.*?)</a>",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val HEAD_TAG_REGEX = Regex("<head[\\s\\S]*?</head>", RegexOption.IGNORE_CASE)
    private val SCRIPT_TAG_REGEX = Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE)
    private val STYLE_TAG_REGEX = Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE)
    private val HTML_BLOCK_REGEX = Regex(
        "<(h[1-6]|p|blockquote|li|div)(?:\\s[^>]*)?>([\\s\\S]*?)</\\1>",
        RegexOption.IGNORE_CASE
    )
    private val NESTED_BLOCK_REGEX = Regex("<(p|h[1-6]|blockquote|div)\\b", RegexOption.IGNORE_CASE)
    private val INLINE_WHITESPACE_REGEX = Regex("[ \\t\\r\\n]+")
    private val MULTI_NEWLINE_REGEX = Regex("\\n{2,}")
    private val ANY_WHITESPACE_REGEX = Regex("\\s+")

    suspend fun extractMetadata(file: File): EpubMetadata = withContext(Dispatchers.IO) {
        val parsed = parseBook(file, loadContent = false)
        EpubMetadata(
            title = parsed.title,
            author = parsed.author,
            chapterCount = parsed.chapters.size.coerceAtLeast(1)
        )
    }

    suspend fun loadBook(file: File): EpubBook = withContext(Dispatchers.IO) {
        parseBook(file, loadContent = true)
    }

    suspend fun extractCoverThumbnail(file: File, targetCoverFile: File): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = ZipFile(file).use { zip ->
                val opfPath = findOpfPath(zip) ?: fallbackOpfPath(zip)
                val opfBaseDir = opfPath?.substringBeforeLast('/', "")?.let {
                    if (it.isEmpty()) "" else "$it/"
                } ?: ""

                var coverHref: String? = null
                if (opfPath != null) {
                    zip.getEntry(opfPath)?.let { opfEntry ->
                        zip.getInputStream(opfEntry).use { stream ->
                            val opf = parseOpf(stream)
                            coverHref = opf.coverHref
                                ?: opf.coverId?.let { opf.manifest[it] }
                                ?: opf.manifest.entries.firstOrNull { (id, href) ->
                                    (id.contains("cover", ignoreCase = true) || href.contains("cover", ignoreCase = true)) &&
                                        isImagePath(href)
                                }?.value
                        }
                    }
                }

                val candidatePath = coverHref?.let { resolveZipPath(opfBaseDir, it) }
                    ?: zip.entries().asSequence()
                        .map { it.name }
                        .filter { isImagePath(it) }
                        .sortedWith(compareByDescending<String> { it.contains("cover", ignoreCase = true) }.thenBy { it })
                        .firstOrNull()
                    ?: return@use null

                val entry = zip.getEntry(candidatePath)
                    ?: zip.getEntry(URLDecoder.decode(candidatePath, "UTF-8"))
                    ?: return@use null

                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                zip.getInputStream(entry).use { BitmapFactory.decodeStream(it, null, bounds) }
                val w = bounds.outWidth
                val h = bounds.outHeight
                if (w <= 0 || h <= 0) return@use null

                val maxDimPx = 900
                var sample = 1
                while (maxOf(w, h) / (sample * 2) >= maxDimPx) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val decoded = zip.getInputStream(entry).use { BitmapFactory.decodeStream(it, null, opts) }
                    ?: return@use null
                val maxSide = maxOf(decoded.width, decoded.height)
                val scaled = if (maxSide > maxDimPx) {
                    val scale = maxDimPx.toFloat() / maxSide.toFloat()
                    val dstW = (decoded.width * scale).toInt().coerceAtLeast(1)
                    val dstH = (decoded.height * scale).toInt().coerceAtLeast(1)
                    Bitmap.createScaledBitmap(decoded, dstW, dstH, true).also {
                        if (it !== decoded && !decoded.isRecycled) decoded.recycle()
                    }
                } else {
                    decoded
                }
                if (!scaled.hasAlpha()) {
                    scaled
                } else {
                    val opaque = Bitmap.createBitmap(scaled.width, scaled.height, Bitmap.Config.ARGB_8888)
                    val canvas = android.graphics.Canvas(opaque)
                    canvas.drawColor(android.graphics.Color.WHITE)
                    canvas.drawBitmap(scaled, 0f, 0f, null)
                    if (!scaled.isRecycled) scaled.recycle()
                    opaque
                }
            } ?: return@runCatching false

            targetCoverFile.parentFile?.mkdirs()
            FileOutputStream(targetCoverFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
            bitmap.recycle()
            targetCoverFile.exists() && targetCoverFile.length() > 0L
        }.getOrDefault(false)
    }

    private fun isImagePath(path: String): Boolean {
        val ext = path.substringAfterLast('.', "").lowercase()
        return ext in IMAGE_EXTENSIONS
    }

    private fun parseBook(file: File, loadContent: Boolean): EpubBook {
        ZipFile(file).use { zip ->
            val opfPath = findOpfPath(zip) ?: fallbackOpfPath(zip)
            val opfBaseDir = opfPath?.substringBeforeLast('/', "")?.let {
                if (it.isEmpty()) "" else "$it/"
            } ?: ""

            var title = file.nameWithoutExtension
            var author = "Autor desconocido"
            val manifest = mutableMapOf<String, String>()
            val spineIds = mutableListOf<String>()
            var ncxHref: String? = null
            var navHref: String? = null

            if (opfPath != null) {
                zip.getEntry(opfPath)?.let { opfEntry ->
                    zip.getInputStream(opfEntry).use { stream ->
                        val opfData = parseOpf(stream)
                        if (opfData.title.isNotBlank()) title = opfData.title
                        if (opfData.author.isNotBlank()) author = opfData.author
                        manifest.putAll(opfData.manifest)
                        spineIds.addAll(opfData.spineIds)
                        ncxHref = opfData.ncxId?.let { opfData.manifest[it] }
                        navHref = opfData.navHref
                    }
                }
            }

            val tocTitles = mutableMapOf<String, String>()
            navHref?.let { href ->
                val resolved = resolveZipPath(opfBaseDir, href)
                zip.getEntry(resolved)?.let { entry ->
                    zip.getInputStream(entry).use { parseNavToc(it, tocTitles) }
                }
            }
            val safeNcxHref = ncxHref
            if (tocTitles.isEmpty() && safeNcxHref != null) {
                val resolved = resolveZipPath(opfBaseDir, safeNcxHref)
                zip.getEntry(resolved)?.let { entry ->
                    zip.getInputStream(entry).use { parseNcxToc(it, tocTitles) }
                }
            }

            val orderedPaths = if (spineIds.isNotEmpty()) {
                spineIds.mapNotNull { id -> manifest[id]?.let { resolveZipPath(opfBaseDir, it) } }
            } else {
                zip.entries().asSequence()
                    .map { it.name }
                    .filter { it.endsWith(".xhtml", true) || it.endsWith(".html", true) || it.endsWith(".htm", true) }
                    .sorted()
                    .toList()
            }

            val chapters = orderedPaths.mapIndexedNotNull { index, path ->
                val entry = zip.getEntry(path) ?: zip.getEntry(URLDecoder.decode(path, "UTF-8"))
                    ?: return@mapIndexedNotNull null
                val fileName = path.substringAfterLast('/')
                val fallbackTitle = "Capítulo ${index + 1}"
                val matchedTocTitle = tocTitles[path]
                    ?: tocTitles[fileName]
                    ?: tocTitles[path.removePrefix(opfBaseDir)]

                if (!loadContent) {
                    EpubChapter(
                        index = index,
                        title = matchedTocTitle ?: fallbackTitle,
                        href = path,
                        blocks = emptyList()
                    )
                } else {
                    val html = zip.getInputStream(entry).bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val extracted = extractHtmlBlocks(html)
                    val headingTitle = extracted.firstOrNull { it.type == EpubBlockType.HEADING }?.text
                    val finalTitle = matchedTocTitle ?: headingTitle ?: fallbackTitle
                    EpubChapter(
                        index = index,
                        title = finalTitle,
                        href = path,
                        blocks = extracted.ifEmpty {
                            listOf(EpubBlock(EpubBlockType.PARAGRAPH, "(Capítulo sin texto legible)"))
                        }
                    )
                }
            }

            return EpubBook(
                title = title,
                author = author,
                chapters = chapters.ifEmpty {
                    listOf(
                        EpubChapter(
                            index = 0,
                            title = title,
                            href = "",
                            blocks = listOf(EpubBlock(EpubBlockType.PARAGRAPH, "No se pudo extraer texto de este archivo EPUB."))
                        )
                    )
                }
            )
        }
    }

    private fun findOpfPath(zip: ZipFile): String? {
        val entry = zip.getEntry("META-INF/container.xml") ?: return null
        zip.getInputStream(entry).use { stream ->
            val parser = Xml.newPullParser().apply {
                setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
                setInput(stream, "UTF-8")
            }
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && parser.name.equals("rootfile", ignoreCase = true)) {
                    val fullPath = parser.getAttributeValue(null, "full-path")
                    if (!fullPath.isNullOrBlank()) return fullPath
                }
                event = parser.next()
            }
        }
        return null
    }

    private fun fallbackOpfPath(zip: ZipFile): String? {
        return zip.entries().asSequence()
            .map { it.name }
            .firstOrNull { it.endsWith(".opf", ignoreCase = true) }
    }

    private data class OpfParseResult(
        val title: String,
        val author: String,
        val manifest: Map<String, String>,
        val spineIds: List<String>,
        val ncxId: String?,
        val navHref: String?,
        val coverId: String?,
        val coverHref: String?
    )

    private fun parseOpf(stream: InputStream): OpfParseResult {
        val parser = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            setInput(stream, "UTF-8")
        }
        var title = ""
        var author = ""
        val manifest = mutableMapOf<String, String>()
        val spineIds = mutableListOf<String>()
        var ncxId: String? = null
        var navHref: String? = null
        var coverId: String? = null
        var coverHref: String? = null

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                val tag = parser.name.substringAfter(':').lowercase()
                when (tag) {
                    "title" -> {
                        val text = runCatching { parser.nextText().trim() }.getOrDefault("")
                        if (text.isNotBlank() && title.isBlank()) title = text
                    }
                    "creator" -> {
                        val text = runCatching { parser.nextText().trim() }.getOrDefault("")
                        if (text.isNotBlank() && author.isBlank()) author = text
                    }
                    "meta" -> {
                        val name = parser.getAttributeValue(null, "name")
                        val content = parser.getAttributeValue(null, "content")
                        if (name.equals("cover", ignoreCase = true) && !content.isNullOrBlank()) {
                            coverId = content
                        }
                    }
                    "item" -> {
                        val id = parser.getAttributeValue(null, "id")
                        val href = parser.getAttributeValue(null, "href")
                        val props = parser.getAttributeValue(null, "properties") ?: ""
                        if (!id.isNullOrBlank() && !href.isNullOrBlank()) {
                            manifest[id] = href
                            if (props.contains("nav", ignoreCase = true)) {
                                navHref = href
                            }
                            if (props.contains("cover-image", ignoreCase = true) && isImagePath(href)) {
                                coverHref = href
                            }
                        }
                    }
                    "spine" -> {
                        ncxId = parser.getAttributeValue(null, "toc")
                    }
                    "itemref" -> {
                        val idref = parser.getAttributeValue(null, "idref")
                        val linear = parser.getAttributeValue(null, "linear")
                        if (!idref.isNullOrBlank() && linear != "no") {
                            spineIds.add(idref)
                        }
                    }
                }
            }
            event = parser.next()
        }
        return OpfParseResult(title, author, manifest, spineIds, ncxId, navHref, coverId, coverHref)
    }

    private fun parseNcxToc(stream: InputStream, tocTitles: MutableMap<String, String>) {
        runCatching {
            val parser = Xml.newPullParser().apply {
                setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
                setInput(stream, "UTF-8")
            }
            var currentLabel = ""
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    when (parser.name.substringAfter(':').lowercase()) {
                        "text" -> currentLabel = runCatching { parser.nextText().trim() }.getOrDefault("")
                        "content" -> {
                            val src = parser.getAttributeValue(null, "src")?.substringBefore('#')
                            if (!src.isNullOrBlank() && currentLabel.isNotBlank()) {
                                tocTitles.putIfAbsent(src, currentLabel)
                                tocTitles.putIfAbsent(src.substringAfterLast('/'), currentLabel)
                            }
                        }
                    }
                }
                event = parser.next()
            }
        }
    }

    private fun parseNavToc(stream: InputStream, tocTitles: MutableMap<String, String>) {
        val html = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        NAV_LINK_REGEX.findAll(html).forEach { match ->
            val href = match.groupValues[1].trim()
            val label = HtmlCompat.fromHtml(match.groupValues[2], HtmlCompat.FROM_HTML_MODE_COMPACT)
                .toString().replace(ANY_WHITESPACE_REGEX, " ").trim()
            if (href.isNotBlank() && label.isNotBlank()) {
                tocTitles.putIfAbsent(href, label)
                tocTitles.putIfAbsent(href.substringAfterLast('/'), label)
            }
        }
    }

    private fun resolveZipPath(baseDir: String, href: String): String {
        val cleanHref = href.substringBefore('#').removePrefix("./")
        if (baseDir.isEmpty()) return cleanHref
        val combined = "$baseDir$cleanHref"
        val parts = combined.split('/')
        val resolved = ArrayDeque<String>()
        for (part in parts) {
            when (part) {
                "", "." -> Unit
                ".." -> if (resolved.isNotEmpty()) resolved.removeLast()
                else -> resolved.addLast(part)
            }
        }
        return resolved.joinToString("/")
    }

    private fun extractHtmlBlocks(rawHtml: String): List<EpubBlock> {
        // Strip head, script, and style blocks before splitting structural tags
        val body = rawHtml
            .replace(HEAD_TAG_REGEX, "")
            .replace(SCRIPT_TAG_REGEX, "")
            .replace(STYLE_TAG_REGEX, "")

        val blocks = mutableListOf<EpubBlock>()
        val matches = HTML_BLOCK_REGEX.findAll(body).toList()

        if (matches.isNotEmpty()) {
            for (match in matches) {
                val tag = match.groupValues[1].lowercase()
                val inner = match.groupValues[2]
                // Skip container divs that contain nested <p> or <h*> tags
                if (tag == "div" && NESTED_BLOCK_REGEX.containsMatchIn(inner)) {
                    continue
                }
                val clean = HtmlCompat.fromHtml(inner, HtmlCompat.FROM_HTML_MODE_COMPACT)
                    .toString()
                    .replace('\u00A0', ' ')
                    .replace(INLINE_WHITESPACE_REGEX, " ")
                    .trim()
                if (clean.isNotBlank()) {
                    val type = when {
                        tag.startsWith("h") -> EpubBlockType.HEADING
                        tag == "blockquote" -> EpubBlockType.QUOTE
                        else -> EpubBlockType.PARAGRAPH
                    }
                    blocks.add(EpubBlock(type, clean))
                }
            }
        }

        if (blocks.isEmpty()) {
            val plain = HtmlCompat.fromHtml(body, HtmlCompat.FROM_HTML_MODE_COMPACT)
                .toString()
                .replace('\u00A0', ' ')
            plain.split(MULTI_NEWLINE_REGEX)
                .map { it.replace(ANY_WHITESPACE_REGEX, " ").trim() }
                .filter { it.isNotBlank() }
                .forEach { blocks.add(EpubBlock(EpubBlockType.PARAGRAPH, it)) }
        }

        return blocks
    }
}
