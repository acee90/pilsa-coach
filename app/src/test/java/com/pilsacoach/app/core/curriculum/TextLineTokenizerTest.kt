package com.pilsacoach.app.core.curriculum

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TextLineTokenizerTest {

    @Test
    fun wrapsLinesWithinMaxColumns() {
        val lines = TextLineTokenizer.wrapLines("하늘을 우러러 한 점 부끄럼이 없기를 잎새에 이는 바람에도 나는 괴로워했다", maxCols = 9)
        assertTrue(lines.size >= 4)
        for (line in lines) {
            assertTrue("Line exceeded maxCols: '$line' (${line.length})", line.length <= 9)
        }
    }

    @Test
    fun clampsColsTo8Through10() {
        val tooSmall = TextLineTokenizer.wrapLines("가나다라마바사아자차", maxCols = 3)
        assertEquals(listOf("가나다라마바사아", "자차"), tooSmall)

        val tooLarge = TextLineTokenizer.wrapLines("가나다라마바사아자차카타", maxCols = 20)
        assertEquals(listOf("가나다라마바사아자차", "카타"), tooLarge)
    }

    @Test
    fun splitsLongWordWithoutSpacesIntoChunks() {
        val lines = TextLineTokenizer.wrapLines("가나다라마바사아자차카타파하", maxCols = 8)
        assertEquals(listOf("가나다라마바사아", "자차카타파하"), lines)
    }

    @Test
    fun attachesStandalonePunctuationToPreviousLine() {
        val punct = setOf(',', '.', '!', '?', '·', ';', ':')
        val lines = TextLineTokenizer.wrapLines("가나다라마바사아자 , 차카타파하 !", maxCols = 9)
        assertTrue(lines.size >= 2)
        assertTrue("Expected comma attached to line 0, got: $lines", lines[0].endsWith(","))
        for (i in 1 until lines.size) {
            val first = lines[i].firstOrNull()
            assertFalse("Orphan punctuation at start of line $i: $lines", first != null && first in punct)
        }
    }

    @Test
    fun splitIntoSentenceCardsGroupsThreeRowsPerCard() {
        val text = "첫째줄입니다\n둘째줄입니다\n셋째줄입니다\n넷째줄입니다\n다섯째줄"
        val cards = TextLineTokenizer.splitIntoSentenceCards(
            rawText = text,
            source = "테스트",
            maxCols = 9,
            maxRowsPerCard = 3,
        )
        assertEquals(2, cards.size)
        assertEquals("첫째줄입니다 둘째줄입니다 셋째줄입니다", cards[0].text)
        assertEquals("넷째줄입니다 다섯째줄", cards[1].text)
        assertEquals("테스트", cards[0].source)
    }

    @Test
    fun emptyOrBlankTextReturnsEmptyList() {
        assertTrue(TextLineTokenizer.wrapLines("   \n\t  ").isEmpty())
        assertTrue(TextLineTokenizer.splitIntoSentenceCards("").isEmpty())
    }
}
