package com.codex.pomodoro.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.codex.pomodoro.data.preferences.PreferencesManager
import kotlinx.coroutines.flow.first

data class LifeUpSyncResult(
    val triggered: Boolean,
    val reason: String,
    val url: String? = null,
)

class LifeUpIntegration(
    private val context: Context,
    private val preferencesManager: PreferencesManager,
    private val isAppForeground: () -> Boolean,
) {
    suspend fun syncPomodoroToLifeUp(
        taskName: String?,
        startTimeMs: Long?,
        durationSeconds: Int,
        rewardTomatoes: Boolean = true,
    ): LifeUpSyncResult {
        if (!preferencesManager.lifeUpSyncEnabled.first()) {
            return LifeUpSyncResult(triggered = false, reason = "disabled")
        }

        val durationMs = durationSeconds * 1000L
        if (durationMs < LIFEUP_MIN_DURATION_MS) {
            return LifeUpSyncResult(triggered = false, reason = "duration_too_short")
        }

        val pendingSync = LifeUpPendingSync(
            taskName = taskName,
            startTimeMs = startTimeMs?.takeIf { it > 0 },
            durationSeconds = durationSeconds,
            rewardTomatoes = rewardTomatoes,
        )
        val url = buildLifeUpPomodoroUrl(pendingSync)

        if (!isAppForeground()) {
            preferencesManager.enqueueLifeUpSync(pendingSync)
            return LifeUpSyncResult(triggered = false, reason = "queued_background", url = url)
        }

        val result = triggerPomodoroSync(pendingSync)
        if (!result.triggered) {
            preferencesManager.enqueueLifeUpSync(pendingSync)
            return result.copy(reason = "queued_${result.reason}")
        }
        return result
    }

    suspend fun syncPendingPomodoroToLifeUp(pendingSync: LifeUpPendingSync): LifeUpSyncResult {
        if (!preferencesManager.lifeUpSyncEnabled.first()) {
            return LifeUpSyncResult(triggered = false, reason = "disabled")
        }

        val result = triggerPomodoroSync(pendingSync)
        if (result.triggered) {
            preferencesManager.removePendingLifeUpSync(pendingSync.createdAtMs)
        }
        return result
    }

    private fun triggerPomodoroSync(pendingSync: LifeUpPendingSync): LifeUpSyncResult {
        val url = buildLifeUpPomodoroUrl(pendingSync)

        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            LifeUpSyncResult(triggered = true, reason = "triggered", url = url)
        } catch (_: ActivityNotFoundException) {
            LifeUpSyncResult(triggered = false, reason = "launch_failed", url = url)
        } catch (_: SecurityException) {
            LifeUpSyncResult(triggered = false, reason = "launch_failed", url = url)
        }
    }

    companion object {
        const val LIFEUP_MIN_DURATION_MS = 30_000L

        fun buildLifeUpPomodoroUrl(pendingSync: LifeUpPendingSync): String {
            val durationMs = pendingSync.durationSeconds * 1000L
            val safeEndTime = pendingSync.startTimeMs?.plus(durationMs)
            return buildLifeUpPomodoroUrl(
                taskName = pendingSync.taskName,
                startTimeMs = pendingSync.startTimeMs,
                endTimeMs = safeEndTime,
                durationMs = durationMs,
                rewardTomatoes = pendingSync.rewardTomatoes,
            )
        }

        fun buildLifeUpPomodoroUrl(
            taskName: String?,
            startTimeMs: Long?,
            endTimeMs: Long?,
            durationMs: Long,
            rewardTomatoes: Boolean,
        ): String {
            val builder = Uri.parse("lifeup://api/add_pomodoro").buildUpon()
            if (!taskName.isNullOrBlank()) {
                builder.appendQueryParameter("task_name", taskName)
            }
            startTimeMs?.let { builder.appendQueryParameter("start_time", it.toString()) }
            endTimeMs?.let { builder.appendQueryParameter("end_time", it.toString()) }
            builder.appendQueryParameter("duration", durationMs.toString())
            if (rewardTomatoes) {
                builder.appendQueryParameter("reward_tomatoes", "true")
            }
            return builder.build().toString()
        }
    }
}
