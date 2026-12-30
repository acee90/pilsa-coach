package com.pilsacoach.app.core.database

enum class GuideMode {
    SKELETON,
    ORIGINAL_FAINT,
}

enum class GridType {
    QUAD,
    NINE,
}

/** 연습 면에 인쇄되는 무늬. 칸 배치와 글자 수는 어떤 노트에서도 같다. */
enum class PaperType(val displayName: String, val hint: String) {
    GRID("칸", "글자 비율을 맞추기 쉬워요"),
    LINED("줄", "공책처럼 이어 쓰기 좋아요"),
    DOTTED("점", "선이 적어 글씨가 잘 보여요"),
}

/** 도구 버튼 자리. 손바닥이 닿는 아래쪽은 고를 수 없다. */
enum class ToolPosition(val displayName: String, val hint: String) {
    TOP("위", "익숙한 자리라 찾기 쉬워요"),
    LEFT("왼쪽", "왼손으로 누르기 편해요"),
}

/**
 * 연습 칸 크기. 화면 해상도와 무관하게 실제 mm로 맞춘다.
 */
enum class PracticeCellSize(val displayName: String, val cellMm: Float, val hint: String) {
    SMALL("작게", 10f, "평소 글씨 크기에 가까워요"),
    MEDIUM("보통", 13f, "모양을 잡기 편한 크기예요"),
    LARGE("크게", 16f, "획을 하나씩 살피기 좋아요"),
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
    val paperType: PaperType = PaperType.GRID,
    val toolPosition: ToolPosition = ToolPosition.TOP,
    val practiceCellSize: PracticeCellSize = PracticeCellSize.MEDIUM,
    /** 연습 세션의 펜 굵기. 시중 펜과 같은 mm 단위이며 칸 크기와 무관하게 유지된다. */
    val penWidthMm: Float = DEFAULT_PEN_WIDTH_MM,
) {
    /** 연습 중 설정창에서 바꾸는 값이 모두 추천값(기본값)인지. 글씨체는 폰트 저장소가 따로 관리한다. */
    val isPracticeRecommended: Boolean get() = this == withPracticeRecommended()

    fun withPracticeRecommended(): UserPreferences = withPracticeSettingsOf(UserPreferences())

    /** 연습 화면 설정만 [other]의 값으로 바꾼다. 하루 목표처럼 다른 설정은 그대로 둔다. */
    fun withPracticeSettingsOf(other: UserPreferences): UserPreferences = copy(
        paperType = other.paperType,
        toolPosition = other.toolPosition,
        practiceCellSize = other.practiceCellSize,
        penWidthMm = other.penWidthMm,
        stabilizationRatio = other.stabilizationRatio,
        guideMode = other.guideMode,
        gridType = other.gridType,
        guideOpacity = other.guideOpacity,
    )

    companion object {
        /** 예전 '화면 스타일' 값을 노트 종류로 옮긴다. 줄노트를 쓰던 사람은 줄이 이어진다. */
        fun paperTypeFrom(saved: String?, legacyStyle: String?): PaperType =
            PaperType.entries.firstOrNull { it.name == saved }
                ?: if (legacyStyle == "NOTEBOOK") PaperType.LINED else PaperType.GRID

        /** 예전 '왼쪽 도구' 스타일을 도구 위치로 옮긴다. */
        fun toolPositionFrom(saved: String?, legacyStyle: String?): ToolPosition =
            ToolPosition.entries.firstOrNull { it.name == saved }
                ?: if (legacyStyle == "RAIL") ToolPosition.LEFT else ToolPosition.TOP

        /** 볼펜·젤펜에서 흔한 심 굵기. */
        val PEN_WIDTHS_MM = listOf(0.3f, 0.38f, 0.5f, 0.7f, 1.0f)
        const val DEFAULT_PEN_WIDTH_MM = 0.5f
        const val MIN_BRUSH_SIZE_DP = 2f
        const val MAX_BRUSH_SIZE_DP = 14f
        const val DEFAULT_BRUSH_SIZE_DP = 6f
        const val DEFAULT_STABILIZATION_RATIO = 0.45f
        const val MIN_GUIDE_OPACITY = 0.20f
        const val MAX_GUIDE_OPACITY = 0.90f
        const val DEFAULT_GUIDE_OPACITY = 0.50f
        const val DEFAULT_DAILY_MINUTES = 10
        val ALLOWED_DAILY_MINUTES = setOf(5, 10, 15)
    }
}
