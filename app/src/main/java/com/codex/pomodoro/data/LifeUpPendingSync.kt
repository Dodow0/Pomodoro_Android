package com.codex.pomodoro.data

import kotlinx.serialization.Serializable

@Serializable
data class LifeUpPendingSync(
    val taskName: String? = null,
    val startTimeMs: Long? = null,
    val durationSeconds: Int,
    val rewardTomatoes: Boolean = true,
    val createdAtMs: Long = System.currentTimeMillis(),
)
