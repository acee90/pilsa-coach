package com.pilsacoach.app.core.curriculum

import com.pilsacoach.app.core.database.dao.DayAttemptWithFontRow

enum class DayAttemptSort(val label: String) {
    CHRONOLOGICAL("시간순"),
    LOWEST_SCORE("점수 낮은 순"),
}

enum class DayAttemptFilter(val label: String) {
    ALL("전체"),
    BELOW_70("70점 미만"),
}

data class DailyAttemptRecord(
    val original: DayAttemptWithFontRow,
    val bestRewrite: DayAttemptWithFontRow?,
    val rewriteCount: Int,
) {
    val bestScore: Float
        get() = maxOf(original.scoreTotal, bestRewrite?.scoreTotal ?: original.scoreTotal)

    val scoreGain: Float
        get() = (bestScore - original.scoreTotal).coerceAtLeast(0f)

    val isRenewed: Boolean
        get() = bestRewrite != null && bestRewrite.scoreTotal > original.scoreTotal + 0.05f
}

data class DailyGroupPreview(
    val sessionId: Long,
    val cardIndex: Int,
    val cellStage: String,
    val fontId: String,
    val text: String,
    val items: List<DailyAttemptRecord>,
    val originalAverageScore: Float,
    val bestAverageScore: Float,
    val renewedCount: Int,
    val createdAt: Long,
) {
    val isSentence: Boolean
        get() = cellStage == "SENTENCE_CELL"

    val isRenewed: Boolean
        get() = renewedCount > 0 && bestAverageScore > originalAverageScore + 0.05f
}

object DailyRecordAggregator {

    private val GROUPED_STAGES = setOf("WORD_CELL", "SENTENCE_CELL")

    fun buildAttemptRecords(
        dayOriginals: List<DayAttemptWithFontRow>,
        rewritesForOriginals: List<DayAttemptWithFontRow>,
    ): List<DailyAttemptRecord> {
        val rewritesBySource = rewritesForOriginals
            .filter { it.sourceAttemptId != null }
            .groupBy { it.sourceAttemptId!! }

        return dayOriginals
            .filter { it.sourceAttemptId == null }
            .map { original ->
                val rewrites = rewritesBySource[original.id].orEmpty()
                val bestRewrite = rewrites.maxWithOrNull(
                    compareBy<DayAttemptWithFontRow> { it.scoreTotal }.thenBy { it.createdAt },
                )
                DailyAttemptRecord(
                    original = original,
                    bestRewrite = bestRewrite,
                    rewriteCount = rewrites.size,
                )
            }
    }

    fun buildWordAndSentenceGroups(records: List<DailyAttemptRecord>): List<DailyGroupPreview> {
        return records
            .filter { it.original.cellStage in GROUPED_STAGES }
            .groupBy { it.original.sessionId to it.original.cardIndex }
            .mapNotNull { (key, groupItems) ->
                val ordered = groupItems.sortedWith(
                    compareBy<DailyAttemptRecord> { it.original.slotIndex }
                        .thenBy { it.original.createdAt },
                )
                val first = ordered.firstOrNull()?.original ?: return@mapNotNull null
                if (first.cellStage != "SENTENCE_CELL" && ordered.size < 2) {
                    return@mapNotNull null
                }
                val originalAvg = ordered.map { it.original.scoreTotal }.average().toFloat()
                val bestAvg = ordered.map { it.bestScore }.average().toFloat()
                DailyGroupPreview(
                    sessionId = key.first,
                    cardIndex = key.second,
                    cellStage = first.cellStage,
                    fontId = first.fontId,
                    text = ordered.joinToString("") { it.original.targetChar },
                    items = ordered,
                    originalAverageScore = originalAvg,
                    bestAverageScore = bestAvg,
                    renewedCount = ordered.count { it.isRenewed },
                    createdAt = ordered.minOf { it.original.createdAt },
                )
            }
            .sortedBy { it.createdAt }
    }

    fun filterAndSort(
        records: List<DailyAttemptRecord>,
        filter: DayAttemptFilter,
        sort: DayAttemptSort,
    ): List<DailyAttemptRecord> {
        val filtered = when (filter) {
            DayAttemptFilter.ALL -> records
            DayAttemptFilter.BELOW_70 -> records.filter { it.bestScore < 70f }
        }
        return when (sort) {
            DayAttemptSort.CHRONOLOGICAL -> filtered.sortedWith(
                compareBy<DailyAttemptRecord> { it.original.createdAt }
                    .thenBy { it.original.slotIndex },
            )
            DayAttemptSort.LOWEST_SCORE -> filtered.sortedWith(
                compareBy<DailyAttemptRecord> { it.bestScore }
                    .thenBy { it.original.createdAt },
            )
        }
    }

    fun selectLowScoreRewriteCandidates(
        records: List<DailyAttemptRecord>,
        threshold: Float = 75f,
        maxCount: Int = 5,
    ): List<Long> {
        if (maxCount <= 0) return emptyList()
        return records
            .filter { it.bestScore < threshold && it.original.targetChar.isNotBlank() }
            .sortedWith(
                compareBy<DailyAttemptRecord> { it.bestScore }
                    .thenBy { it.original.createdAt },
            )
            .take(maxCount)
            .map { it.original.id }
    }

    fun extractExternalRewrites(
        allDayAttempts: List<DayAttemptWithFontRow>,
        originalIds: Set<Long>,
    ): List<DayAttemptWithFontRow> {
        return allDayAttempts
            .filter { it.sourceAttemptId != null && it.sourceAttemptId !in originalIds }
            .sortedByDescending { it.createdAt }
    }
}
