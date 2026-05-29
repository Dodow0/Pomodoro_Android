package com.codex.pomodoro.data.preferences

import android.content.Context
import android.os.SystemClock
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.codex.pomodoro.data.LifeUpPendingSync
import com.codex.pomodoro.domain.TimerMode
import kotlinx.serialization.decodeFromString
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.pomodoroDataStore by preferencesDataStore(name = "pomodoro_preferences")

class PreferencesManager(
    context: Context,
) {
    private val dataStore = context.applicationContext.pomodoroDataStore
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val timerSession: Flow<TimerSession> = dataStore.data.map { preferences ->
        val nowMillis = System.currentTimeMillis()
        val nowElapsedRealtime = SystemClock.elapsedRealtime()
        val startedAt = preferences[Keys.timerStartTimestamp]?.takeIf { it > 0 }
        val savedStartElapsedRealtime = preferences[Keys.timerStartElapsedRealtime]?.takeIf { it > 0 }
        val savedElapsed = preferences[Keys.timerElapsed] ?: 0
        val isRunning = preferences[Keys.timerIsRunning] ?: false
        val shouldRebuildMonotonicStart = isRunning &&
            startedAt != null &&
            (savedStartElapsedRealtime == null || savedStartElapsedRealtime > nowElapsedRealtime)
        val migratedStartElapsedRealtime = if (shouldRebuildMonotonicStart) {
            val wallElapsedSeconds = ((nowMillis - startedAt) / 1000).coerceAtLeast(0)
            nowElapsedRealtime - wallElapsedSeconds * 1000L
        } else {
            savedStartElapsedRealtime
        }
        val session = TimerSession(
            isRunning = isRunning,
            selectedCategoryId = preferences[Keys.timerCategoryId]?.takeIf { it > 0 },
            selectedCategoryName = preferences[Keys.timerCategoryName],
            startTimestamp = startedAt,
            startElapsedRealtime = migratedStartElapsedRealtime,
            elapsed = savedElapsed,
            mode = TimerMode.fromWire(preferences[Keys.timerMode]),
            targetDuration = preferences[Keys.timerTargetDuration] ?: 25 * 60,
            isFinished = preferences[Keys.timerIsFinished] ?: false,
        )
        val wallAge = startedAt?.let { nowMillis - it }
        val monotonicAge = session.startElapsedRealtime?.let { nowElapsedRealtime - it }
        val canRestoreSession = session.hasCategory && startedAt != null && if (session.isRunning) {
            monotonicAge != null && monotonicAge in 0..MAX_RESTORE_AGE_MS
        } else {
            wallAge != null && wallAge in 0..MAX_RESTORE_AGE_MS
        }
        if (canRestoreSession) {
            session
        } else if (session.isFinished) {
            session
        } else {
            TimerSession(mode = session.mode, targetDuration = session.targetDuration)
        }
    }

    val hasUnsyncedChanges: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[Keys.hasUnsyncedChanges] ?: false
    }

    val lifeUpSyncEnabled: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[Keys.lifeUpSyncEnabled] ?: false
    }

    val pendingLifeUpSyncs: Flow<List<LifeUpPendingSync>> = dataStore.data.map { preferences ->
        decodePendingLifeUpSyncs(preferences[Keys.lifeUpPendingSyncs])
    }

    val darkThemeEnabled: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[Keys.darkThemeEnabled] ?: false
    }

    val timerNotificationPermissionAsked: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[Keys.timerNotificationPermissionAsked] ?: false
    }

    val pictureInPictureEnabled: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[Keys.pictureInPictureEnabled] ?: false
    }

    val webDavConfig: Flow<WebDavConfig?> = dataStore.data.map { preferences ->
        val url = preferences[Keys.webDavUrl].orEmpty()
        val username = preferences[Keys.webDavUsername].orEmpty()
        val password = preferences[Keys.webDavPassword].orEmpty()
        if (url.isBlank()) {
            null
        } else {
            WebDavConfig(url = url.trimEnd('/'), username = username, password = password)
        }
    }

    suspend fun saveTimerSession(session: TimerSession) {
        dataStore.edit { preferences ->
            preferences[Keys.timerIsRunning] = session.isRunning
            preferences[Keys.timerCategoryId] = session.selectedCategoryId ?: 0L
            preferences[Keys.timerCategoryName] = session.selectedCategoryName.orEmpty()
            preferences[Keys.timerStartTimestamp] = session.startTimestamp ?: 0L
            preferences[Keys.timerStartElapsedRealtime] = session.startElapsedRealtime ?: 0L
            preferences[Keys.timerElapsed] = session.elapsed
            preferences[Keys.timerMode] = session.mode.wireValue
            preferences[Keys.timerTargetDuration] = session.targetDuration
            preferences[Keys.timerIsFinished] = session.isFinished
        }
    }

    suspend fun clearTimerSession() {
        dataStore.edit { preferences ->
            preferences.remove(Keys.timerIsRunning)
            preferences.remove(Keys.timerCategoryId)
            preferences.remove(Keys.timerCategoryName)
            preferences.remove(Keys.timerStartTimestamp)
            preferences.remove(Keys.timerStartElapsedRealtime)
            preferences.remove(Keys.timerElapsed)
            preferences.remove(Keys.timerMode)
            preferences.remove(Keys.timerTargetDuration)
            preferences.remove(Keys.timerIsFinished)
        }
    }

    suspend fun resetTimerSessionPreservingSettings(session: TimerSession) {
        saveTimerSession(
            TimerSession(
                mode = session.mode,
                targetDuration = session.targetDuration,
            ),
        )
    }

    suspend fun markUnsynced() {
        dataStore.edit { preferences ->
            preferences[Keys.hasUnsyncedChanges] = true
        }
    }

    suspend fun markSynced() {
        dataStore.edit { preferences ->
            preferences[Keys.hasUnsyncedChanges] = false
        }
    }

    suspend fun setLifeUpSyncEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[Keys.lifeUpSyncEnabled] = enabled
        }
    }

    suspend fun enqueueLifeUpSync(sync: LifeUpPendingSync) {
        dataStore.edit { preferences ->
            val current = decodePendingLifeUpSyncs(preferences[Keys.lifeUpPendingSyncs])
            preferences[Keys.lifeUpPendingSyncs] = json.encodeToString(current + sync)
        }
    }

    suspend fun removePendingLifeUpSync(createdAtMs: Long) {
        dataStore.edit { preferences ->
            val current = decodePendingLifeUpSyncs(preferences[Keys.lifeUpPendingSyncs])
            preferences[Keys.lifeUpPendingSyncs] = json.encodeToString(
                current.filterNot { it.createdAtMs == createdAtMs },
            )
        }
    }

    suspend fun setDarkThemeEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[Keys.darkThemeEnabled] = enabled
        }
    }

    suspend fun setTimerNotificationPermissionAsked(asked: Boolean) {
        dataStore.edit { preferences ->
            preferences[Keys.timerNotificationPermissionAsked] = asked
        }
    }

    suspend fun setPictureInPictureEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[Keys.pictureInPictureEnabled] = enabled
        }
    }

    suspend fun saveWebDavConfig(config: WebDavConfig) {
        dataStore.edit { preferences ->
            preferences[Keys.webDavUrl] = config.url.trimEnd('/')
            preferences[Keys.webDavUsername] = config.username
            preferences[Keys.webDavPassword] = config.password
        }
    }

    private fun decodePendingLifeUpSyncs(raw: String?): List<LifeUpPendingSync> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<LifeUpPendingSync>>(raw) }
            .getOrDefault(emptyList())
    }

    private object Keys {
        val timerIsRunning = booleanPreferencesKey("timer_is_running")
        val timerCategoryId = longPreferencesKey("timer_category_id")
        val timerCategoryName = stringPreferencesKey("timer_category_name")
        val timerStartTimestamp = longPreferencesKey("timer_start_timestamp")
        val timerStartElapsedRealtime = longPreferencesKey("timer_start_elapsed_realtime")
        val timerElapsed = intPreferencesKey("timer_elapsed")
        val timerMode = stringPreferencesKey("timer_mode")
        val timerTargetDuration = intPreferencesKey("timer_target_duration")
        val timerIsFinished = booleanPreferencesKey("timer_is_finished")
        val hasUnsyncedChanges = booleanPreferencesKey("sync_has_unsynced_changes")
        val lifeUpSyncEnabled = booleanPreferencesKey("lifeup_sync_enabled")
        val lifeUpPendingSyncs = stringPreferencesKey("lifeup_pending_syncs")
        val darkThemeEnabled = booleanPreferencesKey("theme_dark_enabled")
        val timerNotificationPermissionAsked = booleanPreferencesKey("timer_notification_permission_asked")
        val pictureInPictureEnabled = booleanPreferencesKey("picture_in_picture_enabled")
        val webDavUrl = stringPreferencesKey("webdav_url")
        val webDavUsername = stringPreferencesKey("webdav_username")
        val webDavPassword = stringPreferencesKey("webdav_password")
    }

    private companion object {
        const val MAX_RESTORE_AGE_MS = 24 * 60 * 60 * 1000L
    }
}
