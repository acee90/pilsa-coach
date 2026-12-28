package com.pilsacoach.app.core.ink

import androidx.compose.ui.graphics.Color
import androidx.ink.brush.Brush
import androidx.ink.brush.BrushBehavior
import androidx.ink.brush.BrushCoat
import androidx.ink.brush.BrushFamily
import androidx.ink.brush.BrushPaint
import androidx.ink.brush.BrushTip
import androidx.ink.brush.SelfOverlap
import androidx.ink.brush.behavior.DampingNode
import androidx.ink.brush.behavior.OutOfRange
import androidx.ink.brush.behavior.ProgressDomain
import androidx.ink.brush.behavior.SourceNode
import androidx.ink.brush.behavior.TargetNode
import androidx.ink.brush.compose.createWithComposeColor
import kotlin.math.roundToLong

/**
 * 필사코치 전용 먹색 펜 브러시 팩토리.
 * - 공식 SlidingWindowModel로 0~100% 실시간 획 보정 구현
 * - BrushBehavior로 필압/기울기 반응형 펜촉 구현
 * - @OptIn(ExperimentalInkCustomBrushApi) 미사용 (androidx.ink 1.1.0-alpha14 기준 공개 API)
 */
object PilsaBrushFactory {

    const val MAX_SMOOTHING_WINDOW_MILLIS = 36L
    const val UPSAMPLING_FREQUENCY_HZ = 180
    private const val PASSTHROUGH_THRESHOLD = 0.01f

    /**
     * stabilizationRatio(0f..1f)를 SlidingWindowModel 윈도우 시간(ms)으로 선형 매핑한다.
     * 0.01f 이하면 0L(PASSTHROUGH_MODEL 사용)을 반환한다.
     */
    fun computeSlidingWindowMillis(stabilizationRatio: Float): Long {
        val clamped = stabilizationRatio.coerceIn(0f, 1f)
        if (clamped <= PASSTHROUGH_THRESHOLD) return 0L
        return (clamped * MAX_SMOOTHING_WINDOW_MILLIS).roundToLong().coerceAtLeast(1L)
    }

    /**
     * androidx.ink Brush의 불변식(0f < epsilon <= size)을 항상 보장하는 기하 오차 허용치 계산.
     */
    fun computeEpsilon(brushSizePx: Float): Float {
        val safeSize = brushSizePx.coerceAtLeast(0.5f)
        return (safeSize * 0.02f).coerceIn(0.05f.coerceAtMost(safeSize * 0.5f), safeSize * 0.5f)
    }

    fun createBrushFamily(stabilizationRatio: Float): BrushFamily {
        val windowMillis = computeSlidingWindowMillis(stabilizationRatio)
        val inputModel: BrushFamily.InputModel = if (windowMillis == 0L) {
            BrushFamily.InputModel.PASSTHROUGH_MODEL
        } else {
            BrushFamily.InputModel.SlidingWindowModel(
                windowDurationMillis = windowMillis,
                upsamplingFrequencyHz = UPSAMPLING_FREQUENCY_HZ,
            )
        }

        val pressureToSizeBehavior = BrushBehavior(
            terminalNode = TargetNode(
                target = TargetNode.Target.SIZE_MULTIPLIER,
                targetModifierRangeStart = 0.72f,
                targetModifierRangeEnd = 1.22f,
                input = DampingNode(
                    dampOver = ProgressDomain.TIME_IN_SECONDS,
                    strength = 0.08f,
                    input = SourceNode(
                        source = SourceNode.Source.NORMALIZED_PRESSURE,
                        sourceValueRangeStart = 0f,
                        sourceValueRangeEnd = 1f,
                        sourceOutOfRangeBehavior = OutOfRange.CLAMP,
                    ),
                ),
            ),
        )

        val tiltToWidthBehavior = BrushBehavior(
            terminalNode = TargetNode(
                target = TargetNode.Target.WIDTH_MULTIPLIER,
                targetModifierRangeStart = 1.0f,
                targetModifierRangeEnd = 1.18f,
                input = DampingNode(
                    dampOver = ProgressDomain.TIME_IN_SECONDS,
                    strength = 0.10f,
                    input = SourceNode(
                        source = SourceNode.Source.TILT_IN_RADIANS,
                        sourceValueRangeStart = 0f,
                        sourceValueRangeEnd = (Math.PI / 2.0).toFloat(),
                        sourceOutOfRangeBehavior = OutOfRange.CLAMP,
                    ),
                ),
            ),
        )

        val tip = BrushTip(
            scaleX = 1f,
            scaleY = 1f,
            cornerRounding = 1f,
            behaviors = listOf(pressureToSizeBehavior, tiltToWidthBehavior),
        )

        return BrushFamily(
            coats = listOf(
                BrushCoat(
                    tip = tip,
                    paint = BrushPaint(selfOverlap = SelfOverlap.ANY),
                ),
            ),
            inputModel = inputModel,
        )
    }

    fun createBrush(
        brushSizePx: Float,
        stabilizationRatio: Float,
        color: Color,
    ): Brush {
        val safeSize = brushSizePx.coerceAtLeast(2f)
        val epsilon = computeEpsilon(safeSize)
        return Brush.createWithComposeColor(
            family = createBrushFamily(stabilizationRatio),
            color = color,
            size = safeSize,
            epsilon = epsilon,
        )
    }
}
