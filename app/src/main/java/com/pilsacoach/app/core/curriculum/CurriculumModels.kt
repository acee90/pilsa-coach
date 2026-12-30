package com.pilsacoach.app.core.curriculum

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class SkillTier(val displayName: String) {
    BEGINNER("초급"),
    INTERMEDIATE("중급"),
    ADVANCED("심화"),
}

@Serializable
enum class WarmupPattern(val displayName: String) {
    HORIZONTAL_LINES("가로선 긋기"),
    VERTICAL_LINES("세로선 긋기"),
    DIAGONAL_LINES("대각선 긋기"),
    CIRCLES("동그라미 긋기"),
}

/** 한 글자 연습의 화면 배치. 사용자가 고르지 않고 세션을 만들 때 점수에 따라 정한다. */
@Serializable
enum class CharLayout(val displayName: String?, val reason: String?) {
    /** 여러 글자를 한 장에 모아 쓴다. */
    SHEET(null, null),

    /** 위에서 본보기와 방금 쓴 글자를 크게 비교한다. */
    COMPARE("크게 비교", "점수가 낮아 크게 보며 고쳐요"),

    /** 가이드에서 혼자 쓰기까지 단계별로 내려가며 쓴다. */
    STAGES("단계별", "거의 익혀서 가이드를 줄여요"),
}

@Serializable
sealed interface SessionCard {
    @Serializable
    @SerialName("warmup")
    data class WarmupCard(
        val patterns: List<WarmupPattern>,
    ) : SessionCard

    @Serializable
    @SerialName("single_char")
    data class SingleCharCard(
        val targetChar: String,
        val structureType: String,
        /** 이 값이 없던 때 만든 세션은 연습장 배치로 이어진다. */
        val layout: CharLayout = CharLayout.SHEET,
    ) : SessionCard

    @Serializable
    @SerialName("word")
    data class WordCard(
        val word: String,
    ) : SessionCard

    @Serializable
    @SerialName("sentence")
    data class SentenceCard(
        val text: String,
        val source: String = "",
    ) : SessionCard
}

data class QuotaSpec(
    val warmupStrokes: Int,
    val charCount: Int,
    val wordCount: Int,
    val sentenceCount: Int,
) {
    val totalCards: Int
        get() = 1 + charCount + wordCount + sentenceCount

    companion object {
        /**
         * docs/03-tech-spec.md §7.2 할당량 × 숙련도 티어별 카드 구성표.
         */
        fun forQuotaAndTier(targetMinutes: Int, tier: SkillTier): QuotaSpec {
            return when (targetMinutes) {
                5 -> when (tier) {
                    SkillTier.BEGINNER -> QuotaSpec(warmupStrokes = 2, charCount = 3, wordCount = 1, sentenceCount = 1)
                    SkillTier.INTERMEDIATE -> QuotaSpec(warmupStrokes = 2, charCount = 2, wordCount = 1, sentenceCount = 1)
                    SkillTier.ADVANCED -> QuotaSpec(warmupStrokes = 2, charCount = 1, wordCount = 1, sentenceCount = 2)
                }
                15 -> when (tier) {
                    SkillTier.BEGINNER -> QuotaSpec(warmupStrokes = 3, charCount = 8, wordCount = 3, sentenceCount = 2)
                    SkillTier.INTERMEDIATE -> QuotaSpec(warmupStrokes = 3, charCount = 6, wordCount = 3, sentenceCount = 3)
                    SkillTier.ADVANCED -> QuotaSpec(warmupStrokes = 3, charCount = 3, wordCount = 3, sentenceCount = 4)
                }
                else -> when (tier) { // 10분 기본
                    SkillTier.BEGINNER -> QuotaSpec(warmupStrokes = 3, charCount = 6, wordCount = 2, sentenceCount = 1)
                    SkillTier.INTERMEDIATE -> QuotaSpec(warmupStrokes = 3, charCount = 4, wordCount = 2, sentenceCount = 2)
                    SkillTier.ADVANCED -> QuotaSpec(warmupStrokes = 3, charCount = 2, wordCount = 2, sentenceCount = 3)
                }
            }
        }
    }
}

@Serializable
data class WordCorpusEntry(
    val word: String,
    val structures: List<String>,
    val difficulty: Int = 1,
)

@Serializable
data class SentenceCorpusEntry(
    val id: String,
    val text: String,
    val source: String,
    val category: String,
)

data class CorpusData(
    val charsByStructure: Map<String, List<String>>,
    val words: List<WordCorpusEntry>,
    val sentences: List<SentenceCorpusEntry>,
)
