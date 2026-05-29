package com.codex.pomodoro.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.codex.pomodoro.MainActivity
import com.codex.pomodoro.R
import com.codex.pomodoro.data.preferences.TimerSession
import com.codex.pomodoro.domain.DateHelpers
import com.codex.pomodoro.domain.TimerMode

class TimerNotificationManager(
    private val context: Context,
) {
    private val platformNotificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            "Pomodoro timer",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Shows the active Pomodoro timer"
            setShowBadge(false)
        }

        platformNotificationManager.createNotificationChannel(channel)
    }

    fun buildTimerNotification(
        session: TimerSession,
        displayTime: String,
    ): Notification {
        ensureChannel()

        val contentIntent = PendingIntent.getActivity(
            context,
            10,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_timer)
            .setContentTitle(session.selectedCategoryName ?: "Pomodoro")
            .setContentText(displayTime)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setOnlyAlertOnce(true)
            .setOngoing(session.isRunning)
            .setContentIntent(contentIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        if (session.isRunning) {
            val nowElapsedRealtime = SystemClock.elapsedRealtime()
            val whenMillis = when (session.mode) {
                TimerMode.CountUp -> System.currentTimeMillis() - session.currentElapsedSeconds(nowElapsedRealtime) * 1000L
                TimerMode.CountDown -> System.currentTimeMillis() + session.displaySeconds(nowElapsedRealtime) * 1000L
            }
            builder
                .setWhen(whenMillis)
                .setUsesChronometer(true)
                .setChronometerCountDown(session.mode == TimerMode.CountDown)
        }

        if (session.isRunning) {
            builder.addAction(
                R.drawable.ic_pause,
                "暂停",
                serviceAction(TimerService.ACTION_PAUSE, 11),
            )
        } else if (session.hasCategory) {
            builder.addAction(
                R.drawable.ic_play,
                "继续",
                serviceAction(TimerService.ACTION_RESUME, 12),
            )
        }

        builder.addAction(
            R.drawable.ic_stop,
            "停止",
            serviceAction(TimerService.ACTION_STOP, 13),
        )

        return builder.build()
    }

    fun showFinished(categoryName: String?, durationSeconds: Int) {
        ensureChannel()
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_timer)
            .setContentTitle("计时完成")
            .setContentText("${categoryName ?: "Pomodoro"} · ${DateHelpers.formatDuration(durationSeconds)} 已自动保存")
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        notifySafely(NOTIFICATION_ID, notification)
    }

    fun notifyTimer(session: TimerSession, displayTime: String) {
        notifySafely(NOTIFICATION_ID, buildTimerNotification(session, displayTime))
    }

    fun cancel() {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    private fun serviceAction(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, TimerService::class.java).setAction(action)
        return PendingIntent.getService(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun notifySafely(id: Int, notification: Notification) {
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
            // Android 13+ may deny notification display; the foreground service state still persists.
        }
    }

    companion object {
        const val CHANNEL_ID = "pomodoro_timer_active"
        const val NOTIFICATION_ID = 42
    }
}
