package com.codex.pomodoro

import android.app.Application

class PomodoroApplication : Application() {
    val visibilityTracker = AppVisibilityTracker()

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        registerActivityLifecycleCallbacks(visibilityTracker)
        container = AppContainer(
            context = this,
            isAppForeground = { visibilityTracker.isForeground },
        )
    }
}
