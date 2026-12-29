package com.pilsacoach.app.core.curriculum

import com.pilsacoach.app.core.database.entities.HangulStatEntity
import com.pilsacoach.app.core.hangul.HangulDecomposer
import com.pilsacoach.app.core.hangul.HangulStructureType
import com.pilsacoach.app.core.hangul.HangulSyllable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionPlannerTest {

    private val sampleCorpus = CorpusData(
        charsByStructure = mapOf(
            "S1_V_NO" to listOf("가", "나", "다", "라", "마", "바", "사", "아", "자", "차"),
            "S2_H_NO" to listOf("고", "노", "도", "로", "모", "보", "소", "오", "조", "초"),
            "S3_C_NO" to listOf("과", "놔", "돠", "롸", "뫄", "봐", "솨", "와", "좌", "콰"),
            "S4_V_YES" to listOf("각", "낙", "닥", "락", "막", "박", "삭", "악", "작", "착"),
            "S5_H_YES" to listOf("곡", "녹", "독", "록", "목", "복", "속", "옥", "족", "촉"),
            "S6_C_YES" to listOf("곽", "관", "광", "권", "원", "환", "왕", "완", "황", "굉"),
        ),
        words = listOf(
            WordCorpusEntry("가나", listOf("S1_V_NO")),
            WordCorpusEntry("나라", listOf("S1_V_NO")),
            WordCorpusEntry("바다", listOf("S1_V_NO")),
            WordCorpusEntry("고도", listOf("S2_H_NO")),
            WordCorpusEntry("도로", listOf("S2_H_NO")),
            WordCorpusEntry("모두", listOf("S2_H_NO")),
            WordCorpusEntry("사과", listOf("S1_V_NO", "S3_C_NO")),
            WordCorpusEntry("달빛", listOf("S4_V_YES")),
            WordCorpusEntry("각도", listOf("S4_V_YES", "S2_H_NO")),
            WordCorpusEntry("능률", listOf("S5_H_YES")),
            WordCorpusEntry("독서", listOf("S5_H_YES", "S1_V_NO")),
            WordCorpusEntry("완성", listOf("S6_C_YES", "S4_V_YES")),
            WordCorpusEntry("관계", listOf("S6_C_YES", "S1_V_NO")),
        ),
        sentences = listOf(
            SentenceCorpusEntry("s1", "하늘을 우러러 한 점 부끄럼이 없기를", "윤동주", "poem"),
            SentenceCorpusEntry("s2", "천 리 길도 한 걸음부터 시작한다", "속담", "proverb"),
            SentenceCorpusEntry("s3", "가는 말이 고와야 오는 말이 곱다", "속담", "proverb"),
            SentenceCorpusEntry("s4", "오늘 하루도 차분하게 한 줄을 써 본다", "자체 문구", "habit"),
        ),
    )

    @Test
    fun quotaSpecsMatchAllNineCombinations() {
        val expected = mapOf(
            (5 to SkillTier.BEGINNER) to QuotaSpec(2, 3, 1, 1),
            (5 to SkillTier.INTERMEDIATE) to QuotaSpec(2, 2, 1, 1),
            (5 to SkillTier.ADVANCED) to QuotaSpec(2, 1, 1, 2),
            (10 to SkillTier.BEGINNER) to QuotaSpec(3, 6, 2, 1),
            (10 to SkillTier.INTERMEDIATE) to QuotaSpec(3, 4, 2, 2),
            (10 to SkillTier.ADVANCED) to QuotaSpec(3, 2, 2, 3),
            (15 to SkillTier.BEGINNER) to QuotaSpec(3, 8, 3, 2),
            (15 to SkillTier.INTERMEDIATE) to QuotaSpec(3, 6, 3, 3),
            (15 to SkillTier.ADVANCED) to QuotaSpec(3, 3, 3, 4),
        )
        for ((key, spec) in expected) {
            assertEquals("Mismatch for $key", spec, QuotaSpec.forQuotaAndTier(key.first, key.second))
        }
    }

    @Test
    fun selectWeakTop2PrioritizesUnexploredUnderThreeAttempts() {
        val stats = listOf(
            HangulStatEntity("${HangulSyllable.KEY_PREFIX_STRUCT}S1_V_NO", 5, 40f, 1L),
            HangulStatEntity("${HangulSyllable.KEY_PREFIX_STRUCT}S2_H_NO", 4, 45f, 1L),
            HangulStatEntity("${HangulSyllable.KEY_PREFIX_STRUCT}S3_C_NO", 1, 90f, 1L),
            HangulStatEntity("${HangulSyllable.KEY_PREFIX_STRUCT}S4_V_YES", 3, 60f, 1L),
            HangulStatEntity("${HangulSyllable.KEY_PREFIX_STRUCT}S5_H_YES", 3, 70f, 1L),
            HangulStatEntity("${HangulSyllable.KEY_PREFIX_STRUCT}S6_C_YES", 2, 95f, 1L),
        )
        val top2 = SessionPlanner.selectWeakTop2(stats)
        assertEquals(listOf(HangulStructureType.S3_C_NO, HangulStructureType.S6_C_YES), top2)
    }

    @Test
    fun selectWeakTop2PicksLowestEmaWhenAllExplored() {
        val stats = listOf(
            HangulStatEntity("${HangulSyllable.KEY_PREFIX_STRUCT}S1_V_NO", 4, 88f, 1L),
            HangulStatEntity("${HangulSyllable.KEY_PREFIX_STRUCT}S2_H_NO", 4, 58f, 1L),
            HangulStatEntity("${HangulSyllable.KEY_PREFIX_STRUCT}S3_C_NO", 3, 75f, 1L),
            HangulStatEntity("${HangulSyllable.KEY_PREFIX_STRUCT}S4_V_YES", 5, 81f, 1L),
            HangulStatEntity("${HangulSyllable.KEY_PREFIX_STRUCT}S5_H_YES", 6, 52f, 1L),
            HangulStatEntity("${HangulSyllable.KEY_PREFIX_STRUCT}S6_C_YES", 4, 67f, 1L),
        )
        val top2 = SessionPlanner.selectWeakTop2(stats)
        assertEquals(listOf(HangulStructureType.S5_H_YES, HangulStructureType.S2_H_NO), top2)
    }

    @Test
    fun dailyMixTargetsWeakTop2AndDeprioritizesRecentChars() {
        val stats = listOf(
            HangulStatEntity("${HangulSyllable.KEY_PREFIX_STRUCT}S1_V_NO", 5, 85f, 1L),
            HangulStatEntity("${HangulSyllable.KEY_PREFIX_STRUCT}S2_H_NO", 5, 85f, 1L),
            HangulStatEntity("${HangulSyllable.KEY_PREFIX_STRUCT}S3_C_NO", 5, 50f, 1L),
            HangulStatEntity("${HangulSyllable.KEY_PREFIX_STRUCT}S4_V_YES", 5, 85f, 1L),
            HangulStatEntity("${HangulSyllable.KEY_PREFIX_STRUCT}S5_H_YES", 5, 55f, 1L),
            HangulStatEntity("${HangulSyllable.KEY_PREFIX_STRUCT}S6_C_YES", 5, 85f, 1L),
        )
        val recentChars = setOf("과", "놔", "돠", "롸", "곡", "녹")
        val plan = SessionPlanner.buildDailyMixPlan(
            targetMinutes = 10,
            tier = SkillTier.BEGINNER,
            corpus = sampleCorpus,
            stats = stats,
            recentChars = recentChars,
            seed = 42L,
        )
        val warmup = plan.filterIsInstance<SessionCard.WarmupCard>()
        val singleChars = plan.filterIsInstance<SessionCard.SingleCharCard>()
        val words = plan.filterIsInstance<SessionCard.WordCard>()
        val sentences = plan.filterIsInstance<SessionCard.SentenceCard>()

        assertEquals(1, warmup.size)
        assertEquals(3, warmup.first().patterns.size)
        assertEquals(6, singleChars.size)
        assertEquals(2, words.size)
        assertEquals(1, sentences.size)

        val weakStructNames = setOf("S3_C_NO", "S5_H_YES")
        val weakCount = singleChars.count { it.structureType in weakStructNames }
        // 6 * 0.65 = 3.9 -> 4 chars (66.7%)
        assertEquals(4, weakCount)
        assertTrue(
            "Recent weak chars should be deprioritized when enough fresh chars exist",
            singleChars.filter { it.structureType in weakStructNames }.none { it.targetChar in recentChars },
        )
    }

    @Test
    fun weakFocusPlanReturnsTargetStructureCharsAndMatchingWords() {
        val cards = SessionPlanner.buildWeakFocusPlan(
            structure = HangulStructureType.S3_C_NO,
            corpus = sampleCorpus,
            recentChars = setOf("과"),
            seed = 7L,
        )
        val singleChars = cards.filterIsInstance<SessionCard.SingleCharCard>()
        assertEquals(6, singleChars.size)
        assertTrue(singleChars.all { it.structureType == HangulStructureType.S3_C_NO.name })
        assertTrue(singleChars.none { it.targetChar == "과" })
        assertTrue(singleChars.all { HangulDecomposer.decompose(it.targetChar.first())?.structureType == HangulStructureType.S3_C_NO })
    }

    @Test
    fun skillTierEvaluatorRespectsBoundaries() {
        assertEquals(SkillTier.BEGINNER, SkillTierEvaluator.evaluate(4, 90f, 90f))
        assertEquals(SkillTier.BEGINNER, SkillTierEvaluator.evaluate(5, 71.9f, 71.9f))
        assertEquals(SkillTier.INTERMEDIATE, SkillTierEvaluator.evaluate(5, 72f, null))
        assertEquals(SkillTier.INTERMEDIATE, SkillTierEvaluator.evaluate(14, 95f, 95f))
        assertEquals(SkillTier.INTERMEDIATE, SkillTierEvaluator.evaluate(15, 80f, 81.9f))
        assertEquals(SkillTier.ADVANCED, SkillTierEvaluator.evaluate(15, 75f, 82f))
    }
}
