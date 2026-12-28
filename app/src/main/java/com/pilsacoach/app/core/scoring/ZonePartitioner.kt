package com.pilsacoach.app.core.scoring

import com.pilsacoach.app.core.hangul.HangulStructureType
import com.pilsacoach.app.core.ink.CellRect
import com.pilsacoach.app.core.skeleton.NormalizedPoint

enum class ZoneRole {
    CHO,
    JUNG,
    JONG,
    GENERIC,
}

data class ZoneSpec(
    val rect: CellRect,
    val label: String,
    val role: ZoneRole,
)

data class ZoneBalanceEvaluation(
    val l1Error: Float,
    val worstZone: ZoneSpec,
    val worstUserRatio: Float,
    val worstRefRatio: Float,
)

/**
 * docs/03-tech-spec.md §6.4 기반 S1~S6 구조별 영역 분할기.
 * 고정 비율이 아닌 기준 폰트 스켈레톤의 실제 점유 비율 R_z 대비 사용자 비율 U_z를 비교한다.
 */
object ZonePartitioner {

    fun zonesFor(structureType: HangulStructureType?): List<ZoneSpec> {
        return when (structureType) {
            HangulStructureType.S1_V_NO -> listOf(
                ZoneSpec(CellRect(0f, 0f, 0.5f, 1f), "초성(좌)", ZoneRole.CHO),
                ZoneSpec(CellRect(0.5f, 0f, 1f, 1f), "세로모음(우)", ZoneRole.JUNG),
            )
            HangulStructureType.S2_H_NO -> listOf(
                ZoneSpec(CellRect(0f, 0f, 1f, 0.5f), "초성(상)", ZoneRole.CHO),
                ZoneSpec(CellRect(0f, 0.5f, 1f, 1f), "가로모음(하)", ZoneRole.JUNG),
            )
            HangulStructureType.S3_C_NO -> listOf(
                ZoneSpec(CellRect(0f, 0f, 0.5f, 0.5f), "초성(좌상)", ZoneRole.CHO),
                ZoneSpec(CellRect(0.5f, 0f, 1f, 0.5f), "모음(우상)", ZoneRole.JUNG),
                ZoneSpec(CellRect(0f, 0.5f, 0.5f, 1f), "가로모음(좌하)", ZoneRole.JUNG),
                ZoneSpec(CellRect(0.5f, 0.5f, 1f, 1f), "세로모음(우하)", ZoneRole.JUNG),
            )
            HangulStructureType.S4_V_YES -> listOf(
                ZoneSpec(CellRect(0f, 0f, 0.5f, 0.6f), "초성(좌상)", ZoneRole.CHO),
                ZoneSpec(CellRect(0.5f, 0f, 1f, 0.6f), "세로모음(우상)", ZoneRole.JUNG),
                ZoneSpec(CellRect(0f, 0.6f, 1f, 1f), "받침(하)", ZoneRole.JONG),
            )
            HangulStructureType.S5_H_YES -> listOf(
                ZoneSpec(CellRect(0f, 0f, 1f, 0.36f), "초성(상)", ZoneRole.CHO),
                ZoneSpec(CellRect(0f, 0.36f, 1f, 0.66f), "가로모음(중)", ZoneRole.JUNG),
                ZoneSpec(CellRect(0f, 0.66f, 1f, 1f), "받침(하)", ZoneRole.JONG),
            )
            HangulStructureType.S6_C_YES -> listOf(
                ZoneSpec(CellRect(0f, 0f, 0.5f, 0.6f), "초성(좌상)", ZoneRole.CHO),
                ZoneSpec(CellRect(0.5f, 0f, 1f, 0.6f), "모음(우상)", ZoneRole.JUNG),
                ZoneSpec(CellRect(0f, 0.6f, 0.5f, 1f), "받침(좌하)", ZoneRole.JONG),
                ZoneSpec(CellRect(0.5f, 0.6f, 1f, 1f), "받침(우하)", ZoneRole.JONG),
            )
            null -> listOf(
                ZoneSpec(CellRect(0f, 0f, 0.5f, 0.5f), "좌상", ZoneRole.GENERIC),
                ZoneSpec(CellRect(0.5f, 0f, 1f, 0.5f), "우상", ZoneRole.GENERIC),
                ZoneSpec(CellRect(0f, 0.5f, 0.5f, 1f), "좌하", ZoneRole.GENERIC),
                ZoneSpec(CellRect(0.5f, 0.5f, 1f, 1f), "우하", ZoneRole.GENERIC),
            )
        }
    }

    fun evaluate(
        structureType: HangulStructureType?,
        refPoints: List<NormalizedPoint>,
        userPoints: List<NormalizedPoint>,
    ): ZoneBalanceEvaluation {
        val zones = zonesFor(structureType)
        val refRatios = computeRatios(zones, refPoints)
        val userRatios = computeRatios(zones, userPoints)

        var l1Sum = 0f
        var worstIdx = 0
        var worstDiff = -1f
        for (i in zones.indices) {
            val diff = kotlin.math.abs(userRatios[i] - refRatios[i])
            l1Sum += diff
            if (diff > worstDiff) {
                worstDiff = diff
                worstIdx = i
            }
        }

        return ZoneBalanceEvaluation(
            l1Error = (l1Sum * 0.5f).coerceIn(0f, 1f),
            worstZone = zones[worstIdx],
            worstUserRatio = userRatios[worstIdx],
            worstRefRatio = refRatios[worstIdx],
        )
    }

    fun computeRatios(zones: List<ZoneSpec>, points: List<NormalizedPoint>): FloatArray {
        val counts = FloatArray(zones.size)
        if (points.isEmpty()) return counts

        var assigned = 0f
        for (pt in points) {
            val x = pt.x.coerceIn(0f, 1f)
            val y = pt.y.coerceIn(0f, 1f)
            val idx = zones.indexOfFirst { spec ->
                val r = spec.rect
                val xMatch = (x >= r.left && x < r.right) || (r.right >= 1f && x == 1f)
                val yMatch = (y >= r.top && y < r.bottom) || (r.bottom >= 1f && y == 1f)
                xMatch && yMatch
            }
            if (idx >= 0) {
                counts[idx] += 1f
                assigned += 1f
            }
        }

        if (assigned <= 0f) return counts
        for (i in counts.indices) {
            counts[i] /= assigned
        }
        return counts
    }
}
