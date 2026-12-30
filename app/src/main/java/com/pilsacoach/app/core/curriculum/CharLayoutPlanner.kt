package com.pilsacoach.app.core.curriculum

import com.pilsacoach.app.core.hangul.HangulSyllable

/**
 * 한 글자 카드에 화면 배치를 정한다.
 * - 지난 점수([scoresFor])가 [COMPARE_BELOW]점 미만인 글자는 크게 비교, 그 이상은 단계별, 점수가 없으면 연습장.
 * - 한 글자만 놓는 배치가 세션을 다 차지하지 않도록 각각 전체 글자의 1/4까지만 쓰고 나머지는 연습장에 모은다.
 */
object CharLayoutPlanner {

    const val COMPARE_BELOW = 70f

    /**
     * 글자별 점수. 세션은 최근에 쓴 글자를 피해 고르므로 처음 나오는 글자가 많다.
     * 그런 글자는 같은 구조(예: 세로모음+받침)의 점수로 대신한다.
     */
    fun scoresFor(
        chars: List<SessionCard.SingleCharCard>,
        ownScores: Map<String, Float>,
        statScores: Map<String, Float>,
    ): Map<String, Float> = chars.mapNotNull { card ->
        val score = ownScores[card.targetChar] ?: statScores[HangulSyllable.KEY_PREFIX_STRUCT + card.structureType]
        score?.let { card.targetChar to it }
    }.toMap()

    /** 결과 순서는 연습장 → 크게 비교 → 단계별 → 나머지 카드 그대로이다. 세션 계획에 저장되므로 이어 해도 바뀌지 않는다. */
    fun assign(cards: List<SessionCard>, lastScores: Map<String, Float>): List<SessionCard> {
        val chars = cards.filterIsInstance<SessionCard.SingleCharCard>()
        if (chars.isEmpty()) return cards
        val quota = (chars.size / 4).coerceAtLeast(1)
        val scored = chars.mapNotNull { card -> lastScores[card.targetChar]?.let { card.targetChar to it } }
        val compare = scored.filter { it.second < COMPARE_BELOW }.sortedBy { it.second }
            .take(quota).map { it.first }.toSet()
        val stages = scored.filter { it.second >= COMPARE_BELOW }.sortedByDescending { it.second }
            .take(quota).map { it.first }.toSet()
        val arranged = chars.map { card ->
            card.copy(
                layout = when (card.targetChar) {
                    in compare -> CharLayout.COMPARE
                    in stages -> CharLayout.STAGES
                    else -> CharLayout.SHEET
                },
            )
        }.sortedBy { it.layout.ordinal }
        val next = arranged.iterator()
        return cards.map { if (it is SessionCard.SingleCharCard) next.next() else it }
    }
}
