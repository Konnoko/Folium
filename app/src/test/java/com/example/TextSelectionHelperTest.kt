package com.example

import com.example.reader.TextSelectionHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class TextSelectionHelperTest {

    @Test
    fun extractWordAndSentence_handlesPunctuationAndDecimals() {
        val sample = "First sentence has 3.14 inside. Second sentence is here! Third?"
        val wordIdx = sample.indexOf("inside") + 2
        val wordRange = TextSelectionHelper.extractWordRange(sample, wordIdx)
        assertNotNull(wordRange)
        assertEquals("inside", sample.substring(wordRange!!.first, wordRange.last + 1))

        val sentenceRange = TextSelectionHelper.extractSentenceRange(sample, wordIdx)
        assertNotNull(sentenceRange)
        assertEquals(
            "First sentence has 3.14 inside.",
            sample.substring(sentenceRange!!.first, sentenceRange.last + 1)
        )
    }

    @Test
    fun expandLeftAndRight_growsWordByWord() {
        val sample = "Deep reading requires quiet focus."
        val wordIdx = sample.indexOf("requires") + 1
        val base = TextSelectionHelper.extractWordRange(sample, wordIdx)!!
        val withLeft = TextSelectionHelper.expandByOneWordLeft(sample, base)
        val withBoth = TextSelectionHelper.expandByOneWordRight(sample, withLeft)
        assertEquals("reading requires quiet", sample.substring(withBoth.first, withBoth.last + 1))
    }
}
