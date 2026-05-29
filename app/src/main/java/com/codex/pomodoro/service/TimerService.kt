package com.codex.pomodoro.service

import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import com.codex.pomodoro.PomodoroApplication
import com.codex.pomodoro.data.db.TimerRecordEntity
import com.codex.pomodoro.data.preferences.TimerSession
import com.codex.pomodoro.domain.DateHelpers
import com.codex.pomodoro.domain.TimerMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class TimerService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickerJob: Job? = null
    private var countdownCompletionInProgress = false
    private lateinit var notifier: TimerNotificationManager

    private val container by lazy {
        (application as PomodoroApplication).container
    }

    override fun onCreate() {
        super.onCreate()
        notifier = TimerNotificationManager(this)
        notifier.ensureChannel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> handleStart(intent)
            ACTION_PAUSE -> handlePause()
            ACTION_RESUME -> handleResume()
            ACTION_STOP -> handleStop()
            ACTION_COMPLETE_COUNTDOWN -> handleCompleteCountdown()
            ACTION_DISMISS_FINISHED -> handleDismissFinished()
            null -> handleRestoreIfRunning()
        }
        return START_STICKY
    }

    private fun handleStart(intent: Intent) {
        val categoryId = intent.getLongExtra(EXTRA_CATEGORY_ID, 0L).takeIf { it > 0 } ?: return
        val categoryName = intent.getStringExtra(EXTRA_CATEGORY_NAME).orEmpty()
        val mode = TimerMode.fromWire(intent.getStringExtra(EXTRA_MODE))
        val targetDuration = intent.getIntExtra(EXTRA_TARGET_DURATION, 25 * 60)
        val session = TimerSession(
            isRunning = true,
            selectedCategoryId = categoryId,
            selectedCategoryName = categoryName,
            startTimestamp = System.currentTimeMillis(),
            startElapsedRealtime = SystemClock.elapsedRealtime(),
            elapsed = 0,
            mode = mode,
            targetDuration = targetDuration,
        )

        startForegroundTimer(session)
        serviceScope.launch {
            container.preferencesManager.saveTimerSession(session)
            startTicker()
        }
    }

    private fun handlePause() {
        serviceScope.launch {
            val session = container.preferencesManager.timerSession.first()
            if (!session.isRunning) return@launch
            val paused = session.copy(
                isRunning = false,
                elapsed = session.currentElapsedSeconds(),
            )
            container.preferencesManager.saveTimerSession(paused)
            tickerJob?.cancel()
            notifier.notifyTimer(paused)
        }
    }

    private fun handleResume() {
        serviceScope.launch {
            val session = container.preferencesManager.timerSession.first()
            if (session.isRunning || !session.hasCategory) return@launch
            val resumed = session.copy(
                isRunning = true,
                startTimestamp = System.currentTimeMillis() - session.elapsed * 1000L,
                startElapsedRealtime = SystemClock.elapsedRealtime() - session.elapsed * 1000L,
                isFinished = false,
            )
            startForegroundTimer(resumed)
            container.preferencesManager.saveTimerSession(resumed)
            startTicker()
        }
    }

    private fun handleStop() {
        serviceScope.launch {
            val session = container.preferencesManager.timerSession.first()
            tickerJob?.cancel()
            completeSession(session, finishedByCountdown = false)
            stopForegroundCompat(removeNotification = true)
            stopSelf()
        }
    }

    private fun handleCompleteCountdown() {
        serviceScope.launch {
            val session = container.preferencesManager.timerSession.first()
            if (completeCountdownIfElapsed(session)) {
                tickerJob?.cancel()
            }
        }
    }

    private fun handleDismissFinished() {
        serviceScope.launch {
            val session = container.preferencesManager.timerSession.first()
            container.preferencesManager.resetTimerSessionPreservingSettings(session)
            notifier.cancel()
            stopSelf()
        }
    }

    private fun handleRestoreIfRunning() {
        serviceScope.launch {
            val session = container.preferencesManager.timerSession.first()
            if (!session.isRunning || !session.hasCategory) {
                stopSelf()
                return@launch
            }
            startForegroundTimer(session)
            startTicker()
        }
    }

    private fun startForegroundTimer(session: TimerSession) {
        startForeground(
            TimerNotificationManager.NOTIFICATION_ID,
            notifier.buildTimerNotification(session),
        )
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            while (isActive) {
                val session = container.preferencesManager.timerSession.first()
                if (!session.isRunning) return@launch

                if (completeCountdownIfElapsed(session)) {
                    return@launch
                }

                startForegroundTimer(session)
                delay(1_000)
            }
        }
    }

    private suspend fun completeCountdownIfElapsed(session: TimerSession): Boolean {
        if (
            countdownCompletionInProgress ||
            !session.isRunning ||
            session.mode != TimerMode.CountDown ||
            session.currentElapsedSeconds() < session.targetDuration
        ) {
            return false
        }

        countdownCompletionInProgress = true
        try {
            completeSession(session.copy(elapsed = session.targetDuration), finishedByCountdown = true)
            stopForegroundCompat(removeNotification = false)
            notifier.showFinished(session.selectedCategoryName, session.targetDuration)
            stopSelf()
            return true
        } finally {
            countdownCompletionInProgress = false
        }
    }

    private suspend fun completeSession(
        session: TimerSession,
        finishedByCountdown: Boolean,
    ) {
        val categoryId = session.selectedCategoryId
        val actualDuration = if (finishedByCountdown) {
            session.targetDuration
        } else {
            session.currentElapsedSeconds()
        }
        val startedAt = session.startTimestamp
            ?: (System.currentTimeMillis() - actualDuration * 1000L)

        if (categoryId != null && actualDuration > 5) {
            val records = DateHelpers.splitByMidnight(startedAt, actualDuration).map { segment ->
                TimerRecordEntity(
                    categoryId = categoryId,
                    date = segment.date,
                    startTime = segment.startTime,
                    duration = segment.duration,
                )
            }
            container.repository.addRecords(records)
            container.lifeUpIntegration.syncPomodoroToLifeUp(
                taskName = session.selectedCategoryName,
                startTimeMs = startedAt,
                durationSeconds = actualDuration,
                rewardTomatoes = true,
            )
        }

        if (finishedByCountdown) {
            container.preferencesManager.saveTimerSession(
                TimerSession(
                    mode = session.mode,
                    targetDuration = session.targetDuration,
                    isFinished = true,
                ),
            )
        } else {
            container.preferencesManager.resetTimerSessionPreservingSettings(session)
        }
    }

    private fun stopForegroundCompat(removeNotification: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(
                if (removeNotification) {
                    STOP_FOREGROUND_REMOVE
                } else {
                    STOP_FOREGROUND_DETACH
                },
            )
        } else {
            @Suppress("DEPRECATION")
            stopForeground(removeNotification)
        }
    }

    override fun onDestroy() {
        tickerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.codex.pomodoro.timer.START"
        const val ACTION_PAUSE = "com.codex.pomodoro.timer.PAUSE"
        const val ACTION_RESUME = "com.codex.pomodoro.timer.RESUME"
        const val ACTION_STOP = "com.codex.pomodoro.timer.STOP"
        const val ACTION_COMPLETE_COUNTDOWN = "com.codex.pomodoro.timer.COMPLETE_COUNTDOWN"
        const val ACTION_DISMISS_FINISHED = "com.codex.pomodoro.timer.DISMISS_FINISHED"

        const val EXTRA_CATEGORY_ID = "extra_category_id"
        const val EXTRA_CATEGORY_NAME = "extra_category_name"
        const val EXTRA_MODE = "extra_mode"
        const val EXTRA_TARGET_DURATION = "extra_target_duration"
    }
}
