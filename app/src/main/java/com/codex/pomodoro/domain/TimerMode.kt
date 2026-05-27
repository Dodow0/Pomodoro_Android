package com.codex.pomodoro.domain

enum class TimerMode(val wireValue: String) {
    CountUp("countup"),
    CountDown("countdown");

    companion object {
        fun fromWire(value: String?): TimerMode =
            entries.firstOrNull { it.wireValue == value } ?: CountUp
    }
}
