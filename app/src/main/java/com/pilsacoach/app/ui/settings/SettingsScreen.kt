package com.pilsacoach.app.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pilsacoach.app.core.database.UserPreferences
import com.pilsacoach.app.ui.practice.CellSizePicker
import com.pilsacoach.app.ui.practice.PaperPicker
import com.pilsacoach.app.ui.practice.PenWidthPicker
import com.pilsacoach.app.ui.practice.SettingField
import com.pilsacoach.app.ui.practice.ToolPositionPicker
import com.pilsacoach.app.ui.practice.penWidthHint
import com.pilsacoach.app.ui.practice.pxPerMm
import com.pilsacoach.app.ui.theme.CanvasPaper
import com.pilsacoach.app.ui.theme.InkPrimary
import com.pilsacoach.app.ui.theme.PilsaShape
import com.pilsacoach.app.ui.theme.PrintGreen
import com.pilsacoach.app.ui.theme.PrintLine
import com.pilsacoach.app.ui.theme.SurfaceElevated
import com.pilsacoach.app.ui.theme.SurfaceTint
import com.pilsacoach.app.ui.theme.TextMuted

@Composable
fun SettingsScreen(
    onNavigateBack: () -> Unit,
    onRetakeDiagnostic: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val metrics = LocalContext.current.resources.displayMetrics
    var showLicenseDialog by remember { mutableStateOf(false) }

    val fontPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.importFont(uri)
        }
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
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onNavigateBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "뒤로가기",
                        tint = PrintGreen,
                    )
                }
                Text(
                    text = "설정 및 폰트 관리",
                    style = MaterialTheme.typography.titleLarge,
                    color = PrintGreen,
                )
            }

            // 연습 화면 (연습 중 '화면' 버튼에서도 같은 값을 바꾼다)
            Surface(
                color = CanvasPaper,
                shape = PilsaShape,
                border = BorderStroke(1.dp, PrintLine),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    Text("연습 화면", style = MaterialTheme.typography.titleLarge)
                    SettingField("노트", uiState.paperType.hint) {
                        PaperPicker(uiState.paperType, viewModel::setPaperType)
                    }
                    SettingField("도구 위치", uiState.toolPosition.hint) {
                        ToolPositionPicker(uiState.toolPosition, viewModel::setToolPosition)
                    }
                    SettingField("글씨 크기", uiState.practiceCellSize.hint) {
                        CellSizePicker(uiState.practiceCellSize, viewModel::setPracticeCellSize)
                    }
                    SettingField("펜 굵기 (mm)", penWidthHint(uiState.penWidthMm)) {
                        PenWidthPicker(uiState.penWidthMm, viewModel::setPenWidthMm, pxPerMm(metrics))
                    }
                }
            }

            // 개인 폰트 불러오기 (Android SAF)
            Surface(
                color = SurfaceTint,
                shape = PilsaShape,
                border = BorderStroke(1.dp, PrintLine),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("개인 폰트 불러오기 (로컬 비공개)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "기기에 저장된 TTF/OTF 파일을 앱 내부로 복사해 실시간 중심선 가이드와 함께 연습할 수 있습니다. (최대 30MB, 한글 글리프 포함)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted,
                    )
                    Button(
                        onClick = {
                            fontPicker.launch(
                                arrayOf(
                                    "font/ttf",
                                    "font/otf",
                                    "application/x-font-ttf",
                                    "application/octet-stream",
                                ),
                            )
                        },
                        enabled = !uiState.isImporting,
                        shape = PilsaShape,
                        colors = ButtonDefaults.buttonColors(containerColor = PrintGreen),
                    ) {
                        Icon(imageVector = Icons.Default.UploadFile, contentDescription = null)
                        Spacer(modifier = Modifier.padding(4.dp))
                        Text(if (uiState.isImporting) "불러오는 중..." else "내 폰트(.ttf / .otf) 불러오기")
                    }

                    uiState.statusMessage?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = PrintGreen,
                        )
                    }

                    if (uiState.userFonts.isNotEmpty()) {
                        HorizontalDivider(color = PrintLine)
                        Text("불러온 폰트 목록", style = MaterialTheme.typography.labelMedium)
                        uiState.userFonts.forEach { font ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(font.displayName, color = InkPrimary)
                                    Text(font.licenseNote, style = MaterialTheme.typography.labelSmall)
                                }
                                IconButton(onClick = { viewModel.deleteUserFont(font.id) }) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "삭제",
                                        tint = TextMuted,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 하루 목표 할당량 & 초기 진단 다시 하기
            Surface(
                color = SurfaceTint,
                shape = PilsaShape,
                border = BorderStroke(1.dp, PrintLine),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("하루 목표 할당량", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "타이머 압박 없이 매일 편안하게 마칠 수 있는 카드 분량으로 구성됩니다.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(5, 10, 15).forEach { minutes ->
                            FilterChip(
                                selected = uiState.dailyTargetMinutes == minutes,
                                onClick = { viewModel.setDailyTargetMinutes(minutes) },
                                label = { Text("${minutes}분 코스") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = InkPrimary,
                                    selectedLabelColor = SurfaceElevated,
                                ),
                            )
                        }
                    }
                    HorizontalDivider(color = PrintLine)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("초기 6글자 진단", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "비포/애프터 비교 기준선을 새로 측정하고 싶을 때 다시 진행할 수 있어요.",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                            )
                        }
                        OutlinedButton(
                            onClick = onRetakeDiagnostic,
                            shape = PilsaShape,
                            border = BorderStroke(1.dp, PrintLine),
                        ) {
                            Text("다시 하기", color = PrintGreen)
                        }
                    }
                }
            }

            // 입력 설정 (개발/테스트용 손가락 필기 허용)
            Surface(
                color = SurfaceTint,
                shape = PilsaShape,
                border = BorderStroke(1.dp, PrintLine),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("손가락 필기 허용 (개발/테스트용)", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "기본값은 S펜 전용(팜 리젝션)입니다. 에뮬레이터나 손가락으로 테스트할 때만 켜세요.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted,
                        )
                    }
                    Switch(
                        checked = uiState.allowFingerTesting,
                        onCheckedChange = viewModel::setAllowFingerTesting,
                        colors = SwitchDefaults.colors(checkedTrackColor = PrintGreen),
                    )
                }
            }

            // SIL OFL 라이선스 고지
            Surface(
                color = SurfaceTint,
                shape = PilsaShape,
                border = BorderStroke(1.dp, PrintLine),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("오픈소스 폰트 라이선스 (SIL OFL)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "내장 폰트 5종(마루 부리 · 나눔바른펜 · 나눔손글씨 펜 · 고운돋움 · 메뉴용 Gothic A1)은 SIL OFL 1.1 라이선스를 따릅니다.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted,
                    )
                    OutlinedButton(
                        onClick = { showLicenseDialog = true },
                        shape = PilsaShape,
                        border = BorderStroke(1.dp, PrintLine),
                    ) {
                        Text("라이선스 전문 보기", color = PrintGreen)
                    }
                }
            }
        }
    }

    if (showLicenseDialog) {
        AlertDialog(
            onDismissRequest = { showLicenseDialog = false },
            containerColor = SurfaceElevated,
            title = { Text("오픈소스 폰트 라이선스 (SIL OFL 1.1)") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = uiState.licenseText,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = InkPrimary,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showLicenseDialog = false }) {
                    Text("닫기", color = PrintGreen)
                }
            },
        )
    }
}
