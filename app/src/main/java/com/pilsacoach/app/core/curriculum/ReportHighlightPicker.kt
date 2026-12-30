package com.pilsacoach.app.core.curriculum

/** 리포트 맨 위에 다시 써 보일 글자를 고른다. */
object ReportHighlightPicker {

    const val MAX_CHARS = 6

    /**
     * 서로 다른 글자 가운데 점수가 높은 [max]개를 골라 쓴 순서대로 돌려준다.
     * [attempts]는 쓴 순서대로 들어와야 하고, 같은 글자는 가장 잘 쓴 한 번만 남긴다.
     */
    fun <T> pick(
        attempts: List<T>,
        charOf: (T) -> String,
        scoreOf: (T) -> Float,
        max: Int = MAX_CHARS,
    ): List<T> = attempts.withIndex()
        .sortedByDescending { scoreOf(it.value) }
        .distinctBy { charOf(it.value) }
        .take(max)
        .sortedBy { it.index }
        .map { it.value }
}
