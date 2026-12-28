package com.pilsacoach.app.core.font

import com.pilsacoach.app.core.database.entities.FontProfileEntity

/**
 * SIL OFL 1.1 내장 한글 폰트 4종 메타데이터.
 * 미지원 글리프는 11,172자 완비 폰트인 [FALLBACK_FONT_ID](마루 부리 Regular)로 자동 폴백한다.
 */
object BundledFonts {
    const val FALLBACK_FONT_ID = "maruburi_regular"
    const val DEFAULT_FONT_ID = "nanum_barunpen_regular"

    fun seedEntities(nowMillis: Long = System.currentTimeMillis()): List<FontProfileEntity> = listOf(
        FontProfileEntity(
            id = FALLBACK_FONT_ID,
            displayName = "마루 부리 (정자 명조)",
            storagePath = "fonts/MaruBuri-Regular.ttf",
            licenseNote = "NAVER Corp. · SIL OFL 1.1 (11,172자)",
            isUserImported = false,
            isSelected = false,
            createdAt = nowMillis,
        ),
        FontProfileEntity(
            id = DEFAULT_FONT_ID,
            displayName = "나눔바른펜 (단정 펜글씨)",
            storagePath = "fonts/NanumBarunpenR.ttf",
            licenseNote = "NAVER Corp. · SIL OFL 1.1",
            isUserImported = false,
            isSelected = true,
            createdAt = nowMillis + 1,
        ),
        FontProfileEntity(
            id = "nanum_handwriting_pen",
            displayName = "나눔손글씨 펜 (감성 손글씨)",
            storagePath = "fonts/NanumPenScript-Regular.ttf",
            licenseNote = "NAVER Corp. / Sandoll · SIL OFL 1.1",
            isUserImported = false,
            isSelected = false,
            createdAt = nowMillis + 2,
        ),
        FontProfileEntity(
            id = "gowun_dodum_regular",
            displayName = "고운돋움 (깔끔한 민부리)",
            storagePath = "fonts/GowunDodum-Regular.ttf",
            licenseNote = "Yanghee Ryu · SIL OFL 1.1 (11,172자)",
            isUserImported = false,
            isSelected = false,
            createdAt = nowMillis + 3,
        ),
    )
}
