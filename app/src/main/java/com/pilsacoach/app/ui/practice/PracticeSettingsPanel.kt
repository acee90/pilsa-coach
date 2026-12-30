package com.pilsacoach.app.ui.practice

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pilsacoach.app.core.database.GuideMode
import com.pilsacoach.app.core.database.UserPreferences
import com.pilsacoach.app.core.font.BundledFonts
import com.pilsacoach.app.core.ink.CellGrid
import com.pilsacoach.app.core.ink.CellRect
import com.pilsacoach.app.core.ink.drawFontGlyph
import com.pilsacoach.app.core.ink.drawGuideStrokes
import com.pilsacoach.app.core.ink.drawPaper
import com.pilsacoach.app.core.skeleton.GlyphGuideData
import com.pilsacoach.app.ui.theme.CanvasPaper
import com.pilsacoach.app.ui.theme.CoachRed
import com.pilsacoach.app.ui.theme.InkPrimary
import com.pilsacoach.app.ui.theme.PilsaShape
import com.pilsacoach.app.ui.theme.PrintGreen
import com.pilsacoach.app.ui.theme.PrintLine
import com.pilsacoach.app.ui.theme.SurfaceElevated
import com.pilsacoach.app.ui.theme.TextMuted
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 연습 화면 설정. 위의 '닫기'와 아래 버튼은 고정하고 가운데 목록만 스크롤한다.
 * [confirmingClear]는 뒤로 가기로도 취소할 수 있게 바깥에서 들고 있다.
 */
@Composable
internal fun PracticeSettingsPanel(
    state: PracticeSessionUiState,
    actions: PracticeActions,
    pxPerMm: Float,
    confirmingClear: Boolean,
    onConfirmingClearChange: (Boolean) -> Unit,
    onClose: () -> Unit,
    closeFocus: FocusRequester,
    modifier: Modifier = Modifier,
    headerHeight: Dp = 80.dp,
    horizontalPadding: Dp = 20.dp,
    /** 머리와 목록 사이에 놓는 미리보기. 좁은 화면에서만 쓴다. */
    preview: @Composable () -> Unit = {},
) {
    Column(
        modifier
            .background(CanvasPaper)
            .semantics { paneTitle = "화면 설정" },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = headerHeight)
                .padding(horizontal = horizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                "화면 설정",
                style = MaterialTheme.typography.headlineSmall,
                color = InkPrimary,
                modifier = Modifier.semantics { heading() },
            )
            Button(
                onClick = onClose,
                shape = PilsaShape,
                modifier = Modifier
                    .widthIn(min = 104.dp)
                    .heightIn(min = 52.dp)
                    .focusRequester(closeFocus),
            ) { Text("닫기", style = MaterialTheme.typography.titleMedium) }
        }
        HorizontalDivider(color = PrintLine)
        preview()
        SettingsList(
            state = state,
            actions = actions,
            pxPerMm = pxPerMm,
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = horizontalPadding, vertical = 18.dp),
        )
        HorizontalDivider(color = PrintLine)
        SettingsFooter(state, actions, confirmingClear, onConfirmingClearChange, horizontalPadding)
    }
}

@Composable
private fun SettingsList(state: PracticeSessionUiState, actions: PracticeActions, pxPerMm: Float, modifier: Modifier) {
    val prefs = state.preferences
    Column(modifier, verticalArrangement = Arrangement.spacedBy(18.dp)) {
        SettingField("노트", prefs.paperType.hint, isSection = true) {
            PaperPicker(prefs.paperType, actions.onPaper)
        }
        SettingField("도구 위치", prefs.toolPosition.hint) {
            ToolPositionPicker(prefs.toolPosition, actions.onToolPosition)
        }
        HorizontalDivider(color = PrintLine)
        SettingTitle("글씨", isSection = true)
        SettingField(
            title = "글씨 크기",
            hint = if (state.isPageResized) "쓴 글씨는 두고 새 칸부터 바뀌어요" else prefs.practiceCellSize.hint,
        ) {
            CellSizePicker(prefs.practiceCellSize, actions.onCellSize)
        }
        SettingField("펜 굵기 (mm)", penWidthHint(prefs.penWidthMm)) {
            PenWidthPicker(prefs.penWidthMm, actions.onPenWidth, pxPerMm)
        }
        SettingField("글씨체", fontHint(state.selectedFont?.id)) {
            FontPicker(state.fonts, state.fontSamples, state.selectedFont?.id, actions.onFont)
        }
        PercentSlider(
            title = "획 보정",
            value = prefs.stabilizationRatio,
            range = 0f..1f,
            recommended = UserPreferences.DEFAULT_STABILIZATION_RATIO,
            low = "쓴 그대로",
            high = "매끄럽게",
            onChange = actions.onStabilization,
        ) { drawSteadyingLine() }
        HorizontalDivider(color = PrintLine)
        SettingField("가이드", hint = null, isSection = true) {
            val shape: @Composable (Modifier) -> Unit = { modifier ->
                OptionRow(
                    label = "가이드 모양",
                    options = GuideMode.entries,
                    selected = prefs.guideMode,
                    onSelect = actions.onGuideMode,
                    minHeight = 54.dp,
                    recommended = GuideMode.SKELETON,
                    modifier = modifier,
                ) { OptionText(if (it == GuideMode.SKELETON) "중심선" else "원본 옅게", small = true) }
            }
            if (LocalDensity.current.fontScale > 1.15f) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    shape(Modifier)
                    GridTypePicker(prefs.gridType, actions.onGridType)
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    shape(Modifier.weight(1.3f))
                    GridTypePicker(prefs.gridType, actions.onGridType, Modifier.weight(1f))
                }
            }
        }
        PercentSlider(
            title = "가이드 진하기",
            value = prefs.guideOpacity,
            range = UserPreferences.MIN_GUIDE_OPACITY..UserPreferences.MAX_GUIDE_OPACITY,
            recommended = UserPreferences.DEFAULT_GUIDE_OPACITY,
            low = "옅게",
            high = "진하게",
            onChange = actions.onGuideOpacity,
        ) {
            drawLine(
                Brush.horizontalGradient(listOf(PrintGreen.copy(alpha = 0.15f), PrintGreen.copy(alpha = 0.85f))),
                Offset(0f, center.y),
                Offset(size.width, center.y),
                strokeWidth = 8f * density,
            )
        }
    }
}

/** 왼쪽은 떨리는 선, 오른쪽은 매끈한 선으로 획 보정의 뜻을 보여준다. */
private fun DrawScope.drawSteadyingLine() {
    val path = Path().apply { moveTo(0f, center.y) }
    var x = 0f
    while (x < size.width) {
        x += density
        val amplitude = 4.5f * density * (1f - x / (size.width * 0.92f)).coerceAtLeast(0f)
        path.lineTo(x, center.y + amplitude * sin(x / density * 0.4f))
    }
    drawPath(path, InkPrimary, style = Stroke(2f * density, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** 5% 단위 조절 막대. 값이 실제로 바뀔 때만 알려서, 끄는 동안 연습 화면을 매 프레임 다시 그리지 않는다. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PercentSlider(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    recommended: Float,
    low: String,
    high: String,
    onChange: (Float) -> Unit,
    drawTrack: DrawScope.() -> Unit,
) {
    var shown by remember(value) { mutableFloatStateOf(value) }
    val percent = "${(shown * 100).roundToInt()}%"
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            SettingTitle(title, isSection = false)
            Text(percent, style = MaterialTheme.typography.titleMedium, color = InkPrimary)
        }
        Slider(
            value = shown,
            onValueChange = { raw ->
                val snapped = ((raw * 20f).roundToInt() / 20f).coerceIn(range)
                if (abs(snapped - shown) > 0.001f) {
                    shown = snapped
                    onChange(snapped)
                }
            },
            valueRange = range,
            steps = ((range.endInclusive - range.start) * 20f).roundToInt() - 1,
            thumb = {
                Box(
                    Modifier
                        .size(26.dp)
                        .background(SurfaceElevated, CircleShape)
                        .border(3.dp, InkPrimary, CircleShape),
                )
            },
            track = {
                Canvas(
                    Modifier
                        .fillMaxWidth()
                        .height(16.dp),
                ) { drawTrack() }
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .semantics {
                    contentDescription = title
                    stateDescription = percent
                },
        )
        val bias = 2f * (recommended - range.start) / (range.endInclusive - range.start) - 1f
        Box(Modifier.fillMaxWidth()) {
            Text(low, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
            Text(high, style = MaterialTheme.typography.bodyMedium, color = TextMuted, modifier = Modifier.align(Alignment.TopEnd))
            CoachNote("추천 ${(recommended * 100).roundToInt()}%", Modifier.align(BiasAlignment(bias, -1f)))
        }
    }
}

@Composable
private fun SettingsFooter(
    state: PracticeSessionUiState,
    actions: PracticeActions,
    confirmingClear: Boolean,
    onConfirmingClearChange: (Boolean) -> Unit,
    horizontalPadding: Dp,
) {
    // 추천값으로 맞추기 직전의 설정. 다른 값을 고르면 다시 '추천값으로 맞추기'가 나온다.
    var beforeReset by remember { mutableStateOf<Pair<UserPreferences, String>?>(null) }
    val buttonHeight = Modifier.heightIn(min = 52.dp)
    val tight = PaddingValues(horizontal = 14.dp)
    val line = BorderStroke(1.dp, PrintLine)

    @Composable
    fun Label(text: String) = Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 2)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 84.dp)
            .padding(horizontal = horizontalPadding, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (confirmingClear) {
            Button(
                onClick = {
                    actions.onClearPage()
                    onConfirmingClearChange(false)
                },
                shape = PilsaShape,
                colors = ButtonDefaults.buttonColors(containerColor = InkPrimary),
                contentPadding = tight,
                modifier = buttonHeight,
            ) { Label("모두 지우기") }
            OutlinedButton(
                onClick = { onConfirmingClearChange(false) },
                shape = PilsaShape,
                border = line,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = InkPrimary),
                contentPadding = tight,
                modifier = buttonHeight,
            ) { Label("취소") }
            return@Row
        }
        TextButton(
            onClick = { onConfirmingClearChange(true) },
            enabled = state.strokes.isNotEmpty(),
            shape = PilsaShape,
            colors = ButtonDefaults.textButtonColors(contentColor = TextMuted),
            contentPadding = PaddingValues(horizontal = 4.dp),
            modifier = buttonHeight,
        ) {
            Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
            Label("이 장 모두 지우기")
        }
        Spacer(Modifier.weight(1f))
        val previous = beforeReset
        when {
            !state.isPracticeRecommended -> OutlinedButton(
                onClick = {
                    beforeReset = state.preferences to (state.selectedFont?.id ?: BundledFonts.DEFAULT_FONT_ID)
                    actions.onApplySettings(state.preferences.withPracticeRecommended(), BundledFonts.DEFAULT_FONT_ID)
                },
                shape = PilsaShape,
                border = BorderStroke(1.dp, CoachRed),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = SurfaceElevated, contentColor = CoachRed),
                contentPadding = tight,
                modifier = buttonHeight,
            ) { Label("추천값으로 맞추기") }
            previous != null -> OutlinedButton(
                onClick = {
                    actions.onApplySettings(previous.first, previous.second)
                    beforeReset = null
                },
                shape = PilsaShape,
                border = line,
                colors = ButtonDefaults.outlinedButtonColors(containerColor = SurfaceElevated, contentColor = InkPrimary),
                contentPadding = tight,
                modifier = buttonHeight,
            ) { Label("이전 설정으로 되돌리기") }
            else -> CoachNote("모두 추천값이에요")
        }
    }
}

/** 지금 설정으로 쓴 글씨를 실제 크기로 보여준다. 위쪽 눈금은 mm 자이다. */
@Composable
internal fun WritingPreview(state: PracticeSessionUiState, pxPerMm: Float, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val tickStyle = MaterialTheme.typography.labelSmall.copy(color = TextMuted)
    val prefs = state.preferences
    Canvas(modifier.semantics { contentDescription = "지금 설정으로 쓴 글자 미리보기" }) {
        val cell = prefs.practiceCellSize.cellMm * pxPerMm
        val cols = floor(size.width / cell).toInt().coerceAtLeast(1)
        val left = (size.width - cols * cell) / 2f
        val rulerHeight = 34f * density
        val rows = floor((size.height - rulerHeight - 1f) / cell).toInt().coerceAtLeast(1)

        val lastMm = floor((size.width - left) / pxPerMm).toInt()
        var labelEnd = -1f
        for (mm in 0..lastMm) {
            val x = left + mm * pxPerMm
            val length = (if (mm % 10 == 0) 12f else if (mm % 5 == 0) 8f else 5f) * density
            drawLine(InkPrimary, Offset(x, 0f), Offset(x, length), density)
            if (mm % 10 == 0) {
                val label = measurer.measure(if (mm == 0) "0mm" else "$mm", tickStyle)
                val labelX = if (mm == 0) x else x - label.size.width / 2f
                if (labelX > labelEnd && labelX + label.size.width <= size.width) {
                    drawText(label, topLeft = Offset(labelX, 13f * density))
                    labelEnd = labelX + label.size.width + 2f * density
                }
            }
        }

        drawPaper(CellGrid(left, rulerHeight, cols, rows, cell), prefs.paperType, prefs.gridType)

        fun put(ch: Char, col: Int, row: Int, guide: Float, ink: Boolean) {
            if (row >= rows || col >= cols) return
            val glyph = state.previewGuides[ch] ?: return
            val r = CellRect(left + col * cell, rulerHeight + row * cell, left + (col + 1) * cell, rulerHeight + (row + 1) * cell)
            val color = PrintGreen.copy(alpha = prefs.guideOpacity * guide)
            val pen = prefs.penWidthMm * pxPerMm
            if (prefs.guideMode == GuideMode.SKELETON) {
                glyph.guide?.let { drawGuideStrokes(it, r, color, pen) }
            } else {
                glyph.typeface?.let { drawFontGlyph(ch, it, r, color) }
            }
            if (ink) glyph.guide?.let { drawSampleInk(it, r, pen, prefs.stabilizationRatio, seed = row * 7 + col) }
        }
        for (c in 0 until cols) {
            put('별', c, 0, guide = 1f, ink = true)
            put('별', c, 1, guide = 0.6f, ink = c < 2)
            put('몸', c, 2, guide = 1f, ink = false)
        }
        (if (cols < 5) "달빛" else "달빛 별꽃").forEachIndexed { c, ch -> if (ch != ' ') put(ch, c, 3, 1f, ink = true) }
    }
}

/** 손으로 쓴 듯 조금 비껴 쓴 표본. 획 보정이 낮을수록 선이 떨린다. */
private fun DrawScope.drawSampleInk(guide: GlyphGuideData, r: CellRect, pen: Float, stabilization: Float, seed: Int) {
    val shaky = (1f - stabilization) * (1f - stabilization) * 0.011f
    val dx = 0.02f * sin(seed * 1.7f)
    val dy = 0.02f * sin(seed * 2.9f + 1f)
    val path = Path()
    guide.polylines.forEach { line ->
        line.forEachIndexed { i, p ->
            if (i == 0) {
                path.moveTo(r.left + (p.x + dx) * r.width, r.top + (p.y + dy) * r.height)
                return@forEachIndexed
            }
            val from = line[i - 1]
            val steps = ((abs(p.x - from.x) + abs(p.y - from.y)) / 0.02f).roundToInt().coerceIn(1, 60)
            for (k in 1..steps) {
                val t = k / steps.toFloat()
                val x = from.x + (p.x - from.x) * t
                val y = from.y + (p.y - from.y) * t
                val wobble = shaky * sin((x + y) * 48f + seed)
                path.lineTo(r.left + (x + dx + wobble) * r.width, r.top + (y + dy - wobble) * r.height)
            }
        }
    }
    drawPath(path, InkPrimary, style = Stroke(pen, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** 줄어든 연습 화면 아래에 놓는 '글씨 미리보기' 종이. */
@Composable
internal fun WritingPreviewSheet(state: PracticeSessionUiState, pxPerMm: Float, modifier: Modifier = Modifier) {
    Column(
        modifier
            .background(SurfaceElevated)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(
                "글씨 미리보기",
                style = MaterialTheme.typography.titleMedium,
                color = InkPrimary,
                modifier = Modifier.semantics { heading() },
            )
            Text("실제 크기", style = MaterialTheme.typography.bodySmall, color = TextMuted)
        }
        WritingPreview(state, pxPerMm, Modifier.fillMaxSize())
    }
}
