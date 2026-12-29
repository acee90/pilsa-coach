package com.pilsacoach.app.core.ink

import com.pilsacoach.app.core.curriculum.SessionCard
import com.pilsacoach.app.core.database.PracticeStyle
import kotlin.math.ceil
import kotlin.math.floor

/** 줄노트 한 줄. [lineRect]는 가로선 범위, [startX]부터 [cols]칸 눈금을 그린다. */
data class RuledRow(
    val lineRect: CellRect,
    val startX: Float,
    val cols: Int,
    val cellSize: Float,
)

data class StageLabel(val text: String, val x: Float, val y: Float)

/** 한 장 안에서 카드 하나가 차지하는 영역. */
data class PageBlock(
    val cardIndex: Int,
    val top: Float,
    val left: Float,
    val right: Float,
    /** 이름·점수·조언을 적는 머리줄 높이. 0이면 머리줄이 없다. */
    val labelHeight: Float,
    val modelChar: Char? = null,
    val modelRect: CellRect? = null,
    /** 필기 칸이 시작되는 x. 점수를 필기 칸 위에 맞춰 적을 때 쓴다. */
    val writingLeft: Float = left,
)

data class PracticePage(
    val cardIndices: IntRange,
    val cellSize: Float,
    val slots: List<CellSlot> = emptyList(),
    val blocks: List<PageBlock> = emptyList(),
    val ruledRows: List<RuledRow> = emptyList(),
    val stageLabels: List<StageLabel> = emptyList(),
    val marginLineX: Float? = null,
)

data class PageMetrics(
    val style: PracticeStyle,
    val width: Float,
    val height: Float,
    val cellSize: Float,
    val density: Float,
)

/**
 * 세션 카드를 화면 스타일과 칸 크기에 맞춰 "장" 단위로 묶고, 남는 세로 공간을 연습 줄로 채운다.
 */
object PracticePagePlanner {

    private enum class Kind { SINGLE, WORD, SENTENCE }

    private const val UNBOUNDED = 200
    private const val MAX_COLS = 14

    fun pageFrom(cards: List<SessionCard>, startIndex: Int, metrics: PageMetrics): PracticePage {
        val start = startIndex.coerceIn(0, cards.lastIndex)
        if (cards[start] is SessionCard.WarmupCard) {
            return PracticePage(start..start, metrics.cellSize)
        }
        var geo = Geometry(metrics, metrics.cellSize.coerceAtMost(metrics.width / 6f))
        // 긴 문장이 한 번도 들어가지 않는 극단적 화면에서만 칸을 줄인다.
        var guard = 0
        while (geo.heightOf(cards[start], units = 1) > metrics.height && guard++ < 16) {
            geo = Geometry(metrics, geo.cell * 0.88f)
        }
        return layout(cards, start..(start + cardCountFrom(cards, start, geo) - 1), geo)
    }

    /** [pageStart] 바로 앞 장의 시작 카드. 앞 장이 없으면 null. */
    fun previousPageStart(cards: List<SessionCard>, pageStart: Int, metrics: PageMetrics): Int? {
        if (pageStart <= 0) return null
        val last = pageStart - 1
        var start = last
        while (start > 0 && canShare(metrics.style, cards[start - 1], cards[last])) start--
        while (true) {
            val end = pageFrom(cards, start, metrics).cardIndices.last
            if (end >= last) return start
            start = end + 1
        }
    }

    private fun canShare(style: PracticeStyle, a: SessionCard, b: SessionCard): Boolean = when {
        a is SessionCard.WarmupCard || b is SessionCard.WarmupCard -> false
        style == PracticeStyle.NOTEBOOK -> true
        style == PracticeStyle.WORKBOOK -> a::class == b::class
        else -> false
    }

    private fun cardCountFrom(cards: List<SessionCard>, start: Int, geo: Geometry): Int {
        var groupSize = 1
        while (start + groupSize < cards.size && canShare(geo.style, cards[start], cards[start + groupSize])) groupSize++
        var fit = 0
        var used = 0f
        while (fit < groupSize) {
            val card = cards[start + fit]
            val h = geo.heightOf(card, geo.minUnits(card)) + if (fit > 0) geo.blockGap else 0f
            if (used + h > geo.height) break
            used += h
            fit++
        }
        if (fit <= 1) return 1
        if (fit >= groupSize || geo.style == PracticeStyle.NOTEBOOK) return fit
        // 마지막 장에 글자 하나만 덩그러니 남지 않도록 고르게 나눈다.
        val pages = ceil(groupSize / fit.toFloat()).toInt()
        return ceil(groupSize / pages.toFloat()).toInt()
    }

    private fun layout(cards: List<SessionCard>, range: IntRange, geo: Geometry): PracticePage {
        val units = range.associateWith { i ->
            var u = geo.minUnits(cards[i])
            while (u > 1 && geo.heightOf(cards[i], u) > geo.height) u--
            u
        }.toMutableMap()

        fun total(): Float = range.sumOf { geo.heightOf(cards[it], units.getValue(it)).toDouble() }.toFloat() +
            geo.blockGap * (range.count() - 1)

        // 남는 높이를 가장 적게 배정된 카드부터 연습 줄로 채운다.
        while (true) {
            val next = range
                .filter { units.getValue(it) < geo.maxUnits(cards[it]) }
                .sortedBy { units.getValue(it) }
                .firstOrNull { i ->
                    total() + geo.unitHeight(cards[i]) <= geo.height
                } ?: break
            units[next] = units.getValue(next) + 1
        }

        val out = Builder(geo)
        var y = 0f
        for (i in range) {
            out.addCard(i, cards[i], units.getValue(i), y)
            y += geo.heightOf(cards[i], units.getValue(i)) + geo.blockGap
        }
        if (geo.style == PracticeStyle.NOTEBOOK) out.fillEmptyLines()
        return PracticePage(
            cardIndices = range,
            cellSize = geo.cell,
            slots = out.slots,
            blocks = out.blocks,
            ruledRows = out.rows,
            stageLabels = out.stageLabels,
            marginLineX = if (geo.style == PracticeStyle.NOTEBOOK) geo.marginX else null,
        )
    }

    private class Geometry(m: PageMetrics, val cell: Float) {
        val style = m.style
        val width = m.width
        val height = m.height
        private val dp = m.density
        private val narrow = width < 520f * dp

        val marginX = (if (narrow) 64f else 100f) * dp
        val left = when (style) {
            PracticeStyle.NOTEBOOK -> marginX + 12f * dp
            else -> (if (narrow) 8f else 24f) * dp
        }
        val right = width - (if (narrow) 8f else 24f) * dp
        val blockGap = if (style == PracticeStyle.NOTEBOOK) 0f else 10f * dp
        val labelHeight = if (style == PracticeStyle.WORKBOOK) 28f * dp else 0f
        val stageLabelHeight = if (style == PracticeStyle.RAIL) 26f * dp else 0f
        val lineGap = (if (style == PracticeStyle.NOTEBOOK) 22f else 9f) * dp
        val modelSize = if (style == PracticeStyle.WORKBOOK) cell * 2f else 0f
        val modelGap = if (style == PracticeStyle.WORKBOOK) 12f * dp else 0f

        val singleCols = floor((right - left - modelSize - modelGap) / cell).toInt().coerceIn(1, MAX_COLS)
        val fullCols = floor((right - left) / cell).toInt().coerceIn(1, MAX_COLS)

        fun kind(card: SessionCard): Kind = when (card) {
            is SessionCard.SingleCharCard -> Kind.SINGLE
            is SessionCard.WordCard -> Kind.WORD
            else -> Kind.SENTENCE
        }

        fun isRuled(card: SessionCard) = style == PracticeStyle.NOTEBOOK || kind(card) == Kind.SENTENCE

        fun pitch(card: SessionCard) = if (isRuled(card)) cell + lineGap else cell

        fun lines(card: SessionCard): List<String> = when (card) {
            is SessionCard.SingleCharCard -> listOf(card.targetChar.take(1).ifEmpty { "가" }.repeat(singleCols))
            is SessionCard.WordCard -> {
                val word = card.word.trim()
                if (word.length > fullCols) {
                    word.chunked(fullCols)
                } else {
                    val repeats = ((fullCols + 1) / (word.length + 1)).coerceAtLeast(1)
                    listOf(List(repeats) { word }.joinToString(" "))
                }
            }
            is SessionCard.SentenceCard -> CellLayoutCalculator.wrapSentence(card.text, fullCols)
            is SessionCard.WarmupCard -> emptyList()
        }

        fun unitHeight(card: SessionCard) = pitch(card) * lines(card).size

        /** [units]: 낱글자는 줄 수, 단어·문장은 전체를 반복해 쓰는 횟수. */
        fun heightOf(card: SessionCard, units: Int) =
            labelHeight + stageLabelHeight * stageCount(units) + unitHeight(card) * units

        fun stageCount(units: Int) = units.coerceIn(1, 3)

        fun minUnits(card: SessionCard) = when {
            kind(card) != Kind.SINGLE -> 3
            style == PracticeStyle.WORKBOOK || style == PracticeStyle.NOTEBOOK -> 2
            else -> 3
        }

        fun maxUnits(card: SessionCard) = when (style) {
            PracticeStyle.WORKBOOK -> if (kind(card) == Kind.SINGLE) 4 else 6
            PracticeStyle.NOTEBOOK -> if (kind(card) == Kind.SINGLE) 3 else 4
            else -> UNBOUNDED
        }
    }

    private class Builder(val geo: Geometry) {
        val slots = ArrayList<CellSlot>()
        val blocks = ArrayList<PageBlock>()
        val rows = ArrayList<RuledRow>()
        val stageLabels = ArrayList<StageLabel>()
        private var rowIndex = 0
        private var bottom = 0f

        fun addCard(cardIndex: Int, card: SessionCard, units: Int, top: Float) {
            val kind = geo.kind(card)
            val single = kind == Kind.SINGLE
            val lines = geo.lines(card)
            val ruled = geo.isRuled(card)
            val cols = if (single) geo.singleCols else geo.fullCols
            val gridW = geo.cell * cols
            val blockW = gridW + if (single) geo.modelSize + geo.modelGap else 0f
            val blockLeft = if (geo.style == PracticeStyle.NOTEBOOK) {
                geo.left
            } else {
                geo.left + (geo.right - geo.left - blockW) * 0.5f
            }
            val x0 = blockLeft + if (single) geo.modelSize + geo.modelGap else 0f
            var y = top + geo.labelHeight

            val modelRect = when {
                !single -> null
                geo.style == PracticeStyle.WORKBOOK ->
                    CellRect(blockLeft, y, blockLeft + geo.modelSize, y + geo.modelSize)
                geo.style == PracticeStyle.NOTEBOOK -> {
                    val size = geo.cell.coerceAtMost(geo.marginX * 0.8f)
                    val mx = (geo.marginX - size) * 0.5f
                    val my = y + geo.lineGap + geo.cell - size
                    CellRect(mx, my, mx + size, my + size)
                }
                else -> null
            }
            blocks.add(
                PageBlock(
                    cardIndex = cardIndex,
                    top = top,
                    left = blockLeft,
                    right = blockLeft + blockW,
                    labelHeight = geo.labelHeight,
                    modelChar = if (single) lines.first().first() else null,
                    modelRect = modelRect,
                    writingLeft = x0,
                ),
            )

            // 낱글자 연습장·줄노트는 첫 줄 안에서 가이드 → 페이드로 이어지고, 나머지는 줄 단위로 단계를 나눈다.
            val mixedFirstRow = single &&
                (geo.style == PracticeStyle.WORKBOOK || geo.style == PracticeStyle.NOTEBOOK || units < 3)
            val assisted = if (single && geo.style == PracticeStyle.RAIL && units >= 8) 2 else 1
            var lastStage = -1
            for (unit in 0 until units) {
                val stage = when {
                    units == 1 -> 2
                    units == 2 && !single -> if (unit == 0) 0 else 2
                    unit < assisted -> 0
                    unit < assisted * 2 -> 1
                    else -> 2
                }
                if (geo.stageLabelHeight > 0f && stage != lastStage) {
                    stageLabels.add(StageLabel(STAGE_LABELS[stage], blockLeft, y))
                    y += geo.stageLabelHeight
                }
                lastStage = stage
                for (line in lines) {
                    if (ruled) y += geo.lineGap
                    if (ruled) addRule(y, x0, cols)
                    line.forEachIndexed { col, ch ->
                        if (ch.isWhitespace()) return@forEachIndexed
                        val (cellStage, alpha) = when {
                            mixedFirstRow -> mixedStage(unit, units, col, cols)
                            else -> stageOf(kind, stage, onlyPass = units == 1)
                        }
                        val left = x0 + col * geo.cell
                        slots.add(
                            CellSlot(
                                index = slots.size,
                                row = rowIndex,
                                col = col,
                                targetChar = ch,
                                cellStage = cellStage,
                                rect = CellRect(left, y, left + geo.cell, y + geo.cell),
                                cardIndex = cardIndex,
                                guideAlpha = alpha,
                                isRuled = ruled,
                            ),
                        )
                    }
                    rowIndex++
                    y += geo.cell
                }
            }
            bottom = y
        }

        private fun mixedStage(unit: Int, units: Int, col: Int, cols: Int): Pair<CellStage, Float> {
            val groups = if (units == 1 || geo.style == PracticeStyle.NOTEBOOK) 3 else 2
            val per = ceil(cols / groups.toFloat()).toInt()
            return when {
                unit > 0 -> CellStage.BLANK to 0f
                col < per -> CellStage.GUIDE to 1f
                col < per * 2 -> CellStage.FADE to FADE_ALPHA
                else -> CellStage.BLANK to 0f
            }
        }

        private fun stageOf(kind: Kind, stage: Int, onlyPass: Boolean): Pair<CellStage, Float> {
            val independent = when (kind) {
                Kind.SINGLE -> CellStage.BLANK
                Kind.WORD -> CellStage.WORD_CELL
                Kind.SENTENCE -> CellStage.SENTENCE_CELL
            }
            return when {
                // 한 번만 쓸 공간이 있으면 가이드를 보여주되 기존처럼 단어/문장 기록으로 남긴다.
                onlyPass && kind != Kind.SINGLE -> independent to 1f
                stage == 0 -> CellStage.GUIDE to 1f
                stage == 1 -> CellStage.FADE to FADE_ALPHA
                else -> independent to 0f
            }
        }

        private fun addRule(y: Float, x0: Float, cols: Int) {
            val lineRect = if (geo.style == PracticeStyle.NOTEBOOK) {
                CellRect(0f, y, geo.width, y + geo.cell)
            } else {
                CellRect(x0, y, x0 + cols * geo.cell, y + geo.cell)
            }
            rows.add(RuledRow(lineRect, x0, cols, geo.cell))
        }

        fun fillEmptyLines() {
            var y = bottom + geo.lineGap
            while (y + geo.cell <= geo.height) {
                addRule(y, geo.left, 0)
                y += geo.cell + geo.lineGap
            }
        }
    }

    private const val FADE_ALPHA = 0.5f
    private val STAGE_LABELS = listOf("① 가이드", "② 페이드", "③ 혼자 쓰기")
}
