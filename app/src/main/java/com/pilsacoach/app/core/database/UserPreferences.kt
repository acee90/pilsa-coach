package com.pilsacoach.app.core.database

enum class GuideMode {
    SKELETON,
    ORIGINAL_FAINT,
}

enum class GridType {
    QUAD,
    NINE,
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
) {
    companion object {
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
