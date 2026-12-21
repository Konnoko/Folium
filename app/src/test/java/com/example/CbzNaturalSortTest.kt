package com.example

import com.example.reader.CbzEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CbzNaturalSortTest {

    @Test
    fun naturalSort_ordersNumericPagesCorrectly() {
        val pages = listOf("page_10.jpg", "page_2.jpg", "page_1.jpg", "page_20.jpg", "page_3.png")
        val sorted = pages.sortedWith { a, b -> CbzEngine.naturalCompare(a, b) }
        assertEquals(
            listOf("page_1.jpg", "page_2.jpg", "page_3.png", "page_10.jpg", "page_20.jpg"),
            sorted
        )
    }

    @Test
    fun naturalSort_handlesZeroPaddedAndSubfolders() {
        val entries = listOf(
            "ch2/010.webp",
            "ch1/002.jpg",
            "ch1/001.jpg",
            "ch10/001.jpg",
            "ch2/009.webp"
        )
        val sorted = entries.sortedWith { a, b -> CbzEngine.naturalCompare(a, b) }
        assertEquals(
            listOf(
                "ch1/001.jpg",
                "ch1/002.jpg",
                "ch2/009.webp",
                "ch2/010.webp",
                "ch10/001.jpg"
            ),
            sorted
        )
    }

    @Test
    fun naturalSort_caseInsensitiveAndDeterministicTieBreak() {
        assertTrue(CbzEngine.naturalCompare("Page_1.jpg", "page_01.jpg") < 0)
        assertEquals(0, CbzEngine.naturalCompare("Page_01.jpg", "page_01.JPG"))
    }
}
