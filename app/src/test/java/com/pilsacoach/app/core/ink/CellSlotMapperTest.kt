package com.pilsacoach.app.core.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CellSlotMapperTest {

    @Test
    fun singleChar3CellCreatesGuideFadeBlankInOrder() {
        val slots = CellLayoutCalculator.computeSingleChar3Cell(
            targetChar = '능',
            canvasWidth = 720f,
            canvasHeight = 300f,
            gapPx = 16f,
        )
        assertEquals(3, slots.size)
        assertEquals(CellStage.GUIDE, slots[0].cellStage)
        assertEquals(CellStage.FADE, slots[1].cellStage)
        assertEquals(CellStage.BLANK, slots[2].cellStage)
        assertEquals(slots[0].rect.width, slots[1].rect.width, 0.01f)
        assertTrue(slots[0].rect.right < slots[1].rect.left)
        assertTrue(slots[1].rect.right < slots[2].rect.left)
    }

    @Test
    fun mapStrokeUsesCenterPointFirstAndMaxOverlapOnBoundary() {
        val slots = CellLayoutCalculator.computeSingleChar3Cell(
            targetChar = '가',
            canvasWidth = 720f,
            canvasHeight = 300f,
            gapPx = 20f,
        )
        val insideSecond = CellRect(
            slots[1].rect.left + 10f,
            slots[1].rect.top + 10f,
            slots[1].rect.right - 10f,
            slots[1].rect.bottom - 10f,
        )
        assertEquals(1, CellSlotMapper.mapStrokeToSlot(insideSecond, slots)?.index)

        // 중심점은 0번과 1번 사이 갭에 있지만 겹침 면적은 1번이 훨씬 크다.
        val gapX = (slots[0].rect.right + slots[1].rect.left) * 0.5f
        val spanning = CellRect(
            left = slots[0].rect.right - 5f,
            top = slots[0].rect.top + 20f,
            right = slots[1].rect.left + 60f,
            bottom = slots[0].rect.top + 80f,
        )
        assertTrue(spanning.centerX > slots[0].rect.right)
        assertTrue(gapX in spanning.left..spanning.right)
        assertEquals(1, CellSlotMapper.mapStrokeToSlot(spanning, slots)?.index)
    }

    @Test
    fun sentenceLayoutSkipsWhitespaceSlotsDuringMapping() {
        val slots = CellLayoutCalculator.computeSentenceLayout(
            sentence = "가 나 다",
            canvasWidth = 720f,
            canvasHeight = 200f,
            maxCols = 9,
            rowGapPx = 16f,
        )
        val spaceSlot = slots.first { it.targetChar == ' ' }
        val hit = CellSlotMapper.mapStrokeToSlot(spaceSlot.rect, slots)
        assertNull("Whitespace slot must not receive mapped strokes", hit)

        val gaSlot = slots.first { it.targetChar == '가' }
        val gaHit = CellSlotMapper.mapStrokeToSlot(gaSlot.rect, slots)
        assertNotNull(gaHit)
        assertEquals('가', gaHit?.targetChar)
    }

    @Test
    fun wrapSentencePrefersWordBoundariesAndSplitsLongWords() {
        val wrapped = CellLayoutCalculator.wrapSentence("별 헤는 밤에 마음을 적다", maxCols = 9)
        assertEquals(listOf("별 헤는 밤에", "마음을 적다"), wrapped)

        val splitLong = CellLayoutCalculator.wrapSentence("가나다라마바사아자차카", maxCols = 8)
        assertEquals(listOf("가나다라마바사아", "자차카"), splitLong)
    }
}
