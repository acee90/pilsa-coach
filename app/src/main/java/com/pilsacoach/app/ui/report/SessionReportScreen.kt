package com.pilsacoach.app.ui.report

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pilsacoach.app.core.database.MetricAverageItem
import com.pilsacoach.app.core.database.ScoreDistribution
import com.pilsacoach.app.core.database.SessionReportData
import com.pilsacoach.app.ui.components.BeforeAfterStrokeCard
import com.pilsacoach.app.ui.theme.CanvasPaper
import com.pilsacoach.app.ui.theme.CoachRed
import com.pilsacoach.app.ui.theme.InkPrimary
import com.pilsacoach.app.ui.theme.PilsaShape
import com.pilsacoach.app.ui.theme.PrintGreen
import com.pilsacoach.app.ui.theme.PrintLine
import com.pilsacoach.app.ui.theme.PrintLineFaint
import com.pilsacoach.app.ui.theme.ScoreGood
import com.pilsacoach.app.ui.theme.ScoreWarn
import com.pilsacoach.app.ui.theme.SurfaceElevated
import com.pilsacoach.app.ui.theme.SurfaceTint
import com.pilsacoach.app.ui.theme.TextMuted
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val EaseOutExpo = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
private val TierSteadyColor = Color(0xFF3B7A67)
private val TierGoodColor = Color(0xFF7FB3A1)

private data class DistributionTier(
    val label: String,
    val range: String,
    val count: Int,
    val color: Color,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SessionReportScreen(
    onGoHome: () -> Unit,
    onOpenAnalytics: () -> Unit,
    viewModel: SessionReportViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = CanvasPaper,
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding(),
    ) { innerPadding ->
        val report = uiState.report
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = PrintGreen)
            }
            return@Scaffold
        }
        if (report == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("리포트를 불러오지 못했어요.", style = MaterialTheme.typography.titleMedium)
                    Button(onClick = onGoHome) { Text("홈으로") }
                }
            }
            return@Scaffold
        }

        SessionReportContent(
            report = report,
            onGoHome = onGoHome,
            onOpenAnalytics = onOpenAnalytics,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SessionReportContent(
    report: SessionReportData,
    onGoHome: () -> Unit,
    onOpenAnalytics: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val reduceMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }

    var isSkipped by remember(report.sessionId) { mutableStateOf(reduceMotion) }
    var isSettled by remember(report.sessionId) { mutableStateOf(reduceMotion) }

    val targetRingSweep = (report.averageScore / 100f).coerceIn(0f, 1f)
    val screenAlpha = remember(report.sessionId) { Animatable(if (reduceMotion) 0.4f else 1f) }
    val headerProgress = remember(report.sessionId) { Animatable(0f) }
    val topRuleProgress = remember(report.sessionId) { Animatable(0f) }
    val heroProgress = remember(report.sessionId) { Animatable(0f) }
    val ringProgress = remember(report.sessionId) { Animatable(0f) }
    val animatedScore = remember(report.sessionId) { Animatable(0f) }
    val rankProgress = remember(report.sessionId) { Animatable(0f) }
    val distCardProgress = remember(report.sessionId) { Animatable(0f) }
    val distBarProgress = remember(report.sessionId) { Animatable(0f) }
    val tierProgress = remember(report.sessionId) { List(4) { Animatable(0f) } }
    val metricsCardProgress = remember(report.sessionId) { Animatable(0f) }
    val metricProgress = remember(report.sessionId) { List(5) { Animatable(0f) } }
    val secondaryProgress = remember(report.sessionId) { Animatable(0f) }
    val footerProgress = remember(report.sessionId) { Animatable(0f) }

    LaunchedEffect(report.sessionId, isSkipped) {
        if (isSkipped) {
            headerProgress.snapTo(1f)
            topRuleProgress.snapTo(1f)
            heroProgress.snapTo(1f)
            ringProgress.snapTo(targetRingSweep)
            animatedScore.snapTo(report.averageScore)
            rankProgress.snapTo(1f)
            distCardProgress.snapTo(1f)
            distBarProgress.snapTo(1f)
            tierProgress.forEach { it.snapTo(1f) }
            metricsCardProgress.snapTo(1f)
            metricProgress.forEach { it.snapTo(1f) }
            secondaryProgress.snapTo(1f)
            footerProgress.snapTo(1f)
            if (reduceMotion) {
                screenAlpha.animateTo(1f, tween(durationMillis = 180))
            } else {
                screenAlpha.snapTo(1f)
            }
            isSettled = true
            return@LaunchedEffect
        }

        // 0–360ms: 헤더 & 상단 인쇄선
        launch { headerProgress.animateTo(1f, tween(durationMillis = 280, easing = EaseOutExpo)) }
        launch { topRuleProgress.animateTo(1f, tween(durationMillis = 360, easing = EaseOutExpo)) }

        // 200–920ms: 히어로 카드 + 원형 랭크 링 + 점수 카운트업
        launch {
            delay(200)
            heroProgress.animateTo(1f, tween(durationMillis = 340, easing = EaseOutExpo))
        }
        launch {
            delay(200)
            ringProgress.animateTo(targetRingSweep, tween(durationMillis = 720, easing = EaseOutExpo))
        }
        launch {
            delay(200)
            animatedScore.animateTo(report.averageScore, tween(durationMillis = 680, easing = EaseOutExpo))
        }

        // 760–1060ms: 랭크 문자 안착 + 촉각 피드백
        launch {
            delay(760)
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            rankProgress.animateTo(1f, tween(durationMillis = 300, easing = EaseOutExpo))
        }

        // 980–1525ms: 4구간 판정 분포
        launch {
            delay(980)
            distCardProgress.animateTo(1f, tween(durationMillis = 280, easing = EaseOutExpo))
        }
        launch {
            delay(980)
            distBarProgress.animateTo(1f, tween(durationMillis = 440, easing = EaseOutExpo))
        }
        tierProgress.forEachIndexed { index, anim ->
            launch {
                delay(1060L + index * 75L)
                anim.animateTo(1f, tween(durationMillis = 240, easing = EaseOutExpo))
            }
        }

        // 1320–2000ms: 5대 기하 지표 정산 막대
        launch {
            delay(1320)
            metricsCardProgress.animateTo(1f, tween(durationMillis = 260, easing = EaseOutExpo))
        }
        metricProgress.forEachIndexed { index, anim ->
            launch {
                delay(1380L + index * 70L)
                anim.animateTo(1f, tween(durationMillis = 340, easing = EaseOutExpo))
            }
        }

        // 1680–2060ms: 구조 변화 · 칭찬 · Day 1 비교 · 액션 버튼
        launch {
            delay(1680)
            secondaryProgress.animateTo(1f, tween(durationMillis = 300, easing = EaseOutExpo))
        }
        launch {
            delay(1760)
            footerProgress.animateTo(1f, tween(durationMillis = 300, easing = EaseOutExpo))
        }

        delay(2060)
        isSettled = true
    }

    val rank = ReportRank.fromScore(report.averageScore)
    val isWarn = report.averageScore < 70f
    val elapsedMinutes = (report.elapsedMillis / 60_000L).toInt()
    val elapsedSeconds = ((report.elapsedMillis % 60_000L) / 1_000L).toInt()
    val riseHeroPx = with(density) { 12.dp.toPx() }
    val riseSoftPx = with(density) { 8.dp.toPx() }

    Box(
        modifier = modifier
            .graphicsLayer { alpha = screenAlpha.value }
            .pointerInput(report.sessionId, isSettled) {
                if (!isSettled) {
                    awaitPointerEventScope {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        isSkipped = true
                    }
                }
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Spacer(modifier = Modifier.height(6.dp))

            // 1. 헤더 + 인쇄선
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = headerProgress.value
                        translationY = (1f - headerProgress.value) * riseSoftPx
                    },
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "오늘의 연습 리포트",
                            style = MaterialTheme.typography.titleLarge,
                            color = PrintGreen,
                        )
                        Text(
                            text = "오늘의 ${report.targetMinutes}분 코스 완료",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextMuted,
                        )
                    }
                    Surface(
                        color = if (report.streakDays > 0) ScoreGood.copy(alpha = 0.14f) else SurfaceTint,
                        shape = PilsaShape,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocalFireDepartment,
                                contentDescription = null,
                                tint = if (report.streakDays > 0) ScoreGood else TextMuted,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "${report.streakDays}일 연속",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (report.streakDays > 0) ScoreGood else TextMuted,
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.5.dp)
                        .graphicsLayer {
                            scaleX = topRuleProgress.value
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        }
                        .background(PrintGreen),
                )
            }

            // 2. 대형 랭크 링 + 종합 점수 히어로 카드
            Surface(
                color = SurfaceElevated,
                shape = PilsaShape,
                border = BorderStroke(1.dp, PrintLine),
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = heroProgress.value
                        translationY = (1f - heroProgress.value) * riseHeroPx
                    },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                ) {
                    // 원형 랭크 링
                    Box(
                        modifier = Modifier.size(116.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        val accentColor = if (isWarn) CoachRed else PrintGreen
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokeWidthPx = 9.dp.toPx()
                            val inset = strokeWidthPx / 2f
                            val arcSize = Size(size.width - strokeWidthPx, size.height - strokeWidthPx)
                            val topLeft = Offset(inset, inset)
                            drawArc(
                                color = SurfaceTint,
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidthPx, cap = StrokeCap.Butt),
                            )
                            drawArc(
                                color = accentColor,
                                startAngle = -90f,
                                sweepAngle = 360f * ringProgress.value,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidthPx, cap = StrokeCap.Butt),
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.graphicsLayer {
                                val p = rankProgress.value
                                val scale = 1.38f - (0.38f * p)
                                scaleX = scale
                                scaleY = scale
                                alpha = p
                            },
                        ) {
                            Text(
                                text = rank.letter,
                                fontSize = 44.sp,
                                lineHeight = 46.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (rank == ReportRank.C) CoachRed else PrintGreen,
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontFeatureSettings = "tnum",
                                ),
                            )
                            Text(
                                text = rank.koreanLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = TextMuted,
                            )
                        }
                    }

                    // 종합 점수 + 직전 대비 변화 + 메타
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "종합 점수",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextMuted,
                        )
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = animatedScore.value.roundToInt().toString(),
                                fontSize = 44.sp,
                                lineHeight = 46.sp,
                                fontWeight = FontWeight.Bold,
                                color = InkPrimary,
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontFeatureSettings = "tnum",
                                ),
                            )
                            Text(
                                text = "/ 100",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextMuted,
                                modifier = Modifier.padding(bottom = 6.dp),
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            report.previousAverageScore?.let { prevAvg ->
                                val diff = (report.averageScore - prevAvg).roundToInt()
                                val deltaText = when {
                                    diff > 0 -> "이전 대비 +${diff}점"
                                    diff < 0 -> "이전 대비 ${diff}점"
                                    else -> "이전과 동일"
                                }
                                val deltaColor = when {
                                    diff > 0 -> ScoreGood
                                    diff < 0 -> ScoreWarn
                                    else -> TextMuted
                                }
                                Surface(
                                    color = deltaColor.copy(alpha = 0.12f),
                                    shape = PilsaShape,
                                ) {
                                    Text(
                                        text = deltaText,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFeatureSettings = "tnum",
                                        ),
                                        fontWeight = FontWeight.SemiBold,
                                        color = deltaColor,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }

                        Text(
                            text = "완료 ${report.completedChars}자 · 참고 소요 ${elapsedMinutes}분 ${elapsedSeconds}초",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum",
                            ),
                            color = TextMuted,
                        )
                    }
                }
            }

            // 3. 4구간 판정 분포 카드 (Cytus / DJMAX 스타일)
            if (report.scoreDistribution.total > 0) {
                ScoreDistributionCard(
                    distribution = report.scoreDistribution,
                    barProgress = distBarProgress.value,
                    tierProgress = tierProgress.map { it.value },
                    modifier = Modifier.graphicsLayer {
                        alpha = distCardProgress.value
                        translationY = (1f - distCardProgress.value) * riseSoftPx
                    },
                )
            }

            // 4. 5대 기하 지표 정산 카드
            if (report.metricAverages.isNotEmpty()) {
                MetricBreakdownCard(
                    metrics = report.metricAverages,
                    barProgress = metricProgress.map { it.value },
                    modifier = Modifier.graphicsLayer {
                        alpha = metricsCardProgress.value
                        translationY = (1f - metricsCardProgress.value) * riseSoftPx
                    },
                )
            }

            // 5. 조합 변화 + 구체적 칭찬 메시지
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = secondaryProgress.value
                        translationY = (1f - secondaryProgress.value) * riseSoftPx
                    },
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (report.structureDeltas.isNotEmpty()) {
                    Surface(
                        color = SurfaceTint,
                        shape = PilsaShape,
                        border = BorderStroke(1.dp, PrintLine),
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
                                        else -> PrintGreen
                                    }
                                    Surface(
                                        color = SurfaceElevated,
                                        shape = PilsaShape,
                                        border = BorderStroke(1.dp, PrintLine),
                                    ) {
                                        Text(
                                            text = "${item.structure.representativeChar} ${item.structure.shortLabel} · ${item.todayScore.roundToInt()}점$deltaLabel",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFeatureSettings = "tnum",
                                            ),
                                            color = color,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (report.praiseMessages.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        report.praiseMessages.forEach { msg ->
                            Surface(
                                color = SurfaceTint,
                                shape = PilsaShape,
                                border = BorderStroke(1.dp, PrintLine),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = InkPrimary,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                )
                            }
                        }
                    }
                }
            }

            // 6. Day 1 진단 원본 vs 오늘 비교 + 하단 버튼
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = footerProgress.value
                        translationY = (1f - footerProgress.value) * riseSoftPx
                    },
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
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
                        shape = PilsaShape,
                        border = BorderStroke(1.dp, PrintLine),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                    ) {
                        Text("약점 분석 보기", color = PrintGreen)
                    }
                    Button(
                        onClick = onGoHome,
                        shape = PilsaShape,
                        colors = ButtonDefaults.buttonColors(containerColor = PrintGreen),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                    ) {
                        Text("홈으로 돌아가기")
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))
        }

        // 애니메이션 진행 중에만 하단 중앙에 조용한 스킵 안내
        AnimatedVisibility(
            visible = !isSettled,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp),
        ) {
            Surface(
                color = SurfaceElevated.copy(alpha = 0.92f),
                shape = PilsaShape,
                border = BorderStroke(1.dp, PrintLineFaint),
            ) {
                Text(
                    text = "화면을 탭하면 바로 보기",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun ScoreDistributionCard(
    distribution: ScoreDistribution,
    barProgress: Float,
    tierProgress: List<Float>,
    modifier: Modifier = Modifier,
) {
    val tiers = listOf(
        DistributionTier("완벽", "90+", distribution.perfectCount, PrintGreen),
        DistributionTier("안정", "80+", distribution.steadyCount, TierSteadyColor),
        DistributionTier("양호", "70+", distribution.goodCount, TierGoodColor),
        DistributionTier("보완", "<70", distribution.polishCount, CoachRed),
    )

    Surface(
        color = SurfaceElevated,
        shape = PilsaShape,
        border = BorderStroke(1.dp, PrintLine),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("글자 판정 분포", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                Text(
                    text = "총 ${distribution.total}자 평가",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = TextMuted,
                )
            }

            // 누적 비율 바
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(PilsaShape)
                    .background(SurfaceTint),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = barProgress
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        },
                ) {
                    tiers.forEach { tier ->
                        if (tier.count > 0) {
                            Box(
                                modifier = Modifier
                                    .weight(tier.count.toFloat())
                                    .fillMaxHeight()
                                    .background(tier.color),
                            )
                        }
                    }
                }
            }

            // 4칸 카운터
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                tiers.forEachIndexed { index, tier ->
                    val p = tierProgress.getOrElse(index) { 1f }
                    val scale = 0.86f + 0.14f * p
                    Surface(
                        color = SurfaceTint,
                        shape = PilsaShape,
                        border = BorderStroke(1.dp, PrintLineFaint),
                        modifier = Modifier
                            .weight(1f)
                            .graphicsLayer {
                                alpha = p
                                scaleX = scale
                                scaleY = scale
                            },
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = tier.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = tier.color,
                            )
                            Text(
                                text = tier.count.toString(),
                                fontSize = 20.sp,
                                lineHeight = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = InkPrimary,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFeatureSettings = "tnum",
                                ),
                            )
                            Text(
                                text = tier.range,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFeatureSettings = "tnum",
                                ),
                                color = TextMuted,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricBreakdownCard(
    metrics: List<MetricAverageItem>,
    barProgress: List<Float>,
    modifier: Modifier = Modifier,
) {
    val maxScore = metrics.maxOfOrNull { it.averageScore } ?: 0f

    Surface(
        color = SurfaceElevated,
        shape = PilsaShape,
        border = BorderStroke(1.dp, PrintLine),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("5대 기하 지표", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                if (metrics.any { it.averageScore < 70f }) {
                    Text(
                        text = "빨강 = 보완 권장",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = CoachRed,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                metrics.forEachIndexed { index, item ->
                    val isWeak = item.averageScore < 70f
                    val isTop = !isWeak && item.averageScore == maxScore
                    val barColor = when {
                        isWeak -> CoachRed
                        isTop -> PrintGreen
                        else -> TierSteadyColor
                    }
                    val textColor = when {
                        isWeak -> CoachRed
                        isTop -> PrintGreen
                        else -> InkPrimary
                    }
                    val fillFraction = (item.averageScore / 100f).coerceIn(0f, 1f)
                    val animFraction = barProgress.getOrElse(index) { 1f }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = item.metric.shortLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = textColor,
                            modifier = Modifier.width(44.dp),
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(8.dp)
                                .clip(PilsaShape)
                                .background(SurfaceTint),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fillFraction)
                                    .fillMaxHeight()
                                    .graphicsLayer {
                                        scaleX = animFraction
                                        transformOrigin = TransformOrigin(0f, 0.5f)
                                    }
                                    .background(barColor),
                            )
                        }
                        Text(
                            text = item.averageScore.roundToInt().toString(),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFeatureSettings = "tnum",
                            ),
                            fontWeight = FontWeight.Bold,
                            color = textColor,
                            modifier = Modifier.width(28.dp),
                        )
                    }
                }
            }
        }
    }
}
