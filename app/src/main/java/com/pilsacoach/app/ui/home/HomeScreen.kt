package com.pilsacoach.app.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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

@Composable
fun HomeScreen(
    onOpenSession: (Long) -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenCustomTexts: () -> Unit,
    onOpenSandbox: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = CanvasPaper,
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding(),
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 28.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // 상단 바
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "필사코치",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = InkNavy,
                    )
                    Surface(
                        color = SurfaceWarm,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, BorderPaper),
                    ) {
                        Text(
                            text = uiState.skillTier.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            color = InkNavy,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        color = if (uiState.streakDays > 0) ScoreGood.copy(alpha = 0.14f) else SurfaceWarm,
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocalFireDepartment,
                                contentDescription = null,
                                tint = if (uiState.streakDays > 0) ScoreGood else GuideMuted,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "${uiState.streakDays}일 연속",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (uiState.streakDays > 0) ScoreGood else GuideMuted,
                            )
                        }
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "설정",
                            tint = InkNavy,
                        )
                    }
                }
            }

            // 메인 오늘 연습 카드
            Surface(
                color = SurfaceElevated,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, BorderPaper),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (uiState.todayGoalMet) "오늘 할당량을 완료했어요!" else "오늘의 맞춤 필사",
                                style = MaterialTheme.typography.titleLarge,
                                color = if (uiState.todayGoalMet) ScoreGood else InkPrimary,
                            )
                            Text(
                                text = "현재 폰트: ${uiState.selectedFont?.displayName?.substringBefore(" (") ?: "나눔바른펜"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = GuideMuted,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(5, 10, 15).forEach { minutes ->
                                FilterChip(
                                    selected = uiState.targetMinutes == minutes,
                                    onClick = { viewModel.selectQuotaMinutes(minutes) },
                                    label = { Text("${minutes}분") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = InkNavy,
                                        selectedLabelColor = SurfaceElevated,
                                    ),
                                )
                            }
                        }
                    }

                    val spec = uiState.quotaSpec
                    Surface(
                        color = SurfaceWarm,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            RoutinePreviewStep("워밍업", "${spec.warmupStrokes}획")
                            RoutinePreviewStep("약점 글자", "${spec.charCount}자")
                            RoutinePreviewStep("단어", "${spec.wordCount}개")
                            RoutinePreviewStep("줄맞춤 문장", "${spec.sentenceCount}줄")
                        }
                    }

                    uiState.resumableSession?.let { resumable ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            val progress = if (resumable.totalCards > 0) {
                                resumable.currentCardIndex.toFloat() / resumable.totalCards.toFloat()
                            } else 0f
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "진행 중인 세션이 있어요",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = InkNavy,
                                )
                                Text(
                                    text = "${resumable.currentCardIndex} / ${resumable.totalCards}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = GuideMuted,
                                )
                            }
                            LinearProgressIndicator(
                                progress = { progress.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = InkNavy,
                                trackColor = BorderPaper,
                            )
                        }
                    }

                    Button(
                        onClick = { viewModel.startOrResumeDailySession(onOpenSession) },
                        enabled = !uiState.isStartingSession,
                        colors = ButtonDefaults.buttonColors(containerColor = InkNavy),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                    ) {
                        Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        val ctaText = when {
                            uiState.isStartingSession -> "세션 준비 중..."
                            uiState.resumableSession != null -> {
                                val r = uiState.resumableSession!!
                                "이어하기 (${r.currentCardIndex}/${r.totalCards})"
                            }
                            uiState.todayGoalMet -> "추가 연습 시작하기"
                            else -> "오늘 연습 시작하기"
                        }
                        Text(ctaText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // 약점 Top 2 카드
            Surface(
                color = SurfaceWarm,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, BorderPaper),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("현재 집중할 약점 조합 Top 2", style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(
                            onClick = onOpenAnalytics,
                            border = BorderStroke(1.dp, BorderPaper),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text("전체 분석", color = InkNavy)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        uiState.weakTop2.forEach { item ->
                            Surface(
                                color = SurfaceElevated,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, ScoreWarn.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        viewModel.startWeakFocusSession(item.structure, onOpenSession)
                                    },
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = item.structure.representativeChar.toString(),
                                            fontSize = 28.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = InkNavy,
                                        )
                                        Text(
                                            text = item.emaScore?.let { "${it.roundToInt()}점" } ?: "미측정",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = ScoreWarn,
                                        )
                                    }
                                    Text(
                                        text = item.structure.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = InkPrimary,
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = "집중 연습 시작",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = InkNavy,
                                        )
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                            contentDescription = null,
                                            tint = InkNavy,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 보조 진입 카드 행
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ShortcutCard(
                    title = "내 문장 필사",
                    subtitle = "직접 입력 (로컬 비공개)",
                    icon = Icons.Default.TextFields,
                    onClick = onOpenCustomTexts,
                    modifier = Modifier.weight(1f),
                )
                ShortcutCard(
                    title = "자유 캔버스",
                    subtitle = "3칸·단어·문장 자유 테스트",
                    icon = Icons.Default.EditNote,
                    onClick = onOpenSandbox,
                    modifier = Modifier.weight(1f),
                )
                ShortcutCard(
                    title = "약점 분석",
                    subtitle = "6대 구조·자모 랭킹",
                    icon = Icons.Default.BarChart,
                    onClick = onOpenAnalytics,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun RoutinePreviewStep(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, color = InkNavy)
        Text(label, style = MaterialTheme.typography.labelSmall, color = GuideMuted)
    }
}

@Composable
private fun ShortcutCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = SurfaceWarm,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, BorderPaper),
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = InkNavy)
            Text(title, style = MaterialTheme.typography.titleMedium, color = InkPrimary)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = GuideMuted)
        }
    }
}
