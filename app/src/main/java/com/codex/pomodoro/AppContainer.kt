package com.codex.pomodoro

import android.content.Context
import com.codex.pomodoro.data.LifeUpIntegration
import com.codex.pomodoro.data.PomodoroRepository
import com.codex.pomodoro.data.backup.JsonTransferRepository
import com.codex.pomodoro.data.db.PomodoroDatabase
import com.codex.pomodoro.data.preferences.PreferencesManager
import com.codex.pomodoro.data.sync.WebDavSyncRepository

class AppContainer(
    context: Context,
    private val isAppForeground: () -> Boolean = { true },
) {
    val appContext: Context = context.applicationContext

    val preferencesManager: PreferencesManager by lazy {
        PreferencesManager(appContext)
    }

    val database: PomodoroDatabase by lazy {
        PomodoroDatabase.create(appContext)
    }

    val repository: PomodoroRepository by lazy {
        PomodoroRepository(
            database = database,
            onMutated = { preferencesManager.markUnsynced() },
        )
    }

    val jsonTransferRepository: JsonTransferRepository by lazy {
        JsonTransferRepository(repository)
    }

    val lifeUpIntegration: LifeUpIntegration by lazy {
        LifeUpIntegration(
            context = appContext,
            preferencesManager = preferencesManager,
            isAppForeground = isAppForeground,
        )
    }

    val webDavSyncRepository: WebDavSyncRepository by lazy {
        WebDavSyncRepository(
            repository = repository,
            preferencesManager = preferencesManager,
        )
    }
}
