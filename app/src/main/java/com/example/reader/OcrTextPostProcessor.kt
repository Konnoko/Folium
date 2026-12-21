package com.example.reader

/**
 * Pure-Kotlin confidence filtering, scoring, and post-processing for comic/manga OCR output.
 * Kept free of Android/Compose dependencies for fast JVM unit testing.
 */
object OcrTextPostProcessor {

    const val MIN_ELEMENT_CONFIDENCE = 0.35f
    const val MIN_LINE_CONFIDENCE = 0.30f

    data class RecognizedElement(
        val text: String,
        val confidence: Float?
    )

    data class RecognizedLine(
        val text: String,
        val confidence: Float?,
        val elements: List<RecognizedElement> = emptyList()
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

    /**
     * Filters out very-low-confidence background-noise words/lines that ML Kit hallucinates
     * from manga hatching, screentones, and borders.
     */
    fun filterConfidentBlocks(candidate: RecognizedCandidate): List<List<String>> {
        return candidate.blocks.mapNotNull { blockLines ->
            val keptLines = blockLines.mapNotNull { line ->
                val lineConf = line.confidence?.takeIf { it in 0f..1f }
                if (lineConf != null && lineConf < MIN_LINE_CONFIDENCE) {
                    return@mapNotNull null
                }

                val filteredLineText = if (line.elements.isNotEmpty()) {
                    val keptElements = line.elements.filter { el ->
                        val t = el.text.trim()
                        if (t.isEmpty()) return@filter false
                        val elConf = el.confidence?.takeIf { it in 0f..1f }
                        // Drop pure-symbol noise or very low-confidence phantom tokens
                        val hasAlnum = t.any { it.isLetterOrDigit() }
                        if (!hasAlnum && t !in setOf("?", "!", "...", "…", "-", "—")) return@filter false
                        if (elConf != null && elConf < MIN_ELEMENT_CONFIDENCE) return@filter false
                        true
                    }
                    keptElements.joinToString(" ") { it.text.trim() }
                } else {
                    line.text.trim()
                }

                filteredLineText.takeIf { it.isNotBlank() }
            }
            keptLines.takeIf { it.isNotEmpty() }
        }
    }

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

        text = hyphenBreakRegex.replace(text) { m -> "${m.groupValues[1]}${m.groupValues[2]}" }

        text = text.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(" ")

        text = standalonePipeRegex.replace(text, "I")
        text = midWordZeroRegex.replace(text) { m -> "${m.groupValues[1]}O${m.groupValues[2]}" }
        text = midWordPipeOrOneRegex.replace(text) { m -> "${m.groupValues[1]}I${m.groupValues[2]}" }
        text = midWordFiveRegex.replace(text) { m -> "${m.groupValues[1]}S${m.groupValues[2]}" }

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

        text = spaceBeforePunctRegex.replace(text, "$1")
        text = multiSpaceRegex.replace(text, " ")

        return text.trim()
    }

    /**
     * Confidence-first scorer: favors faithful, high-confidence readings over noisy passes
     * that hallucinate extra letters from artwork grain.
     */
    fun scoreCandidate(candidate: RecognizedCandidate): Float {
        val filteredBlocks = filterConfidentBlocks(candidate)
        val filteredText = formatAndClean(filteredBlocks)
        if (filteredText.isEmpty()) return -100f

        val keptLines = candidate.blocks.flatten().filter { line ->
            val c = line.confidence?.takeIf { it in 0f..1f }
            line.text.isNotBlank() && (c == null || c >= MIN_LINE_CONFIDENCE)
        }
        val confValues = keptLines.flatMap { line ->
            if (line.elements.isNotEmpty()) {
                line.elements.mapNotNull { it.confidence?.takeIf { c -> c in 0f..1f && c >= MIN_ELEMENT_CONFIDENCE } }
            } else {
                listOfNotNull(line.confidence?.takeIf { c -> c in 0f..1f })
            }
        }
        val avgConf = if (confValues.isNotEmpty()) confValues.average().toFloat() else 0.55f

        // Count how many low-confidence garbage elements were emitted (penalizes noisy passes)
        val rejectedGarbageCount = candidate.blocks.flatten().sumOf { line ->
            line.elements.count { el ->
                val c = el.confidence?.takeIf { it in 0f..1f }
                c != null && c < MIN_ELEMENT_CONFIDENCE
            }
        }

        val tokens = filteredText.split(Regex("\\s+")).filter { it.isNotBlank() }
        val letterCount = filteredText.count { it.isLetter() }
        val digitCount = filteredText.count { it.isDigit() }
        val validPunctCount = filteredText.count { it in ".,!?'\"-;:()…" }
        val noiseCount = filteredText.length - letterCount - digitCount - validPunctCount - filteredText.count { it.isWhitespace() }

        val suspiciousMixedWords = tokens.count { tok ->
            tok.any { it.isLetter() } && tok.any { it.isDigit() }
        }
        val singleJunkLetters = tokens.count { tok ->
            tok.length == 1 && tok[0].isLetter() && tok !in setOf("I", "A", "i", "a")
        }

        // Confidence dominates so a noisy pass cannot win simply by hallucinating more characters
        var score = avgConf * 100f
        score += (letterCount.coerceAtMost(140)) * 0.45f * avgConf
        score += (tokens.size.coerceAtMost(35)) * 1.2f * avgConf
        score += validPunctCount * 0.6f

        // Strong penalties for hallucinations and OCR noise
        score -= rejectedGarbageCount * 7f
        score -= suspiciousMixedWords * 16f
        score -= singleJunkLetters * 6f
        score -= noiseCount * 10f

        return score * candidate.passWeight
    }
}
