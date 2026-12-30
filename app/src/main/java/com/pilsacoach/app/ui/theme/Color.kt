package com.pilsacoach.app.ui.theme

import androidx.compose.ui.graphics.Color

// 공책과 책상에서 가져온 색. 색마다 뜻이 하나씩 있다.
// 초록 = 공책에 인쇄된 것(칸, 본보기, 가이드, 주요 버튼), 검정 = 내가 쓰고 고른 것, 빨강 = 코치가 권하거나 고쳐 주는 것.
val CanvasPaper = Color(0xFFFDFEFC)
val SurfaceTint = Color(0xFFEFF5F1)
val SurfaceElevated = Color(0xFFFFFFFF)
val InkPrimary = Color(0xFF1B1D1C)
val TextMuted = Color(0xFF55605B)

val PrintGreen = Color(0xFF1E5B49)
val PrintLine = Color(0xFFA9CDBF)
val PrintLineFaint = Color(0xFFCFE3DA)
val PrintRule = Color(0xFF9CC6B6)
val PrintDot = Color(0xFF5F9E88)
val PrintIcon = Color(0xFF6FA892)

/** 설정을 열었을 때 줄어든 연습 화면 뒤에 보이는 책상 고무판. */
val DeskMat = Color(0xFF2F6554)

val CoachRed = Color(0xFFB5371F)
val ScoreGood = PrintGreen
val ScoreWarn = CoachRed

// 연습 잔디 히트맵 4단계 초록 농도 및 일일 목표 달성 테두리
val HeatmapLevel0 = Color(0xFFEAF1ED)
val HeatmapLevel1 = Color(0xFFC6E2D6)
val HeatmapLevel2 = Color(0xFF7CB8A3)
val HeatmapLevel3 = Color(0xFF357C66)
val HeatmapGoalBorder = Color(0xFF133F32)
