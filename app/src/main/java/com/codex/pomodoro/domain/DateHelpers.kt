package com.codex.pomodoro.domain

import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import kotlin.math.min

data class DateRange(
    val start: String,
    val end: String,
    val label: String,
)

data class TimerSegment(
    val date: String,
    val startTime: Long,
    val duration: Int,
)

enum class StatsRangeMode {
    Day,
    Week,
    Month,
    Custom,
}

object DateHelpers {
    private val dateFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun today(zoneId: ZoneId = ZoneId.systemDefault()): String =
        LocalDate.now(zoneId).format(dateFormatter)

    fun localDateString(
        epochMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String = Instant.ofEpochMilli(epochMillis)
        .atZone(zoneId)
        .toLocalDate()
        .format(dateFormatter)

    fun getDateRange(
        mode: StatsRangeMode,
        offset: Int = 0,
        now: LocalDate = LocalDate.now(),
    ): DateRange {
        return when (mode) {
            StatsRangeMode.Day -> {
                val date = now.plusDays(offset.toLong())
                val value = date.format(dateFormatter)
                DateRange(value, value, value)
            }

            StatsRangeMode.Week -> {
                val target = now.plusWeeks(offset.toLong())
                val monday = target.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val sunday = monday.plusDays(6)
                val start = monday.format(dateFormatter)
                val end = sunday.format(dateFormatter)
                DateRange(start, end, "$start ~ $end")
            }

            StatsRangeMode.Month -> {
                val target = YearMonth.from(now).plusMonths(offset.toLong())
                val start = target.atDay(1).format(dateFormatter)
                val end = target.atEndOfMonth().format(dateFormatter)
                DateRange(start, end, "${target.year}年${target.monthValue}月")
            }

            StatsRangeMode.Custom -> DateRange("", "", "自定义范围")
        }
    }

    fun customDateRange(start: String, end: String): DateRange {
        if (start.isBlank() || end.isBlank()) return DateRange("", "", "请选择自定义范围")
        return DateRange(start, end, "$start ~ $end")
    }

    fun formatTimeRange(startTimeMs: Long, durationSeconds: Int): String {
        val formatter = DateTimeFormatter.ofPattern("HH:mm")
        val start = Instant.ofEpochMilli(startTimeMs).atZone(ZoneId.systemDefault())
        val end = Instant.ofEpochMilli(startTimeMs + durationSeconds * 1000L)
            .atZone(ZoneId.systemDefault())
        return "${start.format(formatter)} - ${end.format(formatter)}"
    }

    fun splitByMidnight(
        startTimeMillis: Long,
        durationSeconds: Int,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): List<TimerSegment> {
        if (durationSeconds <= 0) return emptyList()

        val segments = mutableListOf<TimerSegment>()
        var remaining = durationSeconds
        var segmentStart = Instant.ofEpochMilli(startTimeMillis).atZone(zoneId)

        while (remaining > 0) {
            val nextMidnight = segmentStart.toLocalDate()
                .plusDays(1)
                .atStartOfDay(zoneId)
            val secondsUntilMidnight = Duration.between(segmentStart, nextMidnight)
                .seconds
                .coerceAtLeast(1L)
            val segmentDuration = min(remaining, secondsUntilMidnight.toInt())

            segments += TimerSegment(
                date = segmentStart.toLocalDate().format(dateFormatter),
                startTime = segmentStart.toInstant().toEpochMilli(),
                duration = segmentDuration,
            )

            remaining -= segmentDuration
            segmentStart = nextMidnight
        }

        return segments
    }

    fun formatDuration(seconds: Int): String {
        if (seconds < 60) return "${seconds}s"
        val hours = seconds / 3600
        val minutes = seconds % 3600 / 60
        if (hours == 0) return "${minutes}m"
        if (minutes == 0) return "${hours}h"
        return "${hours}h ${minutes}m"
    }
}
