package com.pilsacoach.app.ui.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pilsacoach.app.core.curriculum.QuotaSpec
import com.pilsacoach.app.core.curriculum.SkillTier
import com.pilsacoach.app.core.database.GridType
import com.pilsacoach.app.core.database.GuideMode
import com.pilsacoach.app.core.ink.PracticeDrawingSurface
import com.pilsacoach.app.ui.theme.BorderPaper
import com.pilsacoach.app.ui.theme.CanvasPaper
import com.pilsacoach.app.ui.theme.GuideMuted
import com.pilsacoach.app.ui.theme.InkNavy
import com.pilsacoach.app.ui.theme.InkPrimary
import com.pilsacoach.app.ui.theme.ScoreWarn
import com.pilsacoach.app.ui.theme.SurfaceElevated
import com.pilsacoach.app.ui.theme.SurfaceWarm

@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentBrush by viewModel.currentBrush.collectAsStateWithLifecycle()
    val density = LocalDensity.current

    LaunchedEffect(density.density) {
        viewModel.onDensityChanged(density.density)
    }
    LaunchedEffect(uiState.completed) {
        if (uiState.completed) onFinished()
    }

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
                .padding(horizontal = 28.dp),
        ) {
            // 상단 진행 헤더
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (uiState.step != OnboardingStep.FONT) {
                        IconButton(onClick = viewModel::prevStep) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "이전 단계",
                                tint = InkNavy,
                            )
                        }
                    }
                    Text(
                        text = "필사코치 시작하기",
                        style = MaterialTheme.typography.titleLarge,
                        color = InkNavy,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${uiState.step.number} / 3",
                        style = MaterialTheme.typography.labelMedium,
                        color = GuideMuted,
                    )
                    if (uiState.step == OnboardingStep.DIAGNOSTIC) {
                        IconButton(onClick = onOpenSettings) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "설정",
                                tint = InkNavy,
                            )
                        }
                    }
                }
            }

            LinearProgressIndicator(
                progress = { uiState.step.number / 3f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = InkNavy,
                trackColor = BorderPaper,
            )

            Spacer(modifier = Modifier.height(24.dp))

            when (uiState.step) {
                OnboardingStep.FONT -> {
                    Text("닮고 싶은 목표 글씨체를 골라주세요", style = MaterialTheme.typography.titleLarge)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "나중에 홈이나 연습 화면에서도 언제든 바꿀 수 있습니다.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = GuideMuted,
                    )
                    Spacer(modifier = Modifier.height(20.dp))

                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        uiState.fonts.filter { !it.isUserImported }.forEach { font ->
                            val selected = font.id == uiState.selectedFontId
                            val composeFont = remember(font.id) {
                                FontFamily(viewModel.resolvePreviewTypeface(font))
                            }
                            Surface(
                                color = if (selected) SurfaceElevated else SurfaceWarm,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) InkNavy else BorderPaper,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.selectFont(font.id) },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(font.displayName, style = MaterialTheme.typography.titleMedium)
                                            if (selected) {
                                                Icon(
                                                    imageVector = Icons.Default.CheckCircle,
                                                    contentDescription = "선택됨",
                                                    tint = InkNavy,
                                                )
                                            }
                                        }
                                        Text(
                                            text = "가 고 과 달 능 관",
                                            fontFamily = composeFont,
                                            fontSize = 30.sp,
                                            color = InkPrimary,
                                        )
                                        Text(
                                            text = font.licenseNote,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = GuideMuted,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = viewModel::nextStep,
                        colors = ButtonDefaults.buttonColors(containerColor = InkNavy),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                    ) {
                        Text("다음 단계로")
                    }
                    Spacer(modifier = Modifier.height(28.dp))
                }

                OnboardingStep.QUOTA -> {
                    Text("하루에 얼마나 연습할까요?", style = MaterialTheme.typography.titleLarge)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "타이머 압박 없이 예상 분량의 카드 세트를 마치면 오늘 스트릭이 인정됩니다.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = GuideMuted,
                    )
                    Spacer(modifier = Modifier.height(24.dp))

                    val options = listOf(
                        Triple(5, "가볍게 시작하기", false),
                        Triple(10, "매일 꾸준히 (추천)", true),
                        Triple(15, "집중해서 다듬기", false),
                    )
                    Column(
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        options.forEach { (minutes, subtitle, recommended) ->
                            val selected = uiState.targetMinutes == minutes
                            val spec = QuotaSpec.forQuotaAndTier(minutes, SkillTier.BEGINNER)
                            Surface(
                                color = if (selected) SurfaceElevated else SurfaceWarm,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) InkNavy else BorderPaper,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.selectQuota(minutes) },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(22.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                text = "하루 ${minutes}분",
                                                fontSize = 22.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = InkNavy,
                                            )
                                            if (recommended) {
                                                Surface(
                                                    color = InkNavy.copy(alpha = 0.12f),
                                                    shape = RoundedCornerShape(6.dp),
                                                ) {
                                                    Text(
                                                        text = "추천",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = InkNavy,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    )
                                                }
                                            }
                                        }
                                        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = InkPrimary)
                                        Text(
                                            text = "초급 구성: 워밍업 + 약점 글자 ${spec.charCount}자 + 단어 ${spec.wordCount}개 + 문장 ${spec.sentenceCount}줄",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = GuideMuted,
                                        )
                                    }
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "선택됨",
                                            tint = InkNavy,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = viewModel::nextStep,
                        colors = ButtonDefaults.buttonColors(containerColor = InkNavy),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                    ) {
                        Text("6글자 초기 진단 시작 (~1분)")
                    }
                    Spacer(modifier = Modifier.height(28.dp))
                }

                OnboardingStep.DIAGNOSTIC -> {
                    val selectedFont = uiState.fonts.firstOrNull { it.id == uiState.selectedFontId }
                    val previewFamily = remember(selectedFont?.id) {
                        selectedFont?.let { FontFamily(viewModel.resolvePreviewTypeface(it)) } ?: FontFamily.Default
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "초기 진단 (${uiState.diagnosticIndex + 1} / 6)",
                                style = MaterialTheme.typography.titleLarge,
                                color = InkNavy,
                            )
                            Text(
                                text = "가이드 없이 평소 쓰듯 아래 빈 칸에 적어주세요. Day 1 비교 원본으로 저장됩니다.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = GuideMuted,
                            )
                        }
                        if (!uiState.allowFingerTesting) {
                            TextButton(onClick = onOpenSettings) {
                                Text("S펜 전용", color = GuideMuted)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // 본보기는 칸 상단 외부에 표시
                    Surface(
                        color = SurfaceWarm,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, BorderPaper),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = uiState.currentStructure.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = InkNavy,
                                )
                                Text(
                                    text = uiState.currentStructure.description,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GuideMuted,
                                )
                            }
                            Text(
                                text = uiState.currentDiagnosticChar.toString(),
                                fontFamily = previewFamily,
                                fontSize = 60.sp,
                                color = InkPrimary,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // 빈 칸 자력 쓰기 캔버스
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.dp, BorderPaper, RoundedCornerShape(16.dp)),
                    ) {
                        val brushSizePx = with(density) { 6.dp.toPx() }
                        PracticeDrawingSurface(
                            slots = uiState.slots,
                            glyphGuides = emptyMap(),
                            fallbackTypefaces = emptyMap(),
                            strokes = uiState.currentStrokes,
                            currentBrush = currentBrush,
                            brushSizePx = brushSizePx,
                            guideMode = GuideMode.SKELETON,
                            guideOpacity = 0f,
                            gridType = GridType.QUAD,
                            isSentenceMode = false,
                            fadedSlotIndices = emptySet(),
                            isManualEraserMode = false,
                            allowFingerForTesting = uiState.allowFingerTesting,
                            onCanvasSizeChanged = viewModel::onCanvasSizeChanged,
                            onGetNextBrush = viewModel::getCurrentBrush,
                            onStrokesFinished = viewModel::onStrokesFinished,
                            onCellStrokeStarted = {},
                            onEraseStart = viewModel::startErase,
                            onEraseAt = viewModel::eraseAt,
                            onEraseEnd = viewModel::endErase,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    uiState.noticeMessage?.let { msg ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(msg, style = MaterialTheme.typography.bodyMedium, color = ScoreWarn)
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = viewModel::clearCurrentChar,
                            border = BorderStroke(1.dp, BorderPaper),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(52.dp),
                        ) {
                            Icon(imageVector = Icons.Default.Refresh, contentDescription = null, tint = InkPrimary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("지우기", color = InkPrimary)
                        }
                        Button(
                            onClick = viewModel::submitCurrentDiagnosticChar,
                            enabled = !uiState.isSaving,
                            colors = ButtonDefaults.buttonColors(containerColor = InkNavy),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp),
                        ) {
                            val label = if (uiState.diagnosticIndex < uiState.diagnosticChars.lastIndex) {
                                "다음 글자 (${uiState.diagnosticIndex + 1}/6)"
                            } else if (uiState.isSaving) {
                                "분석 저장 중..."
                            } else {
                                "진단 완료하고 시작하기"
                            }
                            Text(label)
                        }
                    }

                    // 하단 팜 레스트 여백
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "손목을 편안히 올려둘 수 있는 여백입니다",
                            fontSize = 12.sp,
                            color = GuideMuted.copy(alpha = 0.55f),
                        )
                    }
                }
            }
        }
    }
}
