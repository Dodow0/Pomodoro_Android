package com.codex.pomodoro.data.preferences

import com.codex.pomodoro.domain.TimerMode
import kotlin.math.max
import kotlin.math.min

data class TimerSession(
    val isRunning: Boolean = false,
    val selectedCategoryId: Long? = null,
    val selectedCategoryName: String? = null,
    val startTimestamp: Long? = null,
    val elapsed: Int = 0,
    val mode: TimerMode = TimerMode.CountUp,
    val targetDuration: Int = 25 * 60,
    val isFinished: Boolean = false,
) {
    val hasCategory: Boolean = selectedCategoryId != null

    fun currentElapsedSeconds(nowMillis: Long = System.currentTimeMillis()): Int {
        if (!isRunning || startTimestamp == null) return elapsed

        val raw = max(0, ((nowMillis - startTimestamp) / 1000).toInt())
        return when (mode) {
            TimerMode.CountUp -> raw
            TimerMode.CountDown -> min(raw, targetDuration)
        }
    }

    fun displaySeconds(nowMillis: Long = System.currentTimeMillis()): Int {
        val currentElapsed = currentElapsedSeconds(nowMillis)
        return when (mode) {
            TimerMode.CountUp -> currentElapsed
            TimerMode.CountDown -> max(0, targetDuration - currentElapsed)
        }
    }

    fun displayTime(nowMillis: Long = System.currentTimeMillis()): String {
        val seconds = displaySeconds(nowMillis)
        val minutes = seconds / 60
        val remainder = seconds % 60
        return "%02d:%02d".format(minutes, remainder)
    }

    fun progress(nowMillis: Long = System.currentTimeMillis()): Float {
        if (mode != TimerMode.CountDown || targetDuration <= 0) return 0f
        return currentElapsedSeconds(nowMillis).toFloat() / targetDuration.toFloat()
    }
}
