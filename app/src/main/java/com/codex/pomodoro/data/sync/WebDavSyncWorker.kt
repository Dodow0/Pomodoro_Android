package com.codex.pomodoro.data.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.codex.pomodoro.AppContainer
import com.codex.pomodoro.PomodoroApplication

class WebDavSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        return try {
            val container = (applicationContext as? PomodoroApplication)?.container
                ?: AppContainer(applicationContext)
            container.webDavSyncRepository.smartMerge()
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
