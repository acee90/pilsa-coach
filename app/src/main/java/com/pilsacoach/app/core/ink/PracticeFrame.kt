package com.pilsacoach.app.core.ink

import com.pilsacoach.app.core.database.PracticeCellSize

/**
 * 연습 화면을 둘러싼 조작부의 고정 크기(dp)와 그 안에 놓이는 연습 면의 크기.
 *
 * 연습 면은 도구가 위에 있을 때의 높이와 왼쪽에 있을 때의 폭 중 작은 쪽에 맞춘다.
 * 그래서 도구 위치를 바꿔도 칸 배치, 글자 수, 이미 쓴 글씨의 자리가 그대로이다.
 */
data class PracticeFrame(val widthPx: Int, val heightPx: Int, val density: Float) {

    private val widthDp get() = widthPx / density
    val isCompact: Boolean get() = widthDp < COMPACT_WIDTH_DP
    val railDp: Float get() = if (isCompact) 80f else 108f
    val compareDp: Float get() = if (isCompact) 152f else 224f

    val pageWidthPx: Float get() = widthPx - railDp * density
    fun pageHeightPx(compare: Boolean): Float =
        heightPx - (HEADER_DP + TOOLBAR_DP + PALM_DP + if (compare) compareDp else 0f) * density

    fun metrics(size: PracticeCellSize, pxPerMm: Float) = PageMetrics(
        width = pageWidthPx,
        height = pageHeightPx(compare = false),
        compareHeight = compareDp * density,
        cellSize = size.cellMm * pxPerMm,
        density = density,
    )

    companion object {
        const val COMPACT_WIDTH_DP = 600f
        const val HEADER_DP = 88f
        const val TOOLBAR_DP = 77f

        /** 손바닥이 닿는 아래쪽 여백. 버튼을 두지 않는다. */
        const val PALM_DP = 24f
    }
}
