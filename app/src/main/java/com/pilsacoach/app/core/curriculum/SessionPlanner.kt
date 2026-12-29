package com.pilsacoach.app.core.curriculum

import com.pilsacoach.app.core.database.entities.HangulStatEntity
import com.pilsacoach.app.core.hangul.HangulDecomposer
import com.pilsacoach.app.core.hangul.HangulStructureType
import com.pilsacoach.app.core.hangul.HangulSyllable
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * docs/03-tech-spec.md §7.3 기반 일일 믹스 · 약점 집중 · 내 문장 직접 입력 세션 플래너.
 */
object SessionPlanner {

    const val MIN_EXPLORATION_ATTEMPTS = 3
    private const val WEAK_RATIO = 0.65f

    /**
     * 1순위: attemptCount < 3인 미탐색 구조 우선 선별
     * 2순위: 모든 구조가 3회 이상이면 EMA 최저 2개 구조 선정
     */
    fun selectWeakTop2(stats: List<HangulStatEntity>): List<HangulStructureType> {
        val byStruct = stats
            .filter { it.key.startsWith(HangulSyllable.KEY_PREFIX_STRUCT) }
            .associateBy { it.key.removePrefix(HangulSyllable.KEY_PREFIX_STRUCT) }

        val unexplored = HangulStructureType.entries
            .map { struct -> struct to (byStruct[struct.name]?.attemptCount ?: 0) }
            .filter { (_, count) -> count < MIN_EXPLORATION_ATTEMPTS }
            .sortedWith(compareBy({ it.second }, { byStruct[it.first.name]?.emaScore ?: 0f }))
            .map { it.first }

        if (unexplored.size >= 2) {
            return unexplored.take(2)
        }

        val exploredSorted = HangulStructureType.entries
            .filter { it !in unexplored }
            .sortedBy { byStruct[it.name]?.emaScore ?: Float.MAX_VALUE }

        return (unexplored + exploredSorted).take(2)
    }

    fun buildDailyMixPlan(
        targetMinutes: Int,
        tier: SkillTier,
        corpus: CorpusData,
        stats: List<HangulStatEntity>,
        recentChars: Set<String> = emptySet(),
        seed: Long = System.currentTimeMillis(),
    ): List<SessionCard> {
        val rng = Random(seed)
        val quota = QuotaSpec.forQuotaAndTier(targetMinutes, tier)
        val weakTop2 = selectWeakTop2(stats)
        val weakStructNames = weakTop2.map { it.name }.toSet()
        val otherStructs = HangulStructureType.entries.filter { it !in weakTop2 }

        val weakJamoSet = stats
            .filter { !it.key.startsWith(HangulSyllable.KEY_PREFIX_STRUCT) && it.attemptCount >= 1 }
            .sortedBy { it.emaScore }
            .take(4)
            .map { it.key.substringAfter(':') }
            .toSet()

        val cards = ArrayList<SessionCard>(quota.totalCards)

        // 1. Level 0 워밍업
        val warmupPool = if (quota.warmupStrokes <= 2) {
            listOf(WarmupPattern.HORIZONTAL_LINES, WarmupPattern.VERTICAL_LINES)
        } else {
            listOf(
                WarmupPattern.HORIZONTAL_LINES,
                WarmupPattern.VERTICAL_LINES,
                WarmupPattern.CIRCLES,
            )
        }
        cards.add(SessionCard.WarmupCard(warmupPool.take(quota.warmupStrokes)))

        // 2. 약점 글자 (3칸 모드) — 약점 Top 2 비중 약 65%
        val weakCharQuota = (quota.charCount * WEAK_RATIO).roundToInt().coerceIn(
            if (quota.charCount > 0) 1 else 0,
            quota.charCount,
        )
        val balanceCharQuota = quota.charCount - weakCharQuota

        val chosenChars = HashSet<String>()
        val weakCharPool = weakTop2
            .flatMap { struct ->
                corpus.charsByStructure[struct.name].orEmpty().map { ch -> ch to struct.name }
            }
            .sortedWith(
                compareBy<Pair<String, String>>(
                    { if (it.first in recentChars) 1 else 0 },
                    {
                        val syl = HangulDecomposer.decompose(it.first.first())
                        val hasWeakJamo = syl != null && (
                            syl.choChar.toString() in weakJamoSet ||
                                syl.jungChar.toString() in weakJamoSet ||
                                syl.jongChar?.toString() in weakJamoSet
                            )
                        if (hasWeakJamo) 0 else 1
                    },
                    { rng.nextInt() },
                ),
            )

        for ((ch, structName) in weakCharPool) {
            if (chosenChars.size >= weakCharQuota) break
            if (chosenChars.add(ch)) {
                cards.add(SessionCard.SingleCharCard(targetChar = ch, structureType = structName))
            }
        }

        val balanceCharPool = otherStructs
            .flatMap { struct ->
                corpus.charsByStructure[struct.name].orEmpty().map { ch -> ch to struct.name }
            }
            .sortedWith(
                compareBy(
                    { if (it.first in recentChars) 1 else 0 },
                    { rng.nextInt() },
                ),
            )
        var addedBalance = 0
        for ((ch, structName) in balanceCharPool) {
            if (addedBalance >= balanceCharQuota) break
            if (chosenChars.add(ch)) {
                cards.add(SessionCard.SingleCharCard(targetChar = ch, structureType = structName))
                addedBalance++
            }
        }

        // 3. 약점 포함 단어 — 약점 Top 2 비중 약 65%
        val weakWordQuota = (quota.wordCount * WEAK_RATIO).roundToInt().coerceIn(
            if (quota.wordCount > 0) 1 else 0,
            quota.wordCount,
        )
        val balanceWordQuota = quota.wordCount - weakWordQuota

        val chosenWords = HashSet<String>()
        val weakWords = corpus.words
            .filter { entry -> entry.structures.any { it in weakStructNames } }
            .sortedWith(
                compareBy(
                    { if (it.word.any { ch -> ch.toString() in recentChars }) 1 else 0 },
                    { rng.nextInt() },
                ),
            )
        for (entry in weakWords) {
            if (chosenWords.size >= weakWordQuota) break
            if (chosenWords.add(entry.word)) {
                cards.add(SessionCard.WordCard(entry.word))
            }
        }

        val otherWords = corpus.words
            .filter { it.word !in chosenWords }
            .shuffled(rng)
        var addedBalanceWords = 0
        for (entry in otherWords) {
            if (addedBalanceWords >= balanceWordQuota) break
            if (chosenWords.add(entry.word)) {
                cards.add(SessionCard.WordCard(entry.word))
                addedBalanceWords++
            }
        }

        // 4. 짧은 줄맞춤 문장
        val pickedSentences = corpus.sentences.shuffled(rng).take(quota.sentenceCount)
        pickedSentences.forEach { entry ->
            cards.add(SessionCard.SentenceCard(text = entry.text, source = entry.source))
        }

        return cards
    }

    fun buildWeakFocusPlan(
        structure: HangulStructureType,
        corpus: CorpusData,
        recentChars: Set<String> = emptySet(),
        seed: Long = System.currentTimeMillis(),
    ): List<SessionCard> {
        val rng = Random(seed)
        val cards = ArrayList<SessionCard>()

        val charCandidates = corpus.charsByStructure[structure.name]
            .orEmpty()
            .ifEmpty { structure.sampleChars.map { it.toString() } }
            .sortedWith(
                compareBy(
                    { if (it in recentChars) 1 else 0 },
                    { rng.nextInt() },
                ),
            )
            .take(6)

        charCandidates.forEach { ch ->
            cards.add(SessionCard.SingleCharCard(targetChar = ch, structureType = structure.name))
        }

        val wordCandidates = corpus.words
            .filter { structure.name in it.structures }
            .shuffled(rng)
            .take(2)
        wordCandidates.forEach { entry ->
            cards.add(SessionCard.WordCard(entry.word))
        }

        return cards
    }

    fun buildCustomTextPlan(title: String, content: String): List<SessionCard> {
        return TextLineTokenizer.splitIntoSentenceCards(
            rawText = content,
            source = title.ifBlank { "내 문장" },
            maxCols = TextLineTokenizer.DEFAULT_COLS,
            maxRowsPerCard = 3,
        )
    }
}
