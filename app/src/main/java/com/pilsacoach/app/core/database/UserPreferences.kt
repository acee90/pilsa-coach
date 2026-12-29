package com.pilsacoach.app.core.database

enum class GuideMode {
    SKELETON,
    ORIGINAL_FAINT,
}

enum class GridType {
    QUAD,
    NINE,
}

/** 연습 화면 구성 방식. 사용자가 설정과 연습 화면에서 언제든 바꿀 수 있다. */
enum class PracticeStyle(val displayName: String, val description: String) {
    WORKBOOK("연습장", "여러 글자를 한 장에 모아 써요"),
    REVIEW_TOP("크게 비교", "위에서 크게 보고 아래에 써요"),
    NOTEBOOK("줄노트", "공책처럼 끊김 없이 이어 써요"),
    RAIL("왼쪽 도구", "모든 버튼을 왼쪽에 모아요"),
}

/**
 * 연습 칸 크기. 화면 해상도와 무관하게 실제 mm로 맞춘다.
 */
enum class PracticeCellSize(val displayName: String, val cellMm: Float) {
    SMALL("작게", 10f),
    MEDIUM("보통", 13f),
    LARGE("크게", 16f),
}

data class UserPreferences(
    val brushSizeDp: Float = DEFAULT_BRUSH_SIZE_DP,
    val stabilizationRatio: Float = DEFAULT_STABILIZATION_RATIO,
    val guideMode: GuideMode = GuideMode.SKELETON,
    val guideOpacity: Float = DEFAULT_GUIDE_OPACITY,
    val gridType: GridType = GridType.QUAD,
    val allowFingerTesting: Boolean = false,
    val dailyTargetMinutes: Int = DEFAULT_DAILY_MINUTES,
    val onboardingCompleted: Boolean = false,
    val practiceStyle: PracticeStyle = PracticeStyle.WORKBOOK,
    val practiceCellSize: PracticeCellSize = PracticeCellSize.MEDIUM,
    /** 연습 세션의 펜 굵기. 시중 펜과 같은 mm 단위이며 칸 크기와 무관하게 유지된다. */
    val penWidthMm: Float = DEFAULT_PEN_WIDTH_MM,
) {
    companion object {
        /** 볼펜·젤펜에서 흔한 심 굵기. */
        val PEN_WIDTHS_MM = listOf(0.3f, 0.38f, 0.5f, 0.7f, 1.0f)
        const val DEFAULT_PEN_WIDTH_MM = 0.5f
        const val MIN_BRUSH_SIZE_DP = 2f
        const val MAX_BRUSH_SIZE_DP = 14f
        const val DEFAULT_BRUSH_SIZE_DP = 6f
        const val DEFAULT_STABILIZATION_RATIO = 0.45f
        const val MIN_GUIDE_OPACITY = 0.10f
        const val MAX_GUIDE_OPACITY = 0.80f
        const val DEFAULT_GUIDE_OPACITY = 0.35f
        const val DEFAULT_DAILY_MINUTES = 10
        val ALLOWED_DAILY_MINUTES = setOf(5, 10, 15)
    }
}
