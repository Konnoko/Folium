package com.example.ui.library

import androidx.compose.runtime.Immutable
import com.example.data.model.BookWithAnnotationCount
import com.example.data.model.LibrarySection

@Immutable
data class ParsedMangaTitle(
    val seriesKey: String,
    val seriesTitle: String,
    val chapterLabel: String,
    val sortNumbers: List<Double>
)

@Immutable
data class MangaChapterEntry(
    val item: BookWithAnnotationCount,
    val chapterLabel: String,
    val sortNumbers: List<Double>
) {
    val isCompleted: Boolean =
        item.book.totalUnits > 1 && item.book.currentUnit >= item.book.totalUnits - 1

    val isInProgress: Boolean =
        item.book.currentUnit > 0 && !isCompleted
}

@Immutable
data class MangaSeriesGroup(
    val key: String,
    val title: String,
    val items: List<MangaChapterEntry>
) {
    val coverPath: String? =
        items.firstOrNull { !it.item.book.coverPath.isNullOrBlank() }?.item?.book?.coverPath

    /** Up to 3 volume cover paths in display order (front = vol 1, peeking = vol 2, vol 3). */
    val stackedCoverPaths: List<String> = items
        .mapNotNull { it.item.book.coverPath?.takeIf { path -> path.isNotBlank() } }
        .distinct()
        .take(3)

    val isFavorite: Boolean = items.any { it.item.book.isFavorite }

    val completedCount: Int = items.count { it.isCompleted }

    val totalAnnotations: Int = items.sumOf { it.item.annotationCount }

    val nextToRead: MangaChapterEntry =
        items.filter { it.isInProgress }.maxByOrNull { it.item.book.lastOpenedAt }
            ?: items.firstOrNull { !it.isCompleted }
            ?: items.first()
}

@Immutable
sealed interface LibraryDisplayItem {
    val stableKey: String

    @Immutable
    data class Single(val item: BookWithAnnotationCount) : LibraryDisplayItem {
        override val stableKey: String = "book_${item.book.id}"
    }

    @Immutable
    data class Series(val group: MangaSeriesGroup) : LibraryDisplayItem {
        override val stableKey: String = "series_${group.key}"
    }
}

object MangaSeriesGrouper {

    private val BRACKET_TAG_REGEX = Regex("\\s*\\[[^\\]]*]\\s*")
    private val PAREN_QUALITY_REGEX = Regex("\\s*\\((?:es|en|esp|eng|spa|digital|scan|raw|v\\d+|hd|hq|lq|cbz|cbr|pdf|epub|fixed)[^)]*\\)\\s*", RegexOption.IGNORE_CASE)
    private val NUMBER_TOKEN_REGEX = Regex("\\d+(?:\\.\\d+)?")
    private val MULTI_SPACE_REGEX = Regex("\\s+")
    private val NON_ALNUM_REGEX = Regex("[^\\p{L}\\p{N}\\s]")

    // Matches trailing number after separator: "Berserk - 001", "Vagabond — 12"
    private val SEP_TRAILING_NUMBER_REGEX = Regex("^(.*?)\\s*[-–—:|•]\\s*(\\d+(?:\\.\\d+)?)$")

    // Matches trailing plain number: "One Piece 104", "Vagabond 02"
    private val PLAIN_TRAILING_NUMBER_REGEX = Regex("^(.*?)\\s+(\\d+(?:\\.\\d+)?)$")

    private val EXPLICIT_MARKER_START_REGEX = Regex(
        "(?:^|\\s|[-–—:|•])((?:vol(?:umen|ume|\\.)?|tomo|t\\.|cap(?:[ií]tulo|\\.)?|ch(?:apter|\\.)?|ep(?:isode|isodio|\\.)?|issue|#)\\s*\\d+.*)$",
        RegexOption.IGNORE_CASE
    )

    fun parseMangaTitle(rawTitle: String): ParsedMangaTitle {
        val trimmed = rawTitle.trim()
        if (trimmed.isEmpty()) {
            return ParsedMangaTitle("", "", "", emptyList())
        }

        // 1. Highest priority: explicit "Series — Chapter" (created from subfolder imports or manual naming)
        val emDashIdx = trimmed.indexOf(" — ")
        if (emDashIdx > 0) {
            val left = cleanSeriesTitle(trimmed.substring(0, emDashIdx))
            val right = cleanChapterLabel(trimmed.substring(emDashIdx + 3))
            if (left.length >= 2 && right.isNotBlank()) {
                return ParsedMangaTitle(
                    seriesKey = normalizeSeriesKey(left),
                    seriesTitle = left,
                    chapterLabel = right,
                    sortNumbers = extractNumbers(right)
                )
            }
        }

        val stripped = trimmed
            .replace(BRACKET_TAG_REGEX, " ")
            .replace(PAREN_QUALITY_REGEX, " ")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()

        // 2. Explicit markers like Vol./Tomo/Cap./Ch./#
        EXPLICIT_MARKER_START_REGEX.find(stripped)?.let { match ->
            val markerStart = match.range.first
            val prefix = cleanSeriesTitle(stripped.substring(0, markerStart))
            val suffix = cleanChapterLabel(match.groupValues[1])
            if (prefix.length >= 2 && suffix.isNotBlank()) {
                return ParsedMangaTitle(
                    seriesKey = normalizeSeriesKey(prefix),
                    seriesTitle = prefix,
                    chapterLabel = suffix,
                    sortNumbers = extractNumbers(suffix)
                )
            }
        }

        // 3. Separator + trailing number ("Naruto - 01")
        SEP_TRAILING_NUMBER_REGEX.matchEntire(stripped)?.let { match ->
            val prefix = cleanSeriesTitle(match.groupValues[1])
            val number = match.groupValues[2]
            if (prefix.length >= 2 && number.isNotBlank()) {
                return ParsedMangaTitle(
                    seriesKey = normalizeSeriesKey(prefix),
                    seriesTitle = prefix,
                    chapterLabel = number,
                    sortNumbers = extractNumbers(number)
                )
            }
        }

        // 4. Plain trailing number ("Vagabond 02")
        PLAIN_TRAILING_NUMBER_REGEX.matchEntire(stripped)?.let { match ->
            val prefix = cleanSeriesTitle(match.groupValues[1])
            val number = match.groupValues[2]
            // Avoid stripping standalone years like "Akira 1988" unless paired elsewhere; still safe as chapter sort
            if (prefix.length >= 2 && number.isNotBlank()) {
                return ParsedMangaTitle(
                    seriesKey = normalizeSeriesKey(prefix),
                    seriesTitle = prefix,
                    chapterLabel = number,
                    sortNumbers = extractNumbers(number)
                )
            }
        }

        val fallback = cleanSeriesTitle(stripped).ifBlank { trimmed }
        return ParsedMangaTitle(
            seriesKey = normalizeSeriesKey(fallback),
            seriesTitle = fallback,
            chapterLabel = trimmed,
            sortNumbers = extractNumbers(trimmed)
        )
    }

    fun groupManga(
        items: List<BookWithAnnotationCount>,
        shouldGroupManga: Boolean
    ): List<LibraryDisplayItem> {
        if (!shouldGroupManga) {
            return items.map { LibraryDisplayItem.Single(it) }
        }

        val mangaBuckets = LinkedHashMap<String, MutableList<Pair<BookWithAnnotationCount, ParsedMangaTitle>>>()
        val seriesDisplayNames = mutableMapOf<String, String>()
        val parsedKeyById = HashMap<Long, String>(items.size)
        val result = ArrayList<LibraryDisplayItem>(items.size)
        val emittedSeriesKeys = mutableSetOf<String>()

        items.forEach { entry ->
            if (entry.book.section == LibrarySection.MANGA) {
                val parsed = parseMangaTitle(entry.book.title)
                val key = parsed.seriesKey.ifBlank { "id_${entry.book.id}" }
                parsedKeyById[entry.book.id] = key
                mangaBuckets.getOrPut(key) { mutableListOf() }.add(entry to parsed)
                seriesDisplayNames.putIfAbsent(key, parsed.seriesTitle.ifBlank { entry.book.title })
            }
        }

        items.forEach { entry ->
            if (entry.book.section != LibrarySection.MANGA) {
                result += LibraryDisplayItem.Single(entry)
                return@forEach
            }
            val key = parsedKeyById[entry.book.id] ?: "id_${entry.book.id}"
            val bucket = mangaBuckets[key].orEmpty()
            if (bucket.size >= 2) {
                if (emittedSeriesKeys.add(key)) {
                    val sortedChapters = bucket
                        .map { (bookItem, meta) ->
                            MangaChapterEntry(
                                item = bookItem,
                                chapterLabel = meta.chapterLabel.ifBlank { bookItem.book.title },
                                sortNumbers = meta.sortNumbers
                            )
                        }
                        .sortedWith(chapterComparator)

                    result += LibraryDisplayItem.Series(
                        MangaSeriesGroup(
                            key = key,
                            title = seriesDisplayNames[key] ?: sortedChapters.first().item.book.title,
                            items = sortedChapters
                        )
                    )
                }
            } else {
                result += LibraryDisplayItem.Single(entry)
            }
        }

        return result
    }

    private val chapterComparator = Comparator<MangaChapterEntry> { a, b ->
        val minSize = minOf(a.sortNumbers.size, b.sortNumbers.size)
        for (i in 0 until minSize) {
            val cmp = a.sortNumbers[i].compareTo(b.sortNumbers[i])
            if (cmp != 0) return@Comparator cmp
        }
        if (a.sortNumbers.size != b.sortNumbers.size) {
            return@Comparator a.sortNumbers.size.compareTo(b.sortNumbers.size)
        }
        a.item.book.title.compareTo(b.item.book.title, ignoreCase = true)
    }

    private fun extractNumbers(text: String): List<Double> =
        NUMBER_TOKEN_REGEX.findAll(text).mapNotNull { it.value.toDoubleOrNull() }.toList()

    private fun cleanSeriesTitle(raw: String): String =
        raw.replace('_', ' ')
            .replace(MULTI_SPACE_REGEX, " ")
            .trim(' ', '-', '–', '—', ':', '|', '•', '.', ',')

    private fun cleanChapterLabel(raw: String): String =
        raw.replace('_', ' ')
            .replace(MULTI_SPACE_REGEX, " ")
            .trim(' ', '-', '–', '—', ':', '|', '•')

    private fun normalizeSeriesKey(title: String): String =
        title.lowercase()
            .replace(NON_ALNUM_REGEX, " ")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
}
