package com.codex.pomodoro.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CategoryEntity::class,
        TimerRecordEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class PomodoroDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun timerRecordDao(): TimerRecordDao

    companion object {
        fun create(context: Context): PomodoroDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                PomodoroDatabase::class.java,
                "pomodoro.db",
            ).build()
    }
}
