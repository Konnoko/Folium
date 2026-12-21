package com.example

import com.example.reader.OcrTextPostProcessor
import com.example.reader.OcrTextPostProcessor.RecognizedCandidate
import com.example.reader.OcrTextPostProcessor.RecognizedLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrTextPostProcessorTest {

    @Test
    fun cleanMangaOcrText_fixesTrailingQuestionMarkMisreadAsDigit() {
        val raw = "WHAT\nABOUT\nWITCHES2\nIS IT THE\nSAME FOR\nTHEM7"
        assertEquals(
            "WHAT ABOUT WITCHES? IS IT THE SAME FOR THEM?",
            OcrTextPostProcessor.cleanMangaOcrText(raw)
        )
    }

    @Test
    fun cleanMangaOcrText_preservesGenuineNumbersAndVolumeLabels() {
        assertEquals("VOL2 CH3 2026 B2", OcrTextPostProcessor.cleanMangaOcrText("VOL2 CH3 2026 B2"))
    }

    @Test
    fun cleanMangaOcrText_fixesMidWordDigitsAndHyphenBreaks() {
        val raw = "TH1S W0RLD IS\nW|THOUT FA5T SOME-\nTHING"
        assertEquals(
            "THIS WORLD IS WITHOUT FAST SOMETHING",
            OcrTextPostProcessor.cleanMangaOcrText(raw)
        )
    }

    @Test
    fun scoreCandidate_prefersCompleteCleanBubbleOverNoisyPartialReading() {
        val noisy = RecognizedCandidate(
            blocks = listOf(
                listOf(
                    RecognizedLine("WHAT", 0.90f),
                    RecognizedLine("ABOUT", 0.88f),
                    RecognizedLine("VITGHES2", 0.42f)
                ),
                listOf(
                    RecognizedLine("SAMEIEOR", 0.38f),
                    RecognizedLine("THEM?", 0.85f)
                )
            ),
            rawText = "WHAT ABOUT VITGHES2 SAMEIEOR THEM?",
            passWeight = 1.0f
        )

        val clean = RecognizedCandidate(
            blocks = listOf(
                listOf(
                    RecognizedLine("WHAT ABOUT", 0.94f),
                    RecognizedLine("WITCHES?", 0.92f),
                    RecognizedLine("IS IT THE", 0.95f),
                    RecognizedLine("SAME FOR THEM?", 0.94f)
                )
            ),
            rawText = "WHAT ABOUT WITCHES? IS IT THE SAME FOR THEM?",
            passWeight = 1.08f
        )

        assertTrue(
            OcrTextPostProcessor.scoreCandidate(clean) > OcrTextPostProcessor.scoreCandidate(noisy)
        )
    }
}
