package com.pilsacoach.app.core.database

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UserPreferencesTest {

    @Test
    fun `예전 화면 스타일을 노트와 도구 위치로 이어받는다`() {
        fun migrated(style: String?) =
            UserPreferences.paperTypeFrom(null, style) to UserPreferences.toolPositionFrom(null, style)
        assertEquals(PaperType.LINED to ToolPosition.TOP, migrated("NOTEBOOK"))
        assertEquals(PaperType.GRID to ToolPosition.LEFT, migrated("RAIL"))
        assertEquals(PaperType.GRID to ToolPosition.TOP, migrated("WORKBOOK"))
        assertEquals(PaperType.GRID to ToolPosition.TOP, migrated("REVIEW_TOP"))
        assertEquals(PaperType.GRID to ToolPosition.TOP, migrated(null))
    }

    @Test
    fun `새로 고른 값이 예전 스타일보다 우선한다`() {
        assertEquals(PaperType.DOTTED, UserPreferences.paperTypeFrom("DOTTED", "NOTEBOOK"))
        assertEquals(ToolPosition.TOP, UserPreferences.toolPositionFrom("TOP", "RAIL"))
    }

    @Test
    fun `추천값으로 맞춰도 연습 화면 밖의 설정은 그대로이다`() {
        val changed = UserPreferences(
            paperType = PaperType.DOTTED,
            penWidthMm = 1.0f,
            guideOpacity = 0.2f,
            allowFingerTesting = true,
        )
        assertFalse(changed.isPracticeRecommended)
        val reset = changed.withPracticeRecommended()
        assertTrue(reset.isPracticeRecommended)
        assertTrue(reset.allowFingerTesting)
        assertEquals(changed, reset.withPracticeSettingsOf(changed))
    }
}
