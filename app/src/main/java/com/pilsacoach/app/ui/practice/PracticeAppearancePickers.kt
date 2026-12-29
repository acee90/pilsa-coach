package com.pilsacoach.app.ui.practice

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pilsacoach.app.core.database.PracticeCellSize
import com.pilsacoach.app.core.database.PracticeStyle
import com.pilsacoach.app.core.database.UserPreferences
import com.pilsacoach.app.ui.theme.BorderPaper
import com.pilsacoach.app.ui.theme.GuideMuted
import com.pilsacoach.app.ui.theme.InkNavy
import com.pilsacoach.app.ui.theme.ScoreWarn
import com.pilsacoach.app.ui.theme.SurfaceElevated
import kotlin.math.roundToInt

/** 네 가지 연습 화면 스타일을 축소 그림과 함께 고른다. */
@Composable
fun PracticeStylePicker(
    selected: PracticeStyle,
    onSelect: (PracticeStyle) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PracticeStyle.entries.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { style ->
                    StyleOption(style, style == selected, { onSelect(style) }, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun StyleOption(
    style: PracticeStyle,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val shape = RoundedCornerShape(12.dp)
    Surface(
        color = SurfaceElevated,
        shape = shape,
        border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) InkNavy else BorderPaper),
        modifier = modifier
            .clip(shape)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 88.dp)
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StyleThumbnail(style)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = style.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = InkNavy,
                )
                Text(
                    text = style.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun StyleThumbnail(style: PracticeStyle) {
    Canvas(modifier = Modifier.size(width = 44.dp, height = 64.dp)) {
        val u = size.width / 11f
        val line = GuideMuted.copy(alpha = 0.7f)
        val hair = 1.dp.toPx()

        fun box(x: Float, y: Float, w: Float, h: Float, color: Color = line) =
            drawRect(color, Offset(x * u, y * u), Size(w * u, h * u), style = Stroke(hair))

        fun fill(x: Float, y: Float, w: Float, h: Float, color: Color) =
            drawRect(color, Offset(x * u, y * u), Size(w * u, h * u))

        fun grid(x: Float, y: Float, cols: Int, rows: Int, cell: Float) {
            for (r in 0 until rows) for (c in 0 until cols) box(x + c * cell, y + r * cell, cell, cell)
        }

        fill(0f, 0f, 11f, 16f, Color.White)
        box(0f, 0f, 11f, 16f, BorderPaper)
        when (style) {
            PracticeStyle.WORKBOOK -> {
                fill(0f, 0f, 11f, 1.6f, InkNavy)
                for (b in 0..2) {
                    fill(1f, 3f + b * 4.2f, 2.6f, 2.6f, InkNavy.copy(alpha = 0.3f))
                    grid(4.2f, 3f + b * 4.2f, 4, 2, 1.3f)
                }
            }
            PracticeStyle.REVIEW_TOP -> {
                fill(0f, 0f, 11f, 1.6f, InkNavy)
                fill(1f, 2.6f, 4f, 4f, InkNavy.copy(alpha = 0.3f))
                fill(6f, 2.6f, 4f, 4f, ScoreWarn.copy(alpha = 0.35f))
                grid(1f, 7.8f, 6, 5, 1.5f)
            }
            PracticeStyle.NOTEBOOK -> {
                fill(0f, 0f, 11f, 1.6f, InkNavy)
                for (l in 0..5) {
                    val y = (3.8f + l * 2.1f) * u
                    drawLine(line, Offset(0f, y), Offset(size.width, y), hair)
                }
                drawLine(ScoreWarn, Offset(2.4f * u, 1.6f * u), Offset(2.4f * u, size.height), hair)
            }
            PracticeStyle.RAIL -> {
                fill(0f, 0f, 2f, 16f, InkNavy)
                fill(3f, 1f, 2.6f, 2.6f, InkNavy.copy(alpha = 0.3f))
                grid(3f, 4.8f, 5, 7, 1.45f)
            }
        }
    }
}

@Composable
fun CellSizePicker(
    selected: PracticeCellSize,
    onSelect: (PracticeCellSize) -> Unit,
    modifier: Modifier = Modifier,
    showMillimeters: Boolean = false,
) = SegmentedPicker(
    options = PracticeCellSize.entries,
    selected = selected,
    onSelect = onSelect,
    label = { if (showMillimeters) "${it.displayName} ${it.cellMm.roundToInt()}mm" else it.displayName },
    modifier = modifier,
)

/** 시중 펜의 심 굵기로 고른다. */
@Composable
fun PenWidthPicker(
    selectedMm: Float,
    onSelect: (Float) -> Unit,
    modifier: Modifier = Modifier,
) = SegmentedPicker(
    options = UserPreferences.PEN_WIDTHS_MM,
    selected = selectedMm,
    onSelect = onSelect,
    label = { "$it" },
    modifier = modifier,
)

@Composable
private fun <T> SegmentedPicker(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: (T) -> String,
    modifier: Modifier,
) {
    SingleChoiceSegmentedButtonRow(modifier = modifier) {
        options.forEachIndexed { i, option ->
            SegmentedButton(
                selected = option == selected,
                onClick = { onSelect(option) },
                shape = SegmentedButtonDefaults.itemShape(i, options.size),
                icon = {},
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = InkNavy,
                    activeContentColor = SurfaceElevated,
                    activeBorderColor = InkNavy,
                    inactiveContainerColor = SurfaceElevated,
                    inactiveBorderColor = BorderPaper,
                ),
                modifier = Modifier.heightIn(min = 52.dp),
            ) {
                Text(text = label(option), maxLines = 1)
            }
        }
    }
}
