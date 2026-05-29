package com.codex.pomodoro.data.preferences

import android.os.SystemClock
import com.codex.pomodoro.domain.TimerMode
import kotlin.math.max
import kotlin.math.min

data class TimerSession(
    val isRunning: Boolean = false,
    val selectedCategoryId: Long? = null,
    val selectedCategoryName: String? = null,
    val startTimestamp: Long? = null,
    val startElapsedRealtime: Long? = null,
    val elapsed: Int = 0,
    val mode: TimerMode = TimerMode.CountUp,
    val targetDuration: Int = 25 * 60,
    val isFinished: Boolean = false,
) {
    val hasCategory: Boolean = selectedCategoryId != null

    fun currentElapsedSeconds(nowElapsedRealtime: Long = SystemClock.elapsedRealtime()): Int {
        if (!isRunning || startElapsedRealtime == null) return elapsed

        val raw = max(0, ((nowElapsedRealtime - startElapsedRealtime) / 1000).toInt())
        return when (mode) {
            TimerMode.CountUp -> raw
            TimerMode.CountDown -> min(raw, targetDuration)
        }
    }

    fun displaySeconds(nowElapsedRealtime: Long = SystemClock.elapsedRealtime()): Int {
        val currentElapsed = currentElapsedSeconds(nowElapsedRealtime)
        return when (mode) {
            TimerMode.CountUp -> currentElapsed
            TimerMode.CountDown -> max(0, targetDuration - currentElapsed)
        }
    }

    fun displayTime(nowElapsedRealtime: Long = SystemClock.elapsedRealtime()): String {
        val seconds = displaySeconds(nowElapsedRealtime)
        val minutes = seconds / 60
        val remainder = seconds % 60
        return "%02d:%02d".format(minutes, remainder)
    }

    fun progress(nowElapsedRealtime: Long = SystemClock.elapsedRealtime()): Float {
        if (mode != TimerMode.CountDown || targetDuration <= 0) return 0f
        return currentElapsedSeconds(nowElapsedRealtime).toFloat() / targetDuration.toFloat()
    }
}
