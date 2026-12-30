package com.pilsacoach.app.core.database

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.userPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "pilsa_user_preferences",
)

@Singleton
class UserPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val BRUSH_SIZE_DP = floatPreferencesKey("brush_size_dp")
        val STABILIZATION_RATIO = floatPreferencesKey("stabilization_ratio")
        val GUIDE_MODE = stringPreferencesKey("guide_mode")
        val GUIDE_OPACITY = floatPreferencesKey("guide_opacity")
        val GRID_TYPE = stringPreferencesKey("grid_type")
        val ALLOW_FINGER_TESTING = booleanPreferencesKey("allow_finger_testing")
        val DAILY_TARGET_MINUTES = intPreferencesKey("daily_target_minutes")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        /** 예전 '화면 스타일'. 새로 쓰지 않고 노트·도구 위치를 이어받을 때만 읽는다. */
        val LEGACY_PRACTICE_STYLE = stringPreferencesKey("practice_style")
        val PAPER_TYPE = stringPreferencesKey("paper_type")
        val TOOL_POSITION = stringPreferencesKey("tool_position")
        val PRACTICE_CELL_SIZE = stringPreferencesKey("practice_cell_size")
        val PEN_WIDTH_MM = floatPreferencesKey("pen_width_mm")
    }

    val preferences: Flow<UserPreferences> = context.userPrefsDataStore.data.map { prefs ->
        val guideMode = prefs[Keys.GUIDE_MODE]
            ?.let { raw -> runCatching { GuideMode.valueOf(raw) }.getOrNull() }
            ?: GuideMode.SKELETON
        val gridType = prefs[Keys.GRID_TYPE]
            ?.let { raw -> runCatching { GridType.valueOf(raw) }.getOrNull() }
            ?: GridType.QUAD
        val dailyMinutes = (prefs[Keys.DAILY_TARGET_MINUTES] ?: UserPreferences.DEFAULT_DAILY_MINUTES)
            .let { if (it in UserPreferences.ALLOWED_DAILY_MINUTES) it else UserPreferences.DEFAULT_DAILY_MINUTES }
        UserPreferences(
            brushSizeDp = (prefs[Keys.BRUSH_SIZE_DP] ?: UserPreferences.DEFAULT_BRUSH_SIZE_DP)
                .coerceIn(UserPreferences.MIN_BRUSH_SIZE_DP, UserPreferences.MAX_BRUSH_SIZE_DP),
            stabilizationRatio = (prefs[Keys.STABILIZATION_RATIO] ?: UserPreferences.DEFAULT_STABILIZATION_RATIO)
                .coerceIn(0f, 1f),
            guideMode = guideMode,
            guideOpacity = (prefs[Keys.GUIDE_OPACITY] ?: UserPreferences.DEFAULT_GUIDE_OPACITY)
                .coerceIn(UserPreferences.MIN_GUIDE_OPACITY, UserPreferences.MAX_GUIDE_OPACITY),
            gridType = gridType,
            allowFingerTesting = prefs[Keys.ALLOW_FINGER_TESTING] ?: false,
            dailyTargetMinutes = dailyMinutes,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            paperType = UserPreferences.paperTypeFrom(prefs[Keys.PAPER_TYPE], prefs[Keys.LEGACY_PRACTICE_STYLE]),
            toolPosition = UserPreferences.toolPositionFrom(
                prefs[Keys.TOOL_POSITION],
                prefs[Keys.LEGACY_PRACTICE_STYLE],
            ),
            practiceCellSize = prefs[Keys.PRACTICE_CELL_SIZE]
                ?.let { raw -> runCatching { PracticeCellSize.valueOf(raw) }.getOrNull() }
                ?: PracticeCellSize.MEDIUM,
            penWidthMm = prefs[Keys.PEN_WIDTH_MM]?.takeIf { it in UserPreferences.PEN_WIDTHS_MM }
                ?: UserPreferences.DEFAULT_PEN_WIDTH_MM,
        )
    }

    suspend fun setBrushSizeDp(value: Float) {
        context.userPrefsDataStore.edit {
            it[Keys.BRUSH_SIZE_DP] = value.coerceIn(
                UserPreferences.MIN_BRUSH_SIZE_DP,
                UserPreferences.MAX_BRUSH_SIZE_DP,
            )
        }
    }

    suspend fun setStabilizationRatio(value: Float) {
        context.userPrefsDataStore.edit {
            it[Keys.STABILIZATION_RATIO] = value.coerceIn(0f, 1f)
        }
    }

    suspend fun setGuideMode(mode: GuideMode) {
        context.userPrefsDataStore.edit {
            it[Keys.GUIDE_MODE] = mode.name
        }
    }

    suspend fun setGuideOpacity(opacity: Float) {
        context.userPrefsDataStore.edit {
            it[Keys.GUIDE_OPACITY] = opacity.coerceIn(
                UserPreferences.MIN_GUIDE_OPACITY,
                UserPreferences.MAX_GUIDE_OPACITY,
            )
        }
    }

    suspend fun setGridType(gridType: GridType) {
        context.userPrefsDataStore.edit {
            it[Keys.GRID_TYPE] = gridType.name
        }
    }

    suspend fun setPaperType(paper: PaperType) {
        context.userPrefsDataStore.edit { it[Keys.PAPER_TYPE] = paper.name }
    }

    suspend fun setToolPosition(position: ToolPosition) {
        context.userPrefsDataStore.edit { it[Keys.TOOL_POSITION] = position.name }
    }

    /** 연습 화면 설정을 한 번에 바꾼다. 추천값으로 맞추거나 되돌릴 때 중간 상태가 보이지 않게 한다. */
    suspend fun setPracticeSettings(target: UserPreferences) {
        context.userPrefsDataStore.edit {
            it[Keys.PAPER_TYPE] = target.paperType.name
            it[Keys.TOOL_POSITION] = target.toolPosition.name
            it[Keys.PRACTICE_CELL_SIZE] = target.practiceCellSize.name
            it[Keys.PEN_WIDTH_MM] = target.penWidthMm
            it[Keys.STABILIZATION_RATIO] = target.stabilizationRatio
            it[Keys.GUIDE_MODE] = target.guideMode.name
            it[Keys.GRID_TYPE] = target.gridType.name
            it[Keys.GUIDE_OPACITY] = target.guideOpacity
        }
    }

    suspend fun setPracticeCellSize(size: PracticeCellSize) {
        context.userPrefsDataStore.edit { it[Keys.PRACTICE_CELL_SIZE] = size.name }
    }

    suspend fun setPenWidthMm(value: Float) {
        context.userPrefsDataStore.edit { it[Keys.PEN_WIDTH_MM] = value }
    }

    suspend fun setAllowFingerTesting(allow: Boolean) {
        context.userPrefsDataStore.edit {
            it[Keys.ALLOW_FINGER_TESTING] = allow
        }
    }

    suspend fun setDailyTargetMinutes(minutes: Int) {
        val safe = if (minutes in UserPreferences.ALLOWED_DAILY_MINUTES) minutes else UserPreferences.DEFAULT_DAILY_MINUTES
        context.userPrefsDataStore.edit {
            it[Keys.DAILY_TARGET_MINUTES] = safe
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.userPrefsDataStore.edit {
            it[Keys.ONBOARDING_COMPLETED] = completed
        }
    }
}
