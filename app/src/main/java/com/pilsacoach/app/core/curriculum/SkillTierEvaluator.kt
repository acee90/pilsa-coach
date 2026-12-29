package com.pilsacoach.app.core.curriculum

/**
 * 누적 완료 세션 수와 최근 평균 점수 기반 숙련도 티어 판정기.
 */
object SkillTierEvaluator {

    const val INTERMEDIATE_MIN_SESSIONS = 5
    const val INTERMEDIATE_MIN_AVG = 72f
    const val ADVANCED_MIN_SESSIONS = 15
    const val ADVANCED_MIN_AVG = 82f

    fun evaluate(
        completedSessions: Int,
        recent30Avg: Float?,
        recent50Avg: Float?,
    ): SkillTier = when {
        completedSessions >= ADVANCED_MIN_SESSIONS && (recent50Avg ?: 0f) >= ADVANCED_MIN_AVG ->
            SkillTier.ADVANCED
        completedSessions >= INTERMEDIATE_MIN_SESSIONS && (recent30Avg ?: 0f) >= INTERMEDIATE_MIN_AVG ->
            SkillTier.INTERMEDIATE
        else ->
            SkillTier.BEGINNER
    }
}
