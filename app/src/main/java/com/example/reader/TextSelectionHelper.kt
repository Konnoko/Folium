package com.example.reader

import kotlin.math.max
import kotlin.math.min

enum class SelectionGranularity {
    WORD,
    SENTENCE,
    CUSTOM
}

data class ActiveTextSelection(
    val blockIndex: Int,
    val fullBlockText: String,
    val range: IntRange,
    val granularity: SelectionGranularity
) {
    val selectedText: String
        get() {
            if (fullBlockText.isEmpty()) return ""
            val safeStart = range.first.coerceIn(0, fullBlockText.length)
            val safeEnd = (range.last + 1).coerceIn(safeStart, fullBlockText.length)
            return fullBlockText.substring(safeStart, safeEnd).trim()
        }

    val wordCount: Int
        get() = TextSelectionHelper.countWords(selectedText)
}

object TextSelectionHelper {

    private val WHITESPACE_REGEX = Regex("\\s+")

    private fun isWordChar(ch: Char): Boolean {
        return ch.isLetterOrDigit() || ch == '\'' || ch == '’' || ch == '-'
    }

    fun countWords(selectedText: String): Int {
        val trimmed = selectedText.trim()
        if (trimmed.isEmpty()) return 0
        return trimmed.split(WHITESPACE_REGEX).count { token ->
            token.any { isWordChar(it) }
        }.let { if (it == 0) 1 else it }
    }

    fun extractWordRange(text: String, offset: Int): IntRange? {
        if (text.isEmpty()) return null
        var idx = offset.coerceIn(0, text.lastIndex)

        if (!isWordChar(text[idx])) {
            // Look nearby within 2 characters for a word
            val candidates = listOf(idx - 1, idx + 1, idx - 2, idx + 2)
            val found = candidates.firstOrNull { it in text.indices && isWordChar(text[it]) }
                ?: return null
            idx = found
        }

        var start = idx
        while (start > 0 && isWordChar(text[start - 1])) {
            start--
        }
        var end = idx
        while (end < text.lastIndex && isWordChar(text[end + 1])) {
            end++
        }
        return start..end
    }

    fun extractSentenceRange(text: String, offset: Int): IntRange? {
        if (text.isEmpty()) return null
        val idx = offset.coerceIn(0, text.lastIndex)

        var start = idx
        while (start > 0) {
            val prev = text[start - 1]
            if (prev == '\n') break
            if (prev == '.' || prev == '!' || prev == '?' || prev == '…') {
                // Avoid splitting inside decimal numbers like 3.14
                val beforeDot = if (start >= 2) text[start - 2] else ' '
                val afterDot = if (start < text.length) text[start] else ' '
                if (prev == '.' && beforeDot.isDigit() && afterDot.isDigit()) {
                    start--
                    continue
                }
                break
            }
            start--
        }
        while (start < text.length && text[start].isWhitespace()) {
            start++
        }

        var end = idx
        while (end < text.lastIndex) {
            val curr = text[end]
            if (curr == '\n') {
                end--
                break
            }
            if (curr == '.' || curr == '!' || curr == '?' || curr == '…') {
                val beforeDot = if (end > 0) text[end - 1] else ' '
                val afterDot = if (end < text.lastIndex) text[end + 1] else ' '
                if (curr == '.' && beforeDot.isDigit() && afterDot.isDigit()) {
                    end++
                    continue
                }
                // Include closing quote or parenthesis if immediately following punctuation
                while (end < text.lastIndex && text[end + 1] in charArrayOf('"', '”', '’', ')', ']')) {
                    end++
                }
                break
            }
            end++
        }

        val safeStart = min(start, end).coerceIn(0, text.lastIndex)
        val safeEnd = max(start, end).coerceIn(safeStart, text.lastIndex)
        return safeStart..safeEnd
    }

    fun expandByOneWordLeft(text: String, range: IntRange): IntRange {
        if (text.isEmpty() || range.isEmpty()) return range
        val safeStart = range.first.coerceIn(0, text.lastIndex)
        val safeEnd = range.last.coerceIn(safeStart, text.lastIndex)
        var cursor = safeStart - 1
        while (cursor >= 0 && !isWordChar(text[cursor])) {
            cursor--
        }
        if (cursor < 0) return safeStart..safeEnd
        while (cursor > 0 && isWordChar(text[cursor - 1])) {
            cursor--
        }
        return cursor..safeEnd
    }

    fun expandByOneWordRight(text: String, range: IntRange): IntRange {
        if (text.isEmpty() || range.isEmpty()) return range
        val safeStart = range.first.coerceIn(0, text.lastIndex)
        val safeEnd = range.last.coerceIn(safeStart, text.lastIndex)
        var cursor = safeEnd + 1
        while (cursor < text.length && !isWordChar(text[cursor])) {
            cursor++
        }
        if (cursor >= text.length) return safeStart..safeEnd
        while (cursor < text.lastIndex && isWordChar(text[cursor + 1])) {
            cursor++
        }
        return safeStart..cursor
    }

    fun shrinkByOneWordLeft(text: String, range: IntRange): IntRange {
        if (text.isEmpty() || range.isEmpty()) return range
        val safeStart = range.first.coerceIn(0, text.lastIndex)
        val safeEnd = range.last.coerceIn(safeStart, text.lastIndex)
        var cursor = safeStart
        // Skip any leading punctuation/whitespace
        while (cursor <= safeEnd && !isWordChar(text[cursor])) {
            cursor++
        }
        // Skip the first word itself
        while (cursor <= safeEnd && isWordChar(text[cursor])) {
            cursor++
        }
        // Skip separators until the start of the second word
        while (cursor <= safeEnd && !isWordChar(text[cursor])) {
            cursor++
        }
        return if (cursor <= safeEnd) cursor..safeEnd else safeStart..safeEnd
    }

    fun shrinkByOneWordRight(text: String, range: IntRange): IntRange {
        if (text.isEmpty() || range.isEmpty()) return range
        val safeStart = range.first.coerceIn(0, text.lastIndex)
        val safeEnd = range.last.coerceIn(safeStart, text.lastIndex)
        var cursor = safeEnd
        // Skip any trailing punctuation/whitespace
        while (cursor >= safeStart && !isWordChar(text[cursor])) {
            cursor--
        }
        // Skip the last word itself
        while (cursor >= safeStart && isWordChar(text[cursor])) {
            cursor--
        }
        // Skip separators until the end of the previous word
        while (cursor >= safeStart && !isWordChar(text[cursor])) {
            cursor--
        }
        return if (cursor >= safeStart) safeStart..cursor else safeStart..safeEnd
    }

    fun canExpandLeft(text: String, range: IntRange): Boolean {
        if (text.isEmpty() || range.isEmpty()) return false
        val safeStart = range.first.coerceIn(0, text.lastIndex)
        return expandByOneWordLeft(text, range).first < safeStart
    }

    fun canExpandRight(text: String, range: IntRange): Boolean {
        if (text.isEmpty() || range.isEmpty()) return false
        val safeStart = range.first.coerceIn(0, text.lastIndex)
        val safeEnd = range.last.coerceIn(safeStart, text.lastIndex)
        return expandByOneWordRight(text, range).last > safeEnd
    }

    fun canShrinkLeft(text: String, range: IntRange): Boolean {
        if (text.isEmpty() || range.isEmpty()) return false
        val safeStart = range.first.coerceIn(0, text.lastIndex)
        return shrinkByOneWordLeft(text, range).first > safeStart
    }

    fun canShrinkRight(text: String, range: IntRange): Boolean {
        if (text.isEmpty() || range.isEmpty()) return false
        val safeStart = range.first.coerceIn(0, text.lastIndex)
        val safeEnd = range.last.coerceIn(safeStart, text.lastIndex)
        return shrinkByOneWordRight(text, range).last < safeEnd
    }
}
