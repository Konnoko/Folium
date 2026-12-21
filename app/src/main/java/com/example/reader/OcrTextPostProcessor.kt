package com.example.reader

/**
 * Pure-Kotlin scoring and post-processing helpers for comic/manga OCR output.
 * Kept free of Android/Compose dependencies for fast JVM unit testing.
 */
object OcrTextPostProcessor {

    data class RecognizedLine(
        val text: String,
        val confidence: Float?
    )

    data class RecognizedCandidate(
        val blocks: List<List<RecognizedLine>>,
        val rawText: String,
        val passWeight: Float = 1.0f
    )

    private val numberPrefixExceptions = setOf(
        "VOL", "CH", "CHAP", "CHAPTER", "NO", "NUM", "PT", "PART", "EP", "SEC", "FIG", "VER"
    )

    private val trailingQuestionDigitRegex = Regex("""(?<![A-Za-z0-9])([A-Za-z]{3,})([27])(?=(?:\s|$|[.,!"')\]—-]))""")
    private val midWordZeroRegex = Regex("""\b([A-Z]+)0([A-Z]+)\b""")
    private val midWordPipeOrOneRegex = Regex("""\b([A-Z]+)[|1]([A-Z]+)\b""")
    private val midWordFiveRegex = Regex("""\b([A-Z]+)5([A-Z]+)\b""")
    private val hyphenBreakRegex = Regex("""([A-Za-z])-\s*\n\s*([A-Za-z])""")
    private val spaceBeforePunctRegex = Regex("""\s+([?!.,;:])""")
    private val multiSpaceRegex = Regex("""[ \t]{2,}""")
    private val standalonePipeRegex = Regex("""(?<=^|\s)\|(?=\s|$)""")

    fun formatAndClean(blocks: List<List<String>>, fallbackRaw: String = ""): String {
        val cleanedParagraphs = blocks.mapNotNull { lines ->
            val nonEmpty = lines.map { it.trim() }.filter { it.isNotEmpty() }
            if (nonEmpty.isEmpty()) return@mapNotNull null
            val joined = nonEmpty.joinToString("\n")
            cleanMangaOcrText(joined)
        }.filter { it.isNotBlank() }

        val merged = if (cleanedParagraphs.isNotEmpty()) {
            cleanedParagraphs.joinToString("\n\n")
        } else {
            cleanMangaOcrText(fallbackRaw)
        }
        return merged.trim()
    }

    /**
     * Cleans common comic/manga uppercase OCR mistakes and merges broken speech-bubble lines
     * so DeepL and Google Translate receive natural sentences.
     */
    fun cleanMangaOcrText(input: String): String {
        var text = input.trim()
        if (text.isEmpty()) return ""

        // Rejoin hyphenated word wraps across lines ("SOM-\nETHING" -> "SOMETHING")
        text = hyphenBreakRegex.replace(text) { m -> "${m.groupValues[1]}${m.groupValues[2]}" }

        // Join wrapped lines inside a single speech bubble paragraph into fluent text
        text = text.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(" ")

        // Replace standalone vertical bar misread for pronoun "I"
        text = standalonePipeRegex.replace(text, "I")

        // Fix digits stuck inside ALL-CAPS comic words (e.g., "W0RLD" -> "WORLD", "TH1S" -> "THIS")
        text = midWordZeroRegex.replace(text) { m -> "${m.groupValues[1]}O${m.groupValues[2]}" }
        text = midWordPipeOrOneRegex.replace(text) { m -> "${m.groupValues[1]}I${m.groupValues[2]}" }
        text = midWordFiveRegex.replace(text) { m -> "${m.groupValues[1]}S${m.groupValues[2]}" }

        // Fix trailing '?' frequently misread as '2' or '7' in uppercase manga fonts (e.g., "WITCHES2" -> "WITCHES?")
        text = trailingQuestionDigitRegex.replace(text) { m ->
            val word = m.groupValues[1]
            val upper = word.uppercase()
            val isAllUpper = word == upper && word.length >= 3
            if (isAllUpper && upper !in numberPrefixExceptions) {
                "$word?"
            } else {
                m.value
            }
        }

        // Normalize spacing around punctuation
        text = spaceBeforePunctRegex.replace(text, "$1")
        text = multiSpaceRegex.replace(text, " ")

        return text.trim()
    }

    /**
     * Scores an OCR pass candidate so the most complete, confident, and clean reading wins.
     */
    fun scoreCandidate(candidate: RecognizedCandidate): Float {
        val allLines = candidate.blocks.flatten().filter { it.text.isNotBlank() }
        val text = if (allLines.isNotEmpty()) {
            allLines.joinToString(" ") { it.text.trim() }
        } else {
            candidate.rawText.trim()
        }
        if (text.isEmpty()) return -100f

        val cleaned = cleanMangaOcrText(text)
        val tokens = cleaned.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return -100f

        var score = 0f

        // Confidence score contribution (if ML Kit provides per-line confidence)
        val confidences = allLines.mapNotNull { it.confidence?.takeIf { c -> c in 0f..1f } }
        val avgConf = if (confidences.isNotEmpty()) confidences.average().toFloat() else 0.55f

        val letterCount = cleaned.count { it.isLetter() }
        val digitCount = cleaned.count { it.isDigit() }
        val validPunctCount = cleaned.count { it in ".,!?'\"-;:()…" }
        val noiseCount = cleaned.length - letterCount - digitCount - validPunctCount - cleaned.count { it.isWhitespace() }

        // Reward genuine readable words and completeness (helps avoid dropping a whole line like "IS IT THE")
        val alphaWords = tokens.count { tok -> tok.count { it.isLetter() } >= 2 || tok == "I" || tok == "A" || tok == "i" || tok == "a" }
        val suspiciousMixedWords = tokens.count { tok ->
            val hasLetter = tok.any { it.isLetter() }
            val hasDigit = tok.any { it.isDigit() }
            hasLetter && hasDigit
        }
        val vowelsCount = cleaned.count { it.lowercaseChar() in "aeiouy" }
        val vowelRatio = if (letterCount > 0) vowelsCount.toFloat() / letterCount else 0f

        score += letterCount * (0.9f + avgConf * 0.9f)
        score += alphaWords * 4.5f
        score += validPunctCount * 0.8f
        score += avgConf * 18f

        // Mild vowel sanity boost for English/Latin comic dialogue
        if (letterCount >= 6) {
            if (vowelRatio in 0.22f..0.58f) score += 8f else if (vowelRatio < 0.14f) score -= 12f
        }

        // Penalize mixed alphanumeric garbage ("VITGHES2", "SAME1EOR") and weird symbols
        score -= suspiciousMixedWords * 8f
        score -= noiseCount * 6f
        score -= digitCount * 0.5f

        return score * candidate.passWeight
    }
}
