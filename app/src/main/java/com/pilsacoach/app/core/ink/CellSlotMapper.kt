package com.pilsacoach.app.core.ink

enum class CellStage(val label: String) {
    GUIDE("① 가이드"),
    FADE("② 페이드"),
    BLANK("③ 빈 칸"),
    WORD_CELL("단어"),
    SENTENCE_CELL("문장"),
}

data class CellSlot(
    val index: Int,
    val row: Int,
    val col: Int,
    val targetChar: Char,
    val cellStage: CellStage,
    val rect: CellRect,
    /** 여러 카드를 한 장에 배치할 때 이 칸이 속한 세션 카드 위치. */
    val cardIndex: Int = 0,
    /** 가이드 글자 불투명도 배율. 0이면 가이드를 그리지 않는다. */
    val guideAlpha: Float = if (cellStage == CellStage.BLANK) 0f else 1f,
    /** true면 칸 테두리 대신 줄노트 선([RuledRow]) 위에 놓인다. */
    val isRuled: Boolean = false,
) {
    val isWritable: Boolean get() = !targetChar.isWhitespace()
}

/**
 * 단어·문장·3칸 고정 그리드에서 각 획의 바운딩 박스를 결정론적으로 대상 글자 슬롯에 매핑한다.
 */
object CellSlotMapper {

    /**
     * 1차: 바운딩 박스 중심점 (cx, cy)가 포함된 비공백 슬롯 선택
     * 2차: 중심점이 여백/경계에 있을 때 겹침 면적(overlapArea)이 가장 큰 비공백 슬롯 선택
     */
    fun mapStrokeToSlot(strokeBounds: CellRect, slots: List<CellSlot>): CellSlot? {
        val writable = slots.filter { it.isWritable }
        if (writable.isEmpty()) return null

        val cx = strokeBounds.centerX
        val cy = strokeBounds.centerY

        writable.firstOrNull { it.rect.contains(cx, cy) }?.let { return it }

        var bestSlot: CellSlot? = null
        var bestOverlap = 0f
        for (slot in writable) {
            val overlap = slot.rect.overlapArea(strokeBounds)
            if (overlap > bestOverlap) {
                bestOverlap = overlap
                bestSlot = slot
            }
        }
        return bestSlot
    }

    /** 포인터 좌표(예: 첫 터치)가 속한 비공백 슬롯을 찾는다. */
    fun findSlotAt(x: Float, y: Float, slots: List<CellSlot>): CellSlot? =
        slots.firstOrNull { it.isWritable && it.rect.contains(x, y) }
}

/**
 * 세로(Portrait) 화면 캔버스 크기에 맞춰 모드별 [CellSlot] 배치를 계산하는 순수 Kotlin 유틸.
 */
object CellLayoutCalculator {

    const val MIN_SENTENCE_COLS = 8
    const val MAX_SENTENCE_COLS = 10

    /**
     * 한 글자 집중 모드: 가로 3칸 연속 배치 (① 가이드 → ② 페이드 → ③ 빈 칸).
     */
    fun computeSingleChar3Cell(
        targetChar: Char,
        canvasWidth: Float,
        canvasHeight: Float,
        gapPx: Float,
        horizontalPaddingPx: Float = 0f,
    ): List<CellSlot> {
        val usableW = (canvasWidth - horizontalPaddingPx * 2f - gapPx * 2f).coerceAtLeast(3f)
        val cellSize = minOf(usableW / 3f, canvasHeight)
        val totalW = cellSize * 3f + gapPx * 2f
        val startX = (canvasWidth - totalW) * 0.5f
        val startY = (canvasHeight - cellSize) * 0.5f

        val stages = listOf(CellStage.GUIDE, CellStage.FADE, CellStage.BLANK)
        return stages.mapIndexed { index, stage ->
            val left = startX + index * (cellSize + gapPx)
            CellSlot(
                index = index,
                row = 0,
                col = index,
                targetChar = targetChar,
                cellStage = stage,
                rect = CellRect(left, startY, left + cellSize, startY + cellSize),
            )
        }
    }

    /**
     * 단어 모드: 2~5글자 단어를 행 중앙에 고정 정사각 칸으로 배치한다.
     */
    fun computeWordLayout(
        word: String,
        canvasWidth: Float,
        canvasHeight: Float,
        gapPx: Float,
        horizontalPaddingPx: Float = 0f,
    ): List<CellSlot> {
        val trimmed = word.trim()
        if (trimmed.isEmpty()) return emptyList()
        val count = trimmed.length
        val usableW = (canvasWidth - horizontalPaddingPx * 2f - gapPx * (count - 1).coerceAtLeast(0)).coerceAtLeast(1f)
        val maxCellByWidth = usableW / count
        val cellSize = minOf(maxCellByWidth, canvasHeight, usableW / 3.5f)
        val totalW = cellSize * count + gapPx * (count - 1).coerceAtLeast(0)
        val startX = (canvasWidth - totalW) * 0.5f
        val startY = (canvasHeight - cellSize) * 0.5f

        return trimmed.mapIndexed { index, ch ->
            val left = startX + index * (cellSize + gapPx)
            CellSlot(
                index = index,
                row = 0,
                col = index,
                targetChar = ch,
                cellStage = CellStage.WORD_CELL,
                rect = CellRect(left, startY, left + cellSize, startY + cellSize),
            )
        }
    }

    /**
     * 문장 모드: 한 줄 8~10칸 고정 그리드(어절 단위 줄바꿈 우선).
     * 공백 문자도 슬롯은 유지하되 [CellSlot.isWritable]이 false가 되어 채점·매핑에서 제외된다.
     */
    fun computeSentenceLayout(
        sentence: String,
        canvasWidth: Float,
        canvasHeight: Float,
        maxCols: Int = 9,
        rowGapPx: Float,
        horizontalPaddingPx: Float = 0f,
    ): List<CellSlot> {
        val cols = maxCols.coerceIn(MIN_SENTENCE_COLS, MAX_SENTENCE_COLS)
        val lines = wrapSentence(sentence, cols)
        if (lines.isEmpty()) return emptyList()

        val rows = lines.size
        val usableW = (canvasWidth - horizontalPaddingPx * 2f).coerceAtLeast(1f)
        val usableH = (canvasHeight - rowGapPx * (rows - 1).coerceAtLeast(0)).coerceAtLeast(1f)
        val cellSize = minOf(usableW / cols, usableH / rows)
        val totalW = cellSize * cols
        val totalH = cellSize * rows + rowGapPx * (rows - 1).coerceAtLeast(0)
        val startX = (canvasWidth - totalW) * 0.5f
        val startY = (canvasHeight - totalH) * 0.5f

        val result = ArrayList<CellSlot>()
        var slotIdx = 0
        lines.forEachIndexed { row, line ->
            val top = startY + row * (cellSize + rowGapPx)
            line.forEachIndexed { col, ch ->
                val left = startX + col * cellSize
                result.add(
                    CellSlot(
                        index = slotIdx++,
                        row = row,
                        col = col,
                        targetChar = ch,
                        cellStage = CellStage.SENTENCE_CELL,
                        rect = CellRect(left, top, left + cellSize, top + cellSize),
                    ),
                )
            }
        }
        return result
    }

    /** 어절 단위 줄바꿈을 우선 적용하되, 단일 어절이 [maxCols]를 초과하면 글자 단위로 분할한다. */
    fun wrapSentence(raw: String, maxCols: Int): List<String> {
        val normalized = raw.trim().replace(Regex("\\s+"), " ")
        if (normalized.isEmpty()) return emptyList()
        val limit = maxCols.coerceAtLeast(1)

        val words = normalized.split(" ")
        val lines = ArrayList<String>()
        val current = StringBuilder()

        for (word in words) {
            if (word.length > limit) {
                if (current.isNotEmpty()) {
                    lines.add(current.toString())
                    current.clear()
                }
                word.chunked(limit).forEach { chunk ->
                    lines.add(chunk)
                }
                continue
            }

            if (current.isEmpty()) {
                current.append(word)
            } else if (current.length + 1 + word.length <= limit) {
                current.append(' ').append(word)
            } else {
                lines.add(current.toString())
                current.clear()
                current.append(word)
            }
        }
        if (current.isNotEmpty()) {
            lines.add(current.toString())
        }
        return lines
    }
}
