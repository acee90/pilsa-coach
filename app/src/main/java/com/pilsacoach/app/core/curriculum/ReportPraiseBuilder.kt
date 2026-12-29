package com.pilsacoach.app.core.curriculum

import com.pilsacoach.app.core.hangul.HangulStructureType
import com.pilsacoach.app.core.scoring.ScoringMetric
import kotlin.math.roundToInt

data class ImprovementHighlight(
    val targetChar: String,
    val metric: ScoringMetric,
    val delta: Float,
)

/**
 * docs/03-tech-spec.md §9.4 4단계 우선순위 구체적 칭찬 메시지 생성기.
 * 최대 2줄의 구체적이고 따뜻한 칭찬을 반환한다.
 */
object ReportPraiseBuilder {

    fun buildMessages(
        bestImprovement: ImprovementHighlight?,
        newlyPassed80Structures: List<HangulStructureType>,
        sentenceLineConsistent: Boolean,
        targetMinutes: Int,
        maxMessages: Int = 2,
    ): List<String> {
        val messages = ArrayList<String>()

        if (bestImprovement != null && bestImprovement.delta >= 3f) {
            val deltaInt = bestImprovement.delta.roundToInt().coerceAtLeast(1)
            messages.add(
                "지난 세션보다 '${bestImprovement.targetChar}'의 ${bestImprovement.metric.displayName}이 +${deltaInt}점 올랐어요!",
            )
        }

        if (messages.size < maxMessages && newlyPassed80Structures.isNotEmpty()) {
            val struct = newlyPassed80Structures.first()
            messages.add("오늘 '${struct.displayName}' 조합에서 처음으로 80점을 넘겼어요.")
        }

        if (messages.size < maxMessages && sentenceLineConsistent) {
            messages.add("줄맞춤과 글자 크기 균형이 아주 안정적이에요.")
        }

        if (messages.isEmpty()) {
            messages.add("오늘 목표 분량 ${targetMinutes}분 코스를 꾸준히 완주했어요!")
        }

        return messages.take(maxMessages)
    }
}
