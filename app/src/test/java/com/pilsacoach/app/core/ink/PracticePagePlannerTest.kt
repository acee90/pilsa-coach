package com.pilsacoach.app.core.ink

import com.pilsacoach.app.core.curriculum.SessionCard
import com.pilsacoach.app.core.curriculum.WarmupPattern
import com.pilsacoach.app.core.database.PracticeCellSize
import com.pilsacoach.app.core.database.PracticeStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PracticePagePlannerTest {

    private val cards = listOf<SessionCard>(SessionCard.WarmupCard(listOf(WarmupPattern.CIRCLES))) +
        "달별몸값길솔".map { SessionCard.SingleCharCard(it.toString(), "") } +
        listOf(
            SessionCard.WordCard("바람"),
            SessionCard.WordCard("하늘빛"),
            SessionCard.SentenceCard("죽는 날까지 하늘을 우러러 한 점 부끄럼이 없기를 잎새에 이는 바람에도 나는 괴로워했다"),
        )

    /** 11인치 태블릿(2x): 1mm ≈ 10.8px. */
    private fun metrics(style: PracticeStyle, size: PracticeCellSize, w: Float = 1600f, h: Float = 2180f) =
        PageMetrics(style, w, h, size.cellMm * 10.8f, 2f)

    private fun forEachConfig(block: (PageMetrics) -> Unit) {
        for (style in PracticeStyle.entries) {
            for (size in PracticeCellSize.entries) {
                block(metrics(style, size))
                block(metrics(style, size, w = 1384f, h = 2200f))
                block(metrics(style, size, w = 1600f, h = 1700f))
                block(metrics(style, size, w = 720f, h = 1100f))
            }
        }
    }

    private fun pages(m: PageMetrics): List<PracticePage> = buildList {
        var i = 0
        while (i <= cards.lastIndex) {
            val page = PracticePagePlanner.pageFrom(cards, i, m)
            add(page)
            i = page.cardIndices.last + 1
        }
    }

    @Test
    fun `모든 스타일과 크기에서 카드가 빠짐없이 한 번씩 놓인다`() = forEachConfig { m ->
        assertEquals("$m", cards.indices.toList(), pages(m).flatMap { it.cardIndices })
    }

    @Test
    fun `칸은 화면 안에 있고 서로 겹치지 않으며 번호가 고유하다`() = forEachConfig { m ->
        for (page in pages(m)) {
            assertEquals(page.slots.size, page.slots.map { it.index }.toSet().size)
            for (s in page.slots) {
                val r = s.rect
                assertTrue("$m $r", r.left >= -0.5f && r.right <= m.width + 0.5f)
                assertTrue("$m $r", r.top >= 0f && r.bottom <= m.height + 0.5f)
                assertEquals(s, CellSlotMapper.mapStrokeToSlot(r, page.slots))
            }
        }
    }

    @Test
    fun `모든 카드에 혼자 쓰는 칸이 있다`() = forEachConfig { m ->
        val independent = setOf(CellStage.BLANK, CellStage.WORD_CELL, CellStage.SENTENCE_CELL)
        for (page in pages(m).drop(1)) {
            for (card in page.cardIndices) {
                assertTrue("$m card=$card", page.slots.any { it.cardIndex == card && it.cellStage in independent })
            }
        }
    }

    @Test
    fun `태블릿에서는 고른 실제 크기를 그대로 쓴다`() {
        for (style in PracticeStyle.entries) {
            for (size in PracticeCellSize.entries) {
                val m = metrics(style, size)
                pages(m).forEach { assertEquals("$style $size", m.cellSize, it.cellSize, 0.01f) }
            }
        }
    }

    @Test
    fun `연습장은 글자 여섯 개를 한 장에 모은다`() {
        val page = PracticePagePlanner.pageFrom(cards, 1, metrics(PracticeStyle.WORKBOOK, PracticeCellSize.MEDIUM))
        assertEquals(1..6, page.cardIndices)
        assertTrue(page.blocks.all { it.modelRect != null })
    }

    @Test
    fun `이전 장으로 갔다가 다음으로 가면 같은 자리로 돌아온다`() = forEachConfig { m ->
        val starts = pages(m).map { it.cardIndices.first }
        assertNull(PracticePagePlanner.previousPageStart(cards, 0, m))
        starts.zipWithNext { prev, next ->
            assertEquals("$m", prev, PracticePagePlanner.previousPageStart(cards, next, m))
        }
    }
}
