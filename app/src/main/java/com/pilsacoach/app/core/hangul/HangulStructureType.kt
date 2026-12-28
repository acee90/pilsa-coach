package com.pilsacoach.app.core.hangul

/**
 * 한글 완성형 음절의 조형 난이도에 따른 6대 조합 구조.
 */
enum class HangulStructureType(
    val displayName: String,
    val shortLabel: String,
    val representativeChar: Char,
    val description: String,
    val sampleChars: List<Char>,
) {
    S1_V_NO(
        displayName = "세로모음 민글자",
        shortLabel = "세로 · 무받침",
        representativeChar = '가',
        description = "초성과 세로모음(ㅏ ㅓ ㅣ 등)의 좌우 균형",
        sampleChars = listOf('가', '나', '다', '라', '마', '바', '사', '아', '자', '시', '니', '미'),
    ),
    S2_H_NO(
        displayName = "가로모음 민글자",
        shortLabel = "가로 · 무받침",
        representativeChar = '고',
        description = "초성과 가로모음(ㅗ ㅜ ㅡ 등)의 상하 중심",
        sampleChars = listOf('고', '노', '도', '로', '모', '소', '오', '구', '누', '무', '부', '그'),
    ),
    S3_C_NO(
        displayName = "복합모음 민글자",
        shortLabel = "복합 · 무받침",
        representativeChar = '과',
        description = "초성·가로획·세로획 3요소의 2×2 배치 균형",
        sampleChars = listOf('과', '화', '봐', '와', '좌', '되', '쇠', '외', '위', '귀', '의', '희'),
    ),
    S4_V_YES(
        displayName = "세로모음 + 받침",
        shortLabel = "세로 · 받침",
        representativeChar = '달',
        description = "상단 좌우(초·중성)와 하단 받침의 안정적인 지지",
        sampleChars = listOf('달', '간', '날', '말', '발', '살', '안', '잔', '길', '빛', '님', '별'),
    ),
    S5_H_YES(
        displayName = "가로모음 + 받침",
        shortLabel = "가로 · 받침",
        representativeChar = '능',
        description = "초성·가로모음·받침 3단 수직 비례와 간격",
        sampleChars = listOf('능', '공', '동', '몽', '봉', '송', '용', '중', '꿈', '눈', '문', '숨'),
    ),
    S6_C_YES(
        displayName = "복합모음 + 받침",
        shortLabel = "복합 · 받침",
        representativeChar = '관',
        description = "복합모음과 받침이 결합된 고밀도 공간 분배",
        sampleChars = listOf('관', '광', '권', '완', '원', '월', '환', '황', '괼', '된', '쉴', '흰'),
    ),
}
