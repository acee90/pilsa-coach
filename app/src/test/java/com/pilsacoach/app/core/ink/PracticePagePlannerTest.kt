package com.pilsacoach.app.core.ink

import com.pilsacoach.app.core.curriculum.CharLayout
import com.pilsacoach.app.core.curriculum.SessionCard
import com.pilsacoach.app.core.curriculum.WarmupPattern
import com.pilsacoach.app.core.database.PracticeCellSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PracticePagePlannerTest {

    private fun char(text: String, layout: CharLayout = CharLayout.SHEET) =
        SessionCard.SingleCharCard(text, "", layout)

    private val cards = listOf<SessionCard>(SessionCard.WarmupCard(listOf(WarmupPattern.CIRCLES))) +
        "별몸값길".map { char(it.toString()) } +
        listOf(
            char("달", CharLayout.COMPARE),
            char("솔", CharLayout.STAGES),
            SessionCard.WordCard("바람"),
            SessionCard.WordCard("하늘빛"),
            SessionCard.SentenceCard("죽는 날까지 하늘을 우러러 한 점 부끄럼이 없기를 잎새에 이는 바람에도 나는 괴로워했다"),
        )

    /** 11인치 태블릿, 화면 분할, 작은 태블릿(모두 2x). 11인치에서 1mm ≈ 10.8px. */
    private val frames = listOf(
        PracticeFrame(1600, 2560, 2f),
        PracticeFrame(1200, 1920, 2f),
        PracticeFrame(1000, 2400, 2f),
    )
    private val tablet = frames.first()

    private fun forEachConfig(block: (PageMetrics) -> Unit) {
        for (frame in frames) for (size in PracticeCellSize.entries) block(frame.metrics(size, 10.8f))
    }

    private fun pages(m: PageMetrics, source: List<SessionCard> = cards): List<PracticePage> = buildList {
        var i = 0
        while (i <= source.lastIndex) {
            val page = PracticePagePlanner.pageFrom(source, i, m)
            add(page)
            i = page.cardIndices.last + 1
        }
    }

    private fun assertFits(page: PracticePage, m: PageMetrics) {
        val height = if (cards[page.cardIndices.first].usesComparePanel) m.height - m.compareHeight else m.height
        assertEquals(page.slots.size, page.slots.map { it.index }.toSet().size)
        for (s in page.slots) {
            val r = s.rect
            assertTrue("$m $r", r.left >= -0.5f && r.right <= m.width + 0.5f)
            assertTrue("$m $r", r.top >= 0f && r.bottom <= height + 0.5f)
            assertTrue(page.slots.all { it === s || it.rect.overlapArea(r) < 1f })
            assertTrue("칸이 노트 무늬 안에 있다", page.grids.any { g ->
                r.left >= g.left - 0.5f && r.right <= g.right + 0.5f && r.top >= g.top - 0.5f && r.bottom <= g.bottom + 0.5f
            })
        }
    }

    @Test
    fun `모든 화면과 크기에서 카드가 빠짐없이 한 번씩 놓인다`() = forEachConfig { m ->
        assertEquals("$m", cards.indices.toList(), pages(m).flatMap { it.cardIndices })
    }

    @Test
    fun `칸은 화면 안에 있고 서로 겹치지 않으며 번호가 고유하다`() = forEachConfig { m ->
        pages(m).forEach { assertFits(it, m) }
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
    fun `태블릿에서는 고른 실제 크기를 그대로 쓰고 글자 네 개를 한 장에 모은다`() {
        for (size in PracticeCellSize.entries) {
            val m = tablet.metrics(size, 10.8f)
            val all = pages(m)
            all.flatMap { it.slots }.forEach { assertEquals("$size", m.cellSize, it.rect.width, 0.01f) }
            assertEquals("$size", 1..4, all[1].cardIndices)
            assertTrue(all[1].blocks.all { it.modelRect != null })
        }
    }

    @Test
    fun `크게 비교와 단계별은 글자 하나만 놓는다`() {
        val all = pages(tablet.metrics(PracticeCellSize.MEDIUM, 10.8f))
        assertEquals(5..5, all[2].cardIndices)
        assertEquals(6..6, all[3].cardIndices)
        assertEquals(listOf("가이드 따라 쓰기", "옅은 가이드 보고 쓰기", "혼자 쓰기"), all[3].stageLabels.map { it.text })
    }

    @Test
    fun `이전 장으로 갔다가 다음으로 가면 같은 자리로 돌아온다`() = forEachConfig { m ->
        val starts = pages(m).map { it.cardIndices.first }
        assertNull(PracticePagePlanner.previousPageStart(cards, 0, m))
        starts.zipWithNext { prev, next ->
            assertEquals("$m", prev, PracticePagePlanner.previousPageStart(cards, next, m))
        }
    }

    @Test
    fun `쓰던 중에 크기를 바꾸면 쓴 칸은 그대로이고 남은 칸만 새 크기가 된다`() {
        for (frame in frames) for (from in PracticeCellSize.entries) for (to in PracticeCellSize.entries) {
            if (from == to) continue
            val old = frame.metrics(from, 10.8f)
            val new = frame.metrics(to, 10.8f)
            for (page in pages(old).drop(1)) {
                for (count in listOf(1, page.slots.size / 3, page.slots.size)) {
                    val written = page.slots.take(count.coerceAtLeast(1)).map { it.index }.toSet()
                    val resized = PracticePagePlanner.resizeUnwritten(cards, page, written, new)
                    val label = "$from→$to ${page.cardIndices} $count"
                    assertFits(resized, new)
                    for (slot in page.slots.filter { it.index in written }) {
                        assertEquals(label, slot, resized.slots.first { it.index == slot.index })
                    }
                    assertEquals(label, page.cardIndices.first, resized.cardIndices.first)
                    // 새로 생긴 칸은 옛 번호를 다시 쓰지 않는다.
                    val oldByIndex = page.slots.associateBy { it.index }
                    resized.slots.forEach { s -> oldByIndex[s.index]?.let { assertEquals(label, it, s) } }
                    for (card in resized.cardIndices) assertTrue(label, resized.slots.any { it.cardIndex == card })
                }
            }
        }
    }

    @Test
    fun `아직 쓰지 않았으면 크기를 바꿀 때 장 전체를 새로 만든다`() {
        val page = PracticePagePlanner.pageFrom(cards, 1, tablet.metrics(PracticeCellSize.SMALL, 10.8f))
        val large = tablet.metrics(PracticeCellSize.LARGE, 10.8f)
        assertEquals(
            PracticePagePlanner.pageFrom(cards, 1, large),
            PracticePagePlanner.resizeUnwritten(cards, page, emptySet(), large),
        )
    }
}
