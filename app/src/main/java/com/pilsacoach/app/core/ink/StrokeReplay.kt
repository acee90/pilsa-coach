package com.pilsacoach.app.core.ink

import androidx.ink.strokes.MutableStrokeInputBatch
import androidx.ink.strokes.Stroke
import androidx.ink.strokes.StrokeInput

/**
 * 저장된 획을 쓴 순서대로 다시 보여 주기 위한 시간표.
 *
 * 획 하나하나는 실제로 쓴 빠르기를 지킨다. 획 사이에 펜을 떼고 있던 시간은 저장하지 않으므로 짧은 고정 간격을 쓴다.
 *
 * @param strokeMillis 쓴 순서대로 놓인 획의 길이(ms)
 * @param speed 1이면 실제 빠르기, 2면 두 배로 빠르게
 */
class StrokeReplayTimeline(strokeMillis: List<Long>, private val speed: Float = 1f) {

    private val durations = strokeMillis.map { it.coerceIn(MIN_STROKE_MILLIS, MAX_STROKE_MILLIS) }
    private val starts = durations.runningFold(0L) { clock, duration -> clock + duration + STROKE_GAP_MILLIS }

    /** 처음부터 끝까지 보여 주는 데 걸리는 시간. */
    val totalMillis: Int = ((starts.last() - STROKE_GAP_MILLIS).coerceAtLeast(0L) / speed).toInt()

    /** [playMillis] 시점에 그 획이 얼마나 쓰였는지. 0이면 아직 시작 전, 1이면 다 쓴 상태. */
    fun progress(stroke: Int, playMillis: Float): Float {
        if (playMillis >= totalMillis) return 1f
        return ((playMillis * speed - starts[stroke]) / durations[stroke]).coerceIn(0f, 1f)
    }

    companion object {
        private const val STROKE_GAP_MILLIS = 110L
        private const val MIN_STROKE_MILLIS = 60L

        /** 펜을 댄 채 오래 멈춘 획 하나가 전체를 붙잡지 않게 한다. */
        private const val MAX_STROKE_MILLIS = 1_500L

        /** 전체를 [maxMillis] 안에 끝내는 배속. 짧은 글자는 실제 빠르기 그대로 1이다. */
        fun speedToFit(strokeMillis: List<Long>, maxMillis: Int): Float =
            (StrokeReplayTimeline(strokeMillis).totalMillis / maxMillis.toFloat()).coerceAtLeast(1f)
    }
}

fun Stroke.durationMillis(): Long = inputs.getDurationMillis()

/** 앞에서부터 [progress]만큼만 쓴 획. 아직 시작 전이면 null, 다 썼으면 원본을 그대로 준다. */
fun Stroke.writtenUpTo(progress: Float): Stroke? {
    if (progress <= 0f) return null
    if (progress >= 1f) return this
    val duration = durationMillis()
    // 시각이 없는 기록은 점 개수로 나눈다.
    val lastIndex = (inputs.size * progress).toInt()
    val partial = MutableStrokeInputBatch()
    val scratch = StrokeInput()
    for (i in 0 until inputs.size) {
        inputs.populate(i, scratch)
        val written = if (duration > 0L) scratch.elapsedTimeMillis <= duration * progress else i <= lastIndex
        if (!written) break
        partial.add(scratch)
    }
    return if (partial.size == 0) null else Stroke(brush = brush, inputs = partial)
}
