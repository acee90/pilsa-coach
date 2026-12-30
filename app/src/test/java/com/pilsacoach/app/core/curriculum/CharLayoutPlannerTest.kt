package com.pilsacoach.app.core.curriculum

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class CharLayoutPlannerTest {

    private fun chars(text: String) = text.map { SessionCard.SingleCharCard(it.toString(), "") }

    private fun layouts(cards: List<SessionCard>) = cards.filterIsInstance<SessionCard.SingleCharCard>()
        .associate { it.targetChar to it.layout }

    @Test
    fun `점수가 없으면 모두 연습장이다`() {
        val cards = chars("달별몸값")
        assertEquals(cards, CharLayoutPlanner.assign(cards, emptyMap()))
    }

    @Test
    fun `70점 미만은 크게 비교, 이상은 단계별, 점수가 없으면 연습장이다`() {
        val result = CharLayoutPlanner.assign(chars("달별몸"), mapOf("달" to 69.9f, "별" to 70f))
        assertEquals(
            mapOf("몸" to CharLayout.SHEET, "달" to CharLayout.COMPARE, "별" to CharLayout.STAGES),
            layouts(result),
        )
    }

    @Test
    fun `한 글자만 놓는 배치는 각각 넷 중 하나까지만 쓰고 가장 필요한 글자를 고른다`() {
        val scores = mapOf("달" to 60f, "별" to 40f, "몸" to 55f, "값" to 75f, "길" to 92f, "솔" to 80f)
        val result = layouts(CharLayoutPlanner.assign(chars("달별몸값길솔"), scores))
        assertEquals(CharLayout.COMPARE, result["별"])
        assertEquals(CharLayout.STAGES, result["길"])
        assertEquals(4, result.values.count { it == CharLayout.SHEET })
    }

    @Test
    fun `글자 카드끼리만 순서를 바꾸고 나머지 카드는 제자리에 둔다`() {
        val warmup = SessionCard.WarmupCard(listOf(WarmupPattern.CIRCLES))
        val word = SessionCard.WordCard("바람")
        val result = CharLayoutPlanner.assign(listOf(warmup) + chars("달별몸") + word, mapOf("달" to 90f, "별" to 30f))
        assertEquals(warmup, result.first())
        assertEquals(word, result.last())
        assertEquals(listOf("몸", "별", "달"), result.filterIsInstance<SessionCard.SingleCharCard>().map { it.targetChar })
    }

    @Test
    fun `처음 쓰는 글자는 같은 구조의 점수로 판단하고 써 본 글자는 자기 점수를 쓴다`() {
        val cards = listOf("달", "별", "코").map {
            SessionCard.SingleCharCard(it, if (it == "코") "S2_H_NO" else "S4_V_YES")
        }
        val scores = CharLayoutPlanner.scoresFor(cards, mapOf("달" to 90f), mapOf("STRUCT:S4_V_YES" to 55f))
        assertEquals(mapOf("달" to 90f, "별" to 55f), scores)
    }

    @Test
    fun `배치 정보가 없던 때 저장한 카드도 읽는다`() {
        val old = Json.decodeFromString<SessionCard.SingleCharCard>("""{"targetChar":"달","structureType":"LVT"}""")
        assertEquals(CharLayout.SHEET, old.layout)
    }
}
