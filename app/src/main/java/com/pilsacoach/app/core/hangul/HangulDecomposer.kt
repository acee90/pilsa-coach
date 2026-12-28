package com.pilsacoach.app.core.hangul

/**
 * 분해된 완성형 한글 음절 정보.
 */
data class HangulSyllable(
    val char: Char,
    val choIndex: Int,
    val jungIndex: Int,
    val jongIndex: Int,
    val choChar: Char,
    val jungChar: Char,
    val jongChar: Char?,
    val structureType: HangulStructureType,
) {
    /**
     * HangulStat EMA 갱신 키 목록.
     * - STRUCT:<S1_V_NO..S6_C_YES>
     * - CHO:<자모>
     * - JUNG:<자모>
     * - JONG:<자모> (받침이 있을 때만)
     */
    fun statKeys(): List<String> = buildList(4) {
        add("${KEY_PREFIX_STRUCT}${structureType.name}")
        add("${KEY_PREFIX_CHO}$choChar")
        add("${KEY_PREFIX_JUNG}$jungChar")
        if (jongChar != null) {
            add("${KEY_PREFIX_JONG}$jongChar")
        }
    }

    companion object {
        const val KEY_PREFIX_STRUCT = "STRUCT:"
        const val KEY_PREFIX_CHO = "CHO:"
        const val KEY_PREFIX_JUNG = "JUNG:"
        const val KEY_PREFIX_JONG = "JONG:"
    }
}

/**
 * 완성형 한글 유니코드(0xAC00..0xD7A3) 분해기 및 6대 조합 구조 분류기.
 */
object HangulDecomposer {

    private const val HANGUL_BASE = 0xAC00
    private const val HANGUL_END = 0xD7A3
    private const val JUNG_COUNT = 21
    private const val JONG_COUNT = 28

    val CHOSEONG: List<Char> = listOf(
        'ㄱ', 'ㄲ', 'ㄴ', 'ㄷ', 'ㄸ', 'ㄹ', 'ㅁ', 'ㅂ', 'ㅃ',
        'ㅅ', 'ㅆ', 'ㅇ', 'ㅈ', 'ㅉ', 'ㅊ', 'ㅋ', 'ㅌ', 'ㅍ', 'ㅎ',
    )

    val JUNGSEONG: List<Char> = listOf(
        'ㅏ', 'ㅐ', 'ㅑ', 'ㅒ', 'ㅓ', 'ㅔ', 'ㅕ', 'ㅖ', 'ㅗ', 'ㅘ', 'ㅙ',
        'ㅚ', 'ㅛ', 'ㅜ', 'ㅝ', 'ㅞ', 'ㅟ', 'ㅠ', 'ㅡ', 'ㅢ', 'ㅣ',
    )

    val JONGSEONG: List<Char?> = listOf(
        null, 'ㄱ', 'ㄲ', 'ㄳ', 'ㄴ', 'ㄵ', 'ㄶ', 'ㄷ', 'ㄹ', 'ㄺ', 'ㄻ', 'ㄼ', 'ㄽ', 'ㄾ',
        'ㄿ', 'ㅀ', 'ㅁ', 'ㅂ', 'ㅄ', 'ㅅ', 'ㅆ', 'ㅇ', 'ㅈ', 'ㅊ', 'ㅋ', 'ㅌ', 'ㅍ', 'ㅎ',
    )

    // 세로모음: ㅏ(0), ㅐ(1), ㅑ(2), ㅒ(3), ㅓ(4), ㅔ(5), ㅕ(6), ㅖ(7), ㅣ(20)
    private val VERTICAL_JUNG_INDICES = setOf(0, 1, 2, 3, 4, 5, 6, 7, 20)

    // 가로모음: ㅗ(8), ㅛ(12), ㅜ(13), ㅠ(17), ㅡ(18)
    private val HORIZONTAL_JUNG_INDICES = setOf(8, 12, 13, 17, 18)

    // 복합모음: ㅘ(9), ㅙ(10), ㅚ(11), ㅝ(14), ㅞ(15), ㅟ(16), ㅢ(19)
    private val COMPOUND_JUNG_INDICES = setOf(9, 10, 11, 14, 15, 16, 19)

    fun isHangulSyllable(ch: Char): Boolean = ch.code in HANGUL_BASE..HANGUL_END

    fun decompose(ch: Char): HangulSyllable? {
        val code = ch.code
        if (code !in HANGUL_BASE..HANGUL_END) return null

        val sIndex = code - HANGUL_BASE
        val choIndex = sIndex / (JUNG_COUNT * JONG_COUNT)
        val jungIndex = (sIndex % (JUNG_COUNT * JONG_COUNT)) / JONG_COUNT
        val jongIndex = sIndex % JONG_COUNT

        val hasJong = jongIndex > 0
        val structure = classifyStructure(jungIndex, hasJong)

        return HangulSyllable(
            char = ch,
            choIndex = choIndex,
            jungIndex = jungIndex,
            jongIndex = jongIndex,
            choChar = CHOSEONG[choIndex],
            jungChar = JUNGSEONG[jungIndex],
            jongChar = JONGSEONG[jongIndex],
            structureType = structure,
        )
    }

    fun classifyStructure(jungIndex: Int, hasJong: Boolean): HangulStructureType {
        return when {
            jungIndex in VERTICAL_JUNG_INDICES ->
                if (hasJong) HangulStructureType.S4_V_YES else HangulStructureType.S1_V_NO
            jungIndex in HORIZONTAL_JUNG_INDICES ->
                if (hasJong) HangulStructureType.S5_H_YES else HangulStructureType.S2_H_NO
            jungIndex in COMPOUND_JUNG_INDICES ->
                if (hasJong) HangulStructureType.S6_C_YES else HangulStructureType.S3_C_NO
            else ->
                if (hasJong) HangulStructureType.S6_C_YES else HangulStructureType.S3_C_NO
        }
    }
}
