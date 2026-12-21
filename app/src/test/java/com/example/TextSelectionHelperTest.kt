package com.example

import com.example.data.model.ReaderPreferences
import com.example.data.model.ReadingTheme
import com.example.reader.ActiveTextSelection
import com.example.reader.SelectionGranularity
import com.example.reader.TextSelectionHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TextSelectionHelperTest {

    @Test
    fun `expand and shrink left and right adjust word boundaries cleanly`() {
        val text = "Una lectura tranquila ilumina."
        val start = text.indexOf("tranquila")
        val end = start + "tranquila".length - 1
        val singleWord = start..end

        assertTrue(TextSelectionHelper.canExpandLeft(text, singleWord))
        assertTrue(TextSelectionHelper.canExpandRight(text, singleWord))
        assertFalse(TextSelectionHelper.canShrinkLeft(text, singleWord))
        assertFalse(TextSelectionHelper.canShrinkRight(text, singleWord))

        val expandedLeft = TextSelectionHelper.expandByOneWordLeft(text, singleWord)
        assertEquals("lectura tranquila", text.substring(expandedLeft))
        assertTrue(TextSelectionHelper.canShrinkLeft(text, expandedLeft))
        assertTrue(TextSelectionHelper.canShrinkRight(text, expandedLeft))

        val expandedBoth = TextSelectionHelper.expandByOneWordRight(text, expandedLeft)
        assertEquals("lectura tranquila ilumina", text.substring(expandedBoth))

        val shrunkLeft = TextSelectionHelper.shrinkByOneWordLeft(text, expandedBoth)
        assertEquals("tranquila ilumina", text.substring(shrunkLeft))

        val shrunkRight = TextSelectionHelper.shrinkByOneWordRight(text, shrunkLeft)
        assertEquals("tranquila", text.substring(shrunkRight))
    }

    @Test
    fun `boundary checks disable expansion at paragraph edges and handle punctuation`() {
        val text = "Inicio medio fin."
        val firstWord = 0..5
        assertFalse(TextSelectionHelper.canExpandLeft(text, firstWord))
        assertEquals(firstWord, TextSelectionHelper.expandByOneWordLeft(text, firstWord))

        val fullSentence = 0..text.lastIndex
        assertFalse(TextSelectionHelper.canExpandLeft(text, fullSentence))
        assertFalse(TextSelectionHelper.canExpandRight(text, fullSentence))
        assertTrue(TextSelectionHelper.canShrinkLeft(text, fullSentence))
        assertTrue(TextSelectionHelper.canShrinkRight(text, fullSentence))

        val withoutLastWord = TextSelectionHelper.shrinkByOneWordRight(text, fullSentence)
        assertEquals("Inicio medio", text.substring(withoutLastWord))

        val selection = ActiveTextSelection(
            blockIndex = 0,
            fullBlockText = text,
            range = fullSentence,
            granularity = SelectionGranularity.SENTENCE
        )
        assertEquals(3, selection.wordCount)
    }

    @Test
    fun `reading theme defaults to white and supports black and amoled`() {
        assertEquals(ReadingTheme.WHITE, ReaderPreferences().readingTheme)
        assertEquals(ReadingTheme.WHITE, ReadingTheme.fromId("unknown"))
        assertEquals(ReadingTheme.BLACK, ReadingTheme.fromId("black"))
        assertEquals(ReadingTheme.AMOLED, ReadingTheme.fromId("amoled"))

        assertFalse(ReadingTheme.WHITE.isDark)
        assertTrue(ReadingTheme.BLACK.isDark)
        assertTrue(ReadingTheme.AMOLED.isDark)
    }
}
