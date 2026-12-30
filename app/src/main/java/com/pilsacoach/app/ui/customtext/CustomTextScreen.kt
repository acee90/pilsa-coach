package com.pilsacoach.app.ui.customtext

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
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pilsacoach.app.ui.theme.CanvasPaper
import com.pilsacoach.app.ui.theme.InkPrimary
import com.pilsacoach.app.ui.theme.PilsaShape
import com.pilsacoach.app.ui.theme.PrintGreen
import com.pilsacoach.app.ui.theme.PrintLine
import com.pilsacoach.app.ui.theme.ScoreWarn
import com.pilsacoach.app.ui.theme.SurfaceTint
import com.pilsacoach.app.ui.theme.TextMuted

@Composable
fun CustomTextScreen(
    onNavigateBack: () -> Unit,
    onOpenSession: (Long) -> Unit,
    viewModel: CustomTextViewModel = hiltViewModel(),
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
                    text = "내 문장 직접 필사 (로컬 비공개)",
                    style = MaterialTheme.typography.titleLarge,
                    color = PrintGreen,
                )
            }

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
                    Text(
                        text = "입력한 문장은 기기 안에만 저장되고, 고른 노트와 글씨체로 가이드가 만들어집니다.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted,
                    )
                    OutlinedTextField(
                        value = uiState.title,
                        onValueChange = viewModel::onTitleChanged,
                        label = { Text("제목 (선택)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = uiState.content,
                        onValueChange = viewModel::onContentChanged,
                        label = { Text("필사할 문장 입력") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (uiState.previewLineCount > 0) {
                                "예상 구성: ${uiState.previewLineCount}줄 · ${uiState.previewCardCount}카드"
                            } else {
                                "최대 500자"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                        )
                        uiState.noticeMessage?.let {
                            Text(it, style = MaterialTheme.typography.labelSmall, color = ScoreWarn)
                        }
                    }
                    Button(
                        onClick = { viewModel.saveAndPractice(onOpenSession) },
                        enabled = !uiState.isStarting,
                        shape = PilsaShape,
                        colors = ButtonDefaults.buttonColors(containerColor = PrintGreen),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                    ) {
                        Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.padding(4.dp))
                        Text("저장하고 바로 필사하기")
                    }
                }
            }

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
                    Text("저장한 내 문장", style = MaterialTheme.typography.titleMedium)
                    if (uiState.savedItems.isEmpty()) {
                        Text(
                            text = "아직 저장한 문장이 없어요. 위 입력란에 좋아하는 책 문장을 적어 시작해보세요.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted,
                        )
                    } else {
                        uiState.savedItems.forEachIndexed { idx, item ->
                            if (idx > 0) HorizontalDivider(color = PrintLine.copy(alpha = 0.7f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(item.title, style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                    Text(
                                        text = item.content,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextMuted,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedButton(
                                        onClick = { viewModel.practiceSaved(item, onOpenSession) },
                                        shape = PilsaShape,
                                        border = BorderStroke(1.dp, PrintLine),
                                    ) {
                                        Text("필사", color = PrintGreen)
                                    }
                                    IconButton(onClick = { viewModel.deleteSaved(item.id) }) {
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
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
