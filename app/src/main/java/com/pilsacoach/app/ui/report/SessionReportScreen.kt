package com.pilsacoach.app.ui.report

import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pilsacoach.app.ui.components.BeforeAfterStrokeCard
import com.pilsacoach.app.ui.theme.BorderPaper
import com.pilsacoach.app.ui.theme.CanvasPaper
import com.pilsacoach.app.ui.theme.GuideMuted
import com.pilsacoach.app.ui.theme.InkNavy
import com.pilsacoach.app.ui.theme.InkPrimary
import com.pilsacoach.app.ui.theme.ScoreGood
import com.pilsacoach.app.ui.theme.ScoreWarn
import com.pilsacoach.app.ui.theme.SurfaceElevated
import com.pilsacoach.app.ui.theme.SurfaceWarm
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SessionReportScreen(
    onGoHome: () -> Unit,
    onOpenAnalytics: () -> Unit,
    viewModel: SessionReportViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(uiState.report?.sessionId) {
        if (uiState.report != null) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    Scaffold(
        containerColor = CanvasPaper,
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding(),
    ) { innerPadding ->
        val report = uiState.report
        if (uiState.isLoading) {
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = InkNavy)
            }
            return@Scaffold
        }
        if (report == null) {
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("리포트를 불러오지 못했어요.", style = MaterialTheme.typography.titleMedium)
                    Button(onClick = onGoHome) { Text("홈으로") }
                }
            }
            return@Scaffold
        }

        val animatedAvg by animateIntAsState(
            targetValue = report.averageScore.roundToInt(),
            animationSpec = tween(durationMillis = 480),
            label = "reportAvgScore",
        )
        val elapsedMinutes = (report.elapsedMillis / 60_000L).toInt()
        val elapsedSeconds = ((report.elapsedMillis % 60_000L) / 1_000L).toInt()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 28.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            Text("오늘의 연습 리포트", style = MaterialTheme.typography.titleLarge, color = InkNavy)

            // 메인 점수 + 스트릭 카드
            Surface(
                color = SurfaceElevated,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, BorderPaper),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("평균 점수", style = MaterialTheme.typography.labelMedium, color = GuideMuted)
                            Text(
                                text = "${animatedAvg}점",
                                fontSize = 44.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (report.averageScore >= 80f) ScoreGood else InkNavy,
                            )
                        }
                        Surface(
                            color = ScoreGood.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Default.LocalFireDepartment, contentDescription = null, tint = ScoreGood, modifier = Modifier.size(20.dp))
                                Text(
                                    text = "${report.streakDays}일 연속",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ScoreGood,
                                )
                            }
                        }
                    }

                    Text(
                        text = "완료 글자 ${report.completedChars}자 · 참고 소요 시간 ${elapsedMinutes}분 ${elapsedSeconds}초",
                        style = MaterialTheme.typography.labelSmall,
                        color = GuideMuted,
                    )

                    // 구체적 칭찬 메시지
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        report.praiseMessages.forEach { msg ->
                            Surface(
                                color = SurfaceWarm,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = InkPrimary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                )
                            }
                        }
                    }
                }
            }

            // 6대 구조 변화 칩
            if (report.structureDeltas.isNotEmpty()) {
                Surface(
                    color = SurfaceWarm,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, BorderPaper),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("오늘 연습한 조합 변화", style = MaterialTheme.typography.titleMedium)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            report.structureDeltas.forEach { item ->
                                val deltaLabel = item.deltaFromPrev?.let { d ->
                                    if (d >= 0.5f) " (+${d.roundToInt()})"
                                    else if (d <= -0.5f) " (${d.roundToInt()})"
                                    else ""
                                }.orEmpty()
                                val color = when {
                                    (item.deltaFromPrev ?: 0f) >= 0.5f -> ScoreGood
                                    (item.deltaFromPrev ?: 0f) <= -0.5f -> ScoreWarn
                                    else -> InkNavy
                                }
                                Surface(
                                    color = SurfaceElevated,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, BorderPaper),
                                ) {
                                    Text(
                                        text = "${item.structure.representativeChar} ${item.structure.shortLabel} · ${item.todayScore.roundToInt()}점$deltaLabel",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = color,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Day 1 진단 원본 vs 오늘 비교
            if (report.beforeAfterPairs.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Day 1 진단 원본 vs 오늘", style = MaterialTheme.typography.titleMedium)
                    report.beforeAfterPairs.forEach { pair ->
                        BeforeAfterStrokeCard(pair = pair)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onOpenAnalytics,
                    border = BorderStroke(1.dp, BorderPaper),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(52.dp),
                ) {
                    Text("약점 분석 보기", color = InkNavy)
                }
                Button(
                    onClick = onGoHome,
                    colors = ButtonDefaults.buttonColors(containerColor = InkNavy),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(52.dp),
                ) {
                    Text("홈으로 돌아가기")
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
