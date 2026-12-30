package com.pilsacoach.app.ui.practice

import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.pilsacoach.app.core.database.GridType
import com.pilsacoach.app.core.database.PaperType
import com.pilsacoach.app.core.database.PracticeCellSize
import com.pilsacoach.app.core.database.ToolPosition
import com.pilsacoach.app.core.database.UserPreferences
import com.pilsacoach.app.core.database.entities.FontProfileEntity
import com.pilsacoach.app.core.font.BundledFonts
import com.pilsacoach.app.core.ink.CellRect
import com.pilsacoach.app.core.ink.drawFontGlyph
import com.pilsacoach.app.ui.theme.CanvasPaper
import com.pilsacoach.app.ui.theme.CoachRed
import com.pilsacoach.app.ui.theme.InkPrimary
import com.pilsacoach.app.ui.theme.PrintIcon
import com.pilsacoach.app.ui.theme.PrintLine
import com.pilsacoach.app.ui.theme.SurfaceElevated
import com.pilsacoach.app.ui.theme.TextMuted
import kotlin.math.roundToInt

private val recommended = UserPreferences()

/** 코치가 빨간 펜으로 적어 둔 듯한 한마디. */
@Composable
internal fun CoachNote(text: String, modifier: Modifier = Modifier) {
    val assets = LocalContext.current.assets
    val pen = remember(assets) { FontFamily(Font("fonts/NanumPenScript-Regular.ttf", assets)) }
    Text(text, color = CoachRed, fontFamily = pen, fontSize = 20.sp, lineHeight = 22.sp, maxLines = 1, modifier = modifier)
}

/** 항목 이름과, 지금 고른 값에 맞춰 바뀌는 한 줄 설명. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingField(
    title: String,
    hint: String?,
    modifier: Modifier = Modifier,
    isSection: Boolean = false,
    content: @Composable () -> Unit,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            SettingTitle(title, isSection)
            if (hint != null) Text(hint, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
        }
        content()
    }
}

@Composable
internal fun SettingTitle(text: String, isSection: Boolean) {
    Text(
        text = text,
        style = if (isSection) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
        color = InkPrimary,
        modifier = Modifier.semantics { heading() },
    )
}

/**
 * 원고지처럼 선을 맞댄 선택 칸. 고른 칸은 먹색 굵은 테두리, 추천 칸은 위쪽 선에 빨간 '추천'을 얹는다.
 * [label]은 화면 읽기에서 "글씨 크기, 보통"처럼 묶음 이름으로 읽힌다.
 */
@Composable
internal fun <T> OptionRow(
    label: String,
    options: List<T>,
    selected: T?,
    onSelect: (T) -> Unit,
    minHeight: Dp,
    modifier: Modifier = Modifier,
    recommended: T? = null,
    content: @Composable (T) -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .selectableGroup()
            .semantics { contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy((-1).dp),
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .zIndex(if (isSelected) 1f else 0f)
                    .selectable(isSelected, role = Role.RadioButton) { onSelect(option) },
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .heightIn(min = minHeight)
                        .background(SurfaceElevated)
                        .border(if (isSelected) 3.dp else 1.dp, if (isSelected) InkPrimary else PrintLine)
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    content(option)
                }
                if (option == recommended) {
                    CoachNote(
                        "추천",
                        Modifier
                            .align(Alignment.TopCenter)
                            .offset(y = (-12).dp)
                            .background(CanvasPaper)
                            .padding(horizontal = 5.dp),
                    )
                }
            }
        }
    }
}

@Composable
internal fun OptionText(text: String, small: Boolean = false) = Text(
    text = text,
    style = if (small) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
    color = InkPrimary,
    maxLines = 1,
)

@Composable
fun PaperPicker(selected: PaperType, onSelect: (PaperType) -> Unit) = OptionRow(
    label = "노트",
    options = PaperType.entries,
    selected = selected,
    onSelect = onSelect,
    minHeight = 100.dp,
    recommended = recommended.paperType,
) { paper ->
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PaperThumbnail(paper)
        OptionText(paper.displayName)
    }
}

@Composable
private fun PaperThumbnail(paper: PaperType) {
    Canvas(Modifier.padding(top = 4.dp).size(width = 60.dp, height = 40.dp)) {
        val hair = 1.3f * density
        when (paper) {
            PaperType.GRID -> {
                for (c in 0..3) size.width.let { w -> drawLine(PrintIcon, Offset(w * c / 3f, 0f), Offset(w * c / 3f, size.height), hair) }
                for (r in 0..2) drawLine(PrintIcon, Offset(0f, size.height * r / 2f), Offset(size.width, size.height * r / 2f), hair)
            }
            PaperType.LINED ->
                for (r in 0..2) {
                    val y = size.height * (0.1f + 0.4f * r)
                    drawLine(PrintIcon, Offset(0f, y), Offset(size.width, y), hair)
                }
            PaperType.DOTTED ->
                for (r in 0..3) for (c in 0..5) {
                    drawCircle(PrintIcon, 1.5f * density, Offset(size.width * (0.04f + 0.184f * c), size.height * (0.06f + 0.293f * r)))
                }
        }
    }
}

@Composable
fun ToolPositionPicker(selected: ToolPosition, onSelect: (ToolPosition) -> Unit) = OptionRow(
    label = "도구 위치",
    options = ToolPosition.entries,
    selected = selected,
    onSelect = onSelect,
    minHeight = 70.dp,
    recommended = recommended.toolPosition,
) { position ->
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Canvas(Modifier.size(width = 34.dp, height = 46.dp)) {
            val hair = 1f * density
            val bar = 9f * density
            drawRect(PrintIcon, style = Stroke(hair))
            if (position == ToolPosition.TOP) {
                drawRect(InkPrimary, size = Size(size.width, bar))
            } else {
                drawRect(InkPrimary, size = Size(bar, size.height))
            }
            val left = if (position == ToolPosition.TOP) 6f * density else bar + 5f * density
            val top = if (position == ToolPosition.TOP) bar else 0f
            for (i in 1..4) {
                val y = top + (size.height - top) * i / 5f
                drawLine(PrintIcon, Offset(left, y), Offset(size.width - 5f * density, y), hair)
            }
        }
        OptionText(position.displayName)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CellSizePicker(selected: PracticeCellSize, onSelect: (PracticeCellSize) -> Unit) = OptionRow(
    label = "글씨 크기",
    options = PracticeCellSize.entries,
    selected = selected,
    onSelect = onSelect,
    minHeight = 54.dp,
    recommended = recommended.practiceCellSize,
) { size ->
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
        OptionText(size.displayName)
        Text(
            "${size.cellMm.roundToInt()}mm",
            style = MaterialTheme.typography.bodyMedium,
            color = TextMuted,
            maxLines = 1,
            modifier = Modifier.align(Alignment.CenterVertically),
        )
    }
}

/** 시중 펜의 심 굵기로 고른다. 선은 [pxPerMm]에 맞춘 실제 굵기로 보여준다. */
@Composable
fun PenWidthPicker(selectedMm: Float, onSelect: (Float) -> Unit, pxPerMm: Float) = OptionRow(
    label = "펜 굵기, 밀리미터",
    options = UserPreferences.PEN_WIDTHS_MM,
    selected = selectedMm,
    onSelect = onSelect,
    minHeight = 70.dp,
    recommended = recommended.penWidthMm,
) { mm ->
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.padding(top = 4.dp).size(width = 44.dp, height = 24.dp)) {
            val k = density
            val wave = Path().apply {
                moveTo(4f * k, 16f * k)
                cubicTo(10f * k, 3f * k, 16f * k, 5f * k, 19f * k, 12f * k)
                cubicTo(22f * k, 19f * k, 31f * k, 20f * k, 40f * k, 7f * k)
            }
            drawPath(wave, InkPrimary, style = Stroke(mm * pxPerMm, cap = StrokeCap.Round))
        }
        OptionText("$mm", small = true)
    }
}

internal fun penWidthHint(mm: Float): String = when {
    mm <= 0.3f -> "가늘어서 작은 글씨에 좋아요"
    mm < 0.5f -> "작은 글씨도 또렷해요"
    mm < 0.7f -> "흔히 쓰는 볼펜 굵기예요"
    mm < 1f -> "굵고 진하게 보여요"
    else -> "작은 글씨는 뭉칠 수 있어요"
}

/** 각 글씨체로 쓴 표본을 보고 고른다. 4개가 넘거나 글자를 키워 쓰면 한 줄에 두 개씩 놓는다. */
@Composable
internal fun FontPicker(
    fonts: List<FontProfileEntity>,
    samples: Map<String, Typeface>,
    selectedId: String?,
    onSelect: (String) -> Unit,
) {
    val perRow = if (fonts.size > 4 || LocalDensity.current.fontScale > 1.15f) 2 else fonts.size.coerceAtLeast(1)
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        fonts.chunked(perRow).forEach { row ->
            Row {
                OptionRow(
                    label = "글씨체",
                    options = row.map { it.id },
                    selected = selectedId,
                    onSelect = onSelect,
                    minHeight = 82.dp,
                    recommended = BundledFonts.DEFAULT_FONT_ID,
                    modifier = Modifier.weight(row.size.toFloat()),
                ) { id ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        FontSample(samples[id])
                        Text(
                            text = row.first { it.id == id }.shortName,
                            style = MaterialTheme.typography.labelMedium,
                            letterSpacing = (-0.4).sp,
                            color = InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (row.size < perRow) Box(Modifier.weight((perRow - row.size).toFloat()))
            }
        }
    }
}

internal val FontProfileEntity.shortName: String get() = displayName.substringBefore(" (")

internal fun fontHint(fontId: String?): String? = when (fontId) {
    "maruburi_regular" -> "획 끝이 부드러운 글씨예요"
    "nanum_barunpen_regular" -> "획이 단순해 따라 쓰기 쉬워요"
    "nanum_handwriting_pen" -> "손으로 쓴 느낌이 나요"
    "gowun_dodum_regular" -> "둥글고 단정한 글씨예요"
    else -> null
}

@Composable
private fun FontSample(typeface: Typeface?) {
    Canvas(Modifier.padding(top = 4.dp).size(width = 64.dp, height = 38.dp)) {
        if (typeface == null) return@Canvas
        val cell = size.width / 2f
        val top = (size.height - cell) / 2f
        "별꽃".forEachIndexed { i, ch ->
            drawFontGlyph(ch, typeface, CellRect(i * cell, top, (i + 1) * cell, top + cell), InkPrimary)
        }
    }
}

@Composable
internal fun GridTypePicker(selected: GridType, onSelect: (GridType) -> Unit, modifier: Modifier = Modifier) = OptionRow(
    label = "칸 나눔",
    options = GridType.entries,
    selected = selected,
    onSelect = onSelect,
    minHeight = 54.dp,
    modifier = modifier,
    recommended = recommended.gridType,
) { OptionText(if (it == GridType.QUAD) "4분할" else "9분할", small = true) }
