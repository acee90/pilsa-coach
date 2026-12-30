package com.pilsacoach.app.core.ink

import com.pilsacoach.app.core.curriculum.CharLayout
import com.pilsacoach.app.core.curriculum.SessionCard
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/** 노트 무늬(칸·줄·점)를 그릴 영역. 글자가 없는 칸도 포함한다. */
data class CellGrid(
    val left: Float,
    val top: Float,
    val cols: Int,
    val rows: Int,
    val cell: Float,
) {
    val right: Float get() = left + cols * cell
    val bottom: Float get() = top + rows * cell
}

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
    /** 필기 칸이 시작되는 x. */
    val writingLeft: Float = left,
)

data class PracticePage(
    val cardIndices: IntRange,
    val slots: List<CellSlot> = emptyList(),
    val blocks: List<PageBlock> = emptyList(),
    val grids: List<CellGrid> = emptyList(),
    val stageLabels: List<StageLabel> = emptyList(),
)

/**
 * 연습 면의 크기. 도구가 위에 있든 왼쪽에 있든 같은 값이어야 쓰는 글자 수가 같다([PracticeFrame] 참고).
 */
data class PageMetrics(
    val width: Float,
    /** 확대 비교 영역이 없는 장의 높이. */
    val height: Float,
    /** '크게 비교' 장에서 위쪽 비교 영역이 차지하는 높이. */
    val compareHeight: Float,
    val cellSize: Float,
    val density: Float,
)

val SessionCard.usesComparePanel: Boolean
    get() = this is SessionCard.SingleCharCard && layout == CharLayout.COMPARE

/**
 * 세션 카드를 글씨 크기에 맞춰 "장" 단위로 묶고, 남는 세로 공간을 연습 줄로 채운다.
 */
object PracticePagePlanner {

    private enum class Kind { SHEET, COMPARE, STAGES, WORD, SENTENCE }

    private const val MAX_COLS = 14
    private const val MAX_SHEET_CHARS = 4
    private const val UNBOUNDED = 200

    fun pageFrom(cards: List<SessionCard>, startIndex: Int, metrics: PageMetrics): PracticePage {
        val start = startIndex.coerceIn(0, cards.lastIndex)
        if (cards[start] is SessionCard.WarmupCard) return PracticePage(start..start)
        val height = metrics.heightFor(cards[start])
        var geo = Geometry(metrics, metrics.cellSize.coerceAtMost(metrics.width / 6f))
        // 긴 문장이 한 번도 들어가지 않는 극단적 화면에서만 칸을 줄인다.
        var guard = 0
        while (geo.heightOf(Item(start, cards[start]), 1) > height && guard++ < 16) {
            geo = Geometry(metrics, geo.cell * 0.88f)
        }
        val items = geo.takeFitting(cards, start, height).map { Item(it, cards[it]) }
        val out = Builder(geo)
        geo.place(items, 0f, height, out)
        return PracticePage(start..items.last().cardIndex, out.slots, out.blocks, out.grids, out.stageLabels)
    }

    /**
     * 쓰던 장에서 글씨 크기가 바뀌었을 때 [page]를 다시 배치한다.
     * [writtenSlots]가 있는 줄까지는 칸의 위치와 크기를 그대로 두고, 아직 쓰지 않은 줄부터 새 크기로 채운다.
     */
    fun resizeUnwritten(
        cards: List<SessionCard>,
        page: PracticePage,
        writtenSlots: Set<Int>,
        metrics: PageMetrics,
    ): PracticePage {
        val written = page.slots.filter { it.index in writtenSlots }
        if (written.isEmpty()) return pageFrom(cards, page.cardIndices.first, metrics)

        val lastCard = written.maxOf { it.cardIndex }
        val lastUnit = written.filter { it.cardIndex == lastCard }.maxOf { it.unit }
        val kept = page.slots.filter { it.cardIndex < lastCard || (it.cardIndex == lastCard && it.unit <= lastUnit) }
        val inkBottom = kept.maxOf { it.rect.bottom }
        val block = page.blocks.last { it.cardIndex == lastCard }

        val height = metrics.heightFor(cards[lastCard])
        val geo = Geometry(metrics, metrics.cellSize.coerceAtMost(metrics.width / 6f))
        val out = Builder(geo, firstIndex = page.slots.maxOf { it.index } + 1, firstRow = kept.maxOf { it.row } + 1)
        out.slots += kept
        out.blocks += page.blocks.filter { it.cardIndex <= lastCard }
        out.stageLabels += page.stageLabels.filter { it.y < inkBottom - 1f }
        page.grids.filter { it.top < inkBottom - 1f }.mapTo(out.grids) { grid ->
            val rows = ((inkBottom - grid.top) / grid.cell).roundToInt().coerceIn(1, grid.rows)
            grid.copy(rows = rows)
        }

        val sameCell = out.grids.last().cell == geo.cell
        val top = inkBottom + if (sameCell) 0f else geo.resizeGap
        val rest = Item(
            cardIndex = lastCard,
            card = cards[lastCard],
            firstUnit = lastUnit + 1,
            left = block.writingLeft,
            // 본보기가 이미 쓴 줄보다 길면 다음 글자가 겹치지 않게 자리를 남긴다.
            minBottom = block.modelRect?.bottom ?: 0f,
        )

        // 이어지는 카드가 하나도 들어가지 않으면 이번 장은 여기까지로 줄인다.
        val following = (lastCard + 1..page.cardIndices.last).map { Item(it, cards[it]) }
        var items = listOf(rest) + following
        while (items.size > 1 && geo.totalHeight(items, items.map { geo.minUnits(it) }, top) > height) {
            items = items.dropLast(1)
        }
        if (top + geo.heightOf(rest, 1) <= height) {
            geo.place(items, top, height, out)
        }
        return PracticePage(
            page.cardIndices.first..out.slots.maxOf { it.cardIndex },
            out.slots,
            out.blocks,
            out.grids,
            out.stageLabels,
        )
    }

    /** [pageStart] 바로 앞 장의 시작 카드. 앞 장이 없으면 null. */
    fun previousPageStart(cards: List<SessionCard>, pageStart: Int, metrics: PageMetrics): Int? {
        if (pageStart <= 0) return null
        val last = pageStart - 1
        var start = last
        while (start > 0 && canShare(cards[start - 1], cards[last])) start--
        while (true) {
            val end = pageFrom(cards, start, metrics).cardIndices.last
            if (end >= last) return start
            start = end + 1
        }
    }

    private fun PageMetrics.heightFor(card: SessionCard) =
        if (card.usesComparePanel) height - compareHeight else height

    private fun kindOf(card: SessionCard): Kind = when (card) {
        is SessionCard.SingleCharCard -> when (card.layout) {
            CharLayout.SHEET -> Kind.SHEET
            CharLayout.COMPARE -> Kind.COMPARE
            CharLayout.STAGES -> Kind.STAGES
        }
        is SessionCard.WordCard -> Kind.WORD
        else -> Kind.SENTENCE
    }

    private fun canShare(a: SessionCard, b: SessionCard): Boolean {
        if (a is SessionCard.WarmupCard || b is SessionCard.WarmupCard) return false
        val kind = kindOf(a)
        return kind == kindOf(b) && kind != Kind.COMPARE && kind != Kind.STAGES
    }

    /** 배치할 카드 한 개. [firstUnit]이 0보다 크면 앞줄을 이미 쓴 카드의 나머지 줄이다. */
    private class Item(
        val cardIndex: Int,
        val card: SessionCard,
        val firstUnit: Int = 0,
        val left: Float? = null,
        val minBottom: Float = 0f,
    ) {
        val kind = kindOf(card)
        val isContinuation get() = firstUnit > 0
    }

    private class Geometry(m: PageMetrics, val cell: Float) {
        private val dp = m.density
        private val narrow = m.width < 520f * dp

        private val margin = (if (narrow) 8f else 14f) * dp
        val left = margin
        val right = m.width - margin
        val blockGap = 10f * dp
        val resizeGap = 10f * dp
        val stageLabelHeight = 26f * dp
        private val titleHeight = 28f * dp

        private val modelGap = 10f * dp
        private val minModel = (if (narrow) 48f else 84f) * dp
        private val sheetCols = floor((right - left - minModel - modelGap) / cell).toInt().coerceIn(1, MAX_COLS)
        private val fullCols = floor((right - left) / cell).toInt().coerceIn(1, MAX_COLS)
        val modelSize = minOf(cell * 1.72f, 130f * dp, right - left - modelGap - sheetCols * cell)

        fun cols(item: Item): Int = when {
            item.kind == Kind.WORD || item.kind == Kind.SENTENCE -> fullCols
            item.left != null -> floor((right - item.left) / cell + 0.01f).toInt().coerceIn(1, MAX_COLS)
            item.kind == Kind.SHEET -> sheetCols
            else -> fullCols
        }

        fun modelWidth(item: Item) = if (item.kind == Kind.SHEET) modelSize + modelGap else 0f

        fun lines(item: Item): List<String> = when (val card = item.card) {
            is SessionCard.SingleCharCard -> listOf(card.targetChar.take(1).ifEmpty { "가" }.repeat(cols(item)))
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

        /** 크게 비교는 위쪽 비교 영역에 점수가 나오므로 머리줄 대신 여백만 둔다. */
        fun titleHeight(item: Item) = when {
            item.isContinuation -> 0f
            item.kind == Kind.COMPARE -> blockGap
            else -> titleHeight
        }

        fun unitHeight(item: Item) = lines(item).size * cell

        /** [units]: 낱글자는 줄 수, 단어·문장은 전체를 반복해 쓰는 횟수. */
        fun heightOf(item: Item, units: Int): Float {
            val total = item.firstUnit + units
            val labels = (item.firstUnit until total).count { labelAt(item.kind, it, total) != null }
            val rows = titleHeight(item) + stageLabelHeight * labels + unitHeight(item) * units
            return if (item.kind == Kind.SHEET && !item.isContinuation) {
                maxOf(rows, titleHeight(item) + modelSize)
            } else {
                rows
            }
        }

        fun minUnits(item: Item): Int {
            val whole = if (item.kind == Kind.SHEET || item.kind == Kind.COMPARE) 2 else 3
            return (whole - item.firstUnit).coerceAtLeast(1)
        }

        private fun maxUnits(item: Item) = when (item.kind) {
            Kind.WORD -> (6 - item.firstUnit).coerceAtLeast(1)
            Kind.SENTENCE -> (5 - item.firstUnit).coerceAtLeast(1)
            else -> UNBOUNDED
        }

        /** [start]부터 한 장에 들어가는 카드 번호. */
        fun takeFitting(cards: List<SessionCard>, start: Int, height: Float): List<Int> {
            var group = 1
            while (start + group < cards.size && canShare(cards[start], cards[start + group])) group++
            var fit = 0
            var used = 0f
            val limit = if (kindOf(cards[start]) == Kind.SHEET) MAX_SHEET_CHARS else group
            while (fit < minOf(group, limit)) {
                val item = Item(start + fit, cards[start + fit])
                val h = heightOf(item, minUnits(item)) + if (fit > 0) blockGap else 0f
                if (used + h > height) break
                used += h
                fit++
            }
            // 마지막 장에 카드 하나만 덩그러니 남지 않도록 고르게 나눈다.
            val count = if (fit <= 1) 1 else ceil(group / ceil(group / fit.toFloat())).toInt()
            return List(count) { start + it }
        }

        /** [top]에서 시작해 [items]를 놓았을 때의 마지막 y. */
        fun totalHeight(items: List<Item>, units: List<Int>, top: Float): Float {
            var y = top
            items.forEachIndexed { i, item ->
                y = maxOf(y + heightOf(item, units[i]), item.minBottom)
                if (i < items.lastIndex) y += blockGap
            }
            return y
        }

        fun place(items: List<Item>, top: Float, height: Float, out: Builder) {
            val units = items.map { item ->
                var u = minUnits(item)
                while (u > 1 && top + heightOf(item, u) > height) u--
                u
            }.toMutableList()
            // 남는 높이를 가장 적게 배정된 카드부터 연습 줄로 채운다.
            while (true) {
                val next = items.indices
                    .filter { units[it] < maxUnits(items[it]) }
                    .sortedBy { items[it].firstUnit + units[it] }
                    .firstOrNull { i ->
                        val trial = units.toMutableList().also { it[i]++ }
                        totalHeight(items, trial, top) <= height
                    } ?: break
                units[next]++
            }
            var y = top
            items.forEachIndexed { i, item ->
                out.add(item, units[i], y)
                y = maxOf(y + heightOf(item, units[i]), item.minBottom) + blockGap
            }
        }
    }

    private class Builder(val geo: Geometry, firstIndex: Int = 0, firstRow: Int = 0) {
        val slots = ArrayList<CellSlot>()
        val blocks = ArrayList<PageBlock>()
        val grids = ArrayList<CellGrid>()
        val stageLabels = ArrayList<StageLabel>()
        private var nextIndex = firstIndex
        private var rowIndex = firstRow

        fun add(item: Item, units: Int, top: Float) {
            val cols = geo.cols(item)
            val lines = geo.lines(item)
            val modelWidth = geo.modelWidth(item)
            val blockWidth = modelWidth + cols * geo.cell
            val blockLeft = geo.left + (geo.right - geo.left - blockWidth) * 0.5f
            val x0 = item.left?.takeIf { item.card is SessionCard.SingleCharCard } ?: (blockLeft + modelWidth)
            val titleHeight = geo.titleHeight(item)
            var y = top + titleHeight

            if (!item.isContinuation) {
                blocks += PageBlock(
                    cardIndex = item.cardIndex,
                    top = top,
                    left = blockLeft,
                    right = blockLeft + blockWidth,
                    labelHeight = if (item.kind == Kind.COMPARE) 0f else titleHeight,
                    modelChar = (item.card as? SessionCard.SingleCharCard)?.let { lines.first().first() },
                    modelRect = if (item.kind == Kind.SHEET) {
                        CellRect(blockLeft, y, blockLeft + geo.modelSize, y + geo.modelSize)
                    } else {
                        null
                    },
                    writingLeft = x0,
                )
            }

            val total = item.firstUnit + units
            for (unit in item.firstUnit until total) {
                labelAt(item.kind, unit, total)?.let { text ->
                    stageLabels += StageLabel(text, x0, y)
                    y += geo.stageLabelHeight
                }
                addGrid(CellGrid(x0, y, cols, lines.size, geo.cell))
                for (line in lines) {
                    line.forEachIndexed { col, ch ->
                        if (ch.isWhitespace()) return@forEachIndexed
                        val (stage, alpha) = stageOf(item.kind, unit, total, col, cols)
                        val left = x0 + col * geo.cell
                        slots += CellSlot(
                            index = nextIndex++,
                            row = rowIndex,
                            col = col,
                            targetChar = ch,
                            cellStage = stage,
                            rect = CellRect(left, y, left + geo.cell, y + geo.cell),
                            cardIndex = item.cardIndex,
                            guideAlpha = alpha,
                            unit = unit,
                        )
                    }
                    rowIndex++
                    y += geo.cell
                }
            }
        }

        /** 바로 위와 이어지는 줄은 한 덩어리로 합쳐 경계선이 두 번 그려지지 않게 한다. */
        private fun addGrid(grid: CellGrid) {
            val prev = grids.lastOrNull()
            val joins = prev != null && prev.left == grid.left && prev.cols == grid.cols &&
                prev.cell == grid.cell && kotlin.math.abs(prev.bottom - grid.top) < 0.5f
            if (joins) grids[grids.lastIndex] = prev!!.copy(rows = prev.rows + grid.rows) else grids += grid
        }
    }

    /** 0 가이드, 1 옅은 가이드, 2 혼자 쓰기. */
    private fun phaseOf(kind: Kind, unit: Int, total: Int): Int {
        val assisted = if (kind == Kind.STAGES && total >= 8) 2 else 1
        return when {
            total == 1 -> 2
            total == 2 -> if (unit == 0) 0 else 2
            unit < assisted -> 0
            unit < assisted * 2 -> 1
            else -> 2
        }
    }

    private fun stageOf(kind: Kind, unit: Int, total: Int, col: Int, cols: Int): Pair<CellStage, Float> {
        // 연습장과 크게 비교는 첫 줄 안에서 가이드 → 옅은 가이드로 이어진다.
        val mixed = kind == Kind.SHEET || kind == Kind.COMPARE || (kind == Kind.STAGES && total < 3)
        if (mixed) {
            val per = ceil(cols / (if (total == 1) 3f else 2f)).toInt()
            return when {
                unit > 0 -> CellStage.BLANK to 0f
                col < per -> CellStage.GUIDE to 1f
                col < per * 2 -> CellStage.FADE to FADE_ALPHA
                else -> CellStage.BLANK to 0f
            }
        }
        val alone = when (kind) {
            Kind.WORD -> CellStage.WORD_CELL
            Kind.SENTENCE -> CellStage.SENTENCE_CELL
            else -> CellStage.BLANK
        }
        // 한 번만 쓸 공간이 있으면 가이드를 보여주되 단어·문장 기록으로 남긴다.
        if (total == 1) return alone to 1f
        return when (phaseOf(kind, unit, total)) {
            0 -> CellStage.GUIDE to 1f
            1 -> CellStage.FADE to FADE_ALPHA
            else -> alone to 0f
        }
    }

    /** 이 줄 위에 적을 단계 이름. 단계별 배치는 단계가 바뀔 때, 문장은 한 번 쓸 때마다 적는다. */
    private fun labelAt(kind: Kind, unit: Int, total: Int): String? {
        val phase = phaseOf(kind, unit, total)
        val changed = unit == 0 || phaseOf(kind, unit - 1, total) != phase
        return when {
            kind != Kind.STAGES && kind != Kind.SENTENCE -> null
            changed -> PHASE_LABELS[phase]
            kind == Kind.SENTENCE -> "한 번 더"
            else -> null
        }
    }

    private const val FADE_ALPHA = 0.6f
    private val PHASE_LABELS = listOf("가이드 따라 쓰기", "옅은 가이드 보고 쓰기", "혼자 쓰기")
}
