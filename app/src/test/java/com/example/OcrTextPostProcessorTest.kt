package com.example

import com.example.reader.OcrTextPostProcessor
import com.example.reader.OcrTextPostProcessor.RecognizedCandidate
import com.example.reader.OcrTextPostProcessor.RecognizedElement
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
    fun filterConfidentBlocks_dropsLowConfidenceHallucinatedElements() {
        val candidate = RecognizedCandidate(
            blocks = listOf(
                listOf(
                    RecognizedLine(
                        text = "WHAT ~x ABOUT",
                        confidence = 0.85f,
                        elements = listOf(
                            RecognizedElement("WHAT", 0.94f),
                            RecognizedElement("~x", 0.19f),
                            RecognizedElement("ABOUT", 0.92f)
                        )
                    ),
                    RecognizedLine(
                        text = "IIIll1",
                        confidence = 0.18f
                    )
                )
            ),
            rawText = "WHAT ~x ABOUT IIIll1"
        )

        val cleaned = OcrTextPostProcessor.formatAndClean(
            OcrTextPostProcessor.filterConfidentBlocks(candidate)
        )
        assertEquals("WHAT ABOUT", cleaned)
    }

    @Test
    fun scoreCandidate_prefersFaithfulHighConfidenceOverLongerHallucinatedPass() {
        val hallucinatedLong = RecognizedCandidate(
            blocks = listOf(
                listOf(
                    RecognizedLine(
                        text = "WHAT l ABOUT VITGHES2 l l SAMEIEOR THEM?",
                        confidence = 0.56f,
                        elements = listOf(
                            RecognizedElement("WHAT", 0.86f),
                            RecognizedElement("l", 0.22f),
                            RecognizedElement("ABOUT", 0.84f),
                            RecognizedElement("VITGHES2", 0.41f),
                            RecognizedElement("l", 0.15f),
                            RecognizedElement("SAMEIEOR", 0.39f),
                            RecognizedElement("THEM?", 0.82f)
                        )
                    )
                )
            ),
            rawText = "WHAT l ABOUT VITGHES2 l l SAMEIEOR THEM?",
            passWeight = 1.0f
        )

        val clean = RecognizedCandidate(
            blocks = listOf(
                listOf(
                    RecognizedLine(
                        text = "WHAT ABOUT WITCHES?",
                        confidence = 0.92f,
                        elements = listOf(
                            RecognizedElement("WHAT", 0.94f),
                            RecognizedElement("ABOUT", 0.92f),
                            RecognizedElement("WITCHES?", 0.91f)
                        )
                    ),
                    RecognizedLine(
                        text = "IS IT THE SAME FOR THEM?",
                        confidence = 0.94f,
                        elements = listOf(
                            RecognizedElement("IS", 0.95f),
                            RecognizedElement("IT", 0.95f),
                            RecognizedElement("THE", 0.94f),
                            RecognizedElement("SAME", 0.93f),
                            RecognizedElement("FOR", 0.93f),
                            RecognizedElement("THEM?", 0.92f)
                        )
                    )
                )
            ),
            rawText = "WHAT ABOUT WITCHES? IS IT THE SAME FOR THEM?",
            passWeight = 1.12f
        )

        assertTrue(
            OcrTextPostProcessor.scoreCandidate(clean) > OcrTextPostProcessor.scoreCandidate(hallucinatedLong)
        )
    }
}
