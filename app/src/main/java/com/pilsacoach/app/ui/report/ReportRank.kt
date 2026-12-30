package com.pilsacoach.app.ui.report

enum class ReportRank(val letter: String, val koreanLabel: String) {
    S("S", "우수"),
    A("A", "양호"),
    B("B", "안정"),
    C("C", "완주");

    companion object {
        fun fromScore(score: Float): ReportRank = when {
            score >= 90f -> S
            score >= 80f -> A
            score >= 70f -> B
            else -> C
        }
    }
}
