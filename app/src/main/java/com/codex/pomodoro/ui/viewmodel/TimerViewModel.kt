package com.codex.pomodoro.ui.viewmodel

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.codex.pomodoro.AppContainer
import com.codex.pomodoro.data.db.CategoryEntity
import com.codex.pomodoro.data.preferences.PreferencesManager
import com.codex.pomodoro.data.preferences.TimerSession
import com.codex.pomodoro.domain.TimerMode
import com.codex.pomodoro.service.TimerService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TimerUiState(
    val session: TimerSession = TimerSession(),
    val displayTime: String = "00:00",
    val progress: Float = 0f,
    val elapsedSeconds: Int = 0,
)

class TimerViewModel(
    private val appContext: Context,
    private val preferencesManager: PreferencesManager,
) : ViewModel() {
    private val ticker = MutableStateFlow(SystemClock.elapsedRealtime())
    private var requestedCountdownCompletionForStart: Long? = null

    private val session = preferencesManager.timerSession
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TimerSession())

    val uiState: StateFlow<TimerUiState> = combine(session, ticker) { timerSession, now ->
        TimerUiState(
            session = timerSession,
            displayTime = timerSession.displayTime(now),
            progress = timerSession.progress(now).coerceIn(0f, 1f),
            elapsedSeconds = timerSession.currentElapsedSeconds(now),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TimerUiState())

    init {
        viewModelScope.launch {
            while (true) {
                val now = SystemClock.elapsedRealtime()
                ticker.value = now
                completeCountdownIfElapsed(now)
                delay(1_000)
            }
        }
    }

    private fun completeCountdownIfElapsed(nowElapsedRealtime: Long) {
        val current = session.value
        if (
            current.isRunning &&
            current.mode == TimerMode.CountDown &&
            current.currentElapsedSeconds(nowElapsedRealtime) >= current.targetDuration
        ) {
            val startKey = current.startTimestamp ?: current.startElapsedRealtime
            if (requestedCountdownCompletionForStart != startKey) {
                requestedCountdownCompletionForStart = startKey
                dispatch(TimerService.ACTION_COMPLETE_COUNTDOWN)
            }
        } else if (!current.isRunning || current.mode != TimerMode.CountDown) {
            requestedCountdownCompletionForStart = null
        }
    }

    fun setMode(mode: TimerMode) {
        val current = session.value
        if (current.isRunning) return
        viewModelScope.launch {
            preferencesManager.saveTimerSession(
                current.copy(
                    mode = mode,
                    elapsed = 0,
                    isFinished = false,
                ),
            )
        }
    }

    fun setTargetDuration(seconds: Int) {
        val current = session.value
        if (current.isRunning) return
        viewModelScope.launch {
            preferencesManager.saveTimerSession(
                current.copy(
                    targetDuration = seconds,
                    elapsed = 0,
                    isFinished = false,
                ),
            )
        }
    }

    fun start(category: CategoryEntity) {
        val current = session.value
        val intent = Intent(appContext, TimerService::class.java)
            .setAction(TimerService.ACTION_START)
            .putExtra(TimerService.EXTRA_CATEGORY_ID, category.id)
            .putExtra(TimerService.EXTRA_CATEGORY_NAME, category.name)
            .putExtra(TimerService.EXTRA_MODE, current.mode.wireValue)
            .putExtra(TimerService.EXTRA_TARGET_DURATION, current.targetDuration)
        ContextCompat.startForegroundService(appContext, intent)
    }

    fun pause() {
        dispatch(TimerService.ACTION_PAUSE)
    }

    fun resume() {
        dispatch(TimerService.ACTION_RESUME)
    }

    fun stop() {
        dispatch(TimerService.ACTION_STOP)
    }

    fun dismissFinished() {
        dispatch(TimerService.ACTION_DISMISS_FINISHED)
    }

    private fun dispatch(action: String) {
        val intent = Intent(appContext, TimerService::class.java).setAction(action)
        if (action == TimerService.ACTION_RESUME) {
            ContextCompat.startForegroundService(appContext, intent)
        } else {
            appContext.startService(intent)
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return TimerViewModel(
                        appContext = container.appContext,
                        preferencesManager = container.preferencesManager,
                    ) as T
                }
            }
    }
}
