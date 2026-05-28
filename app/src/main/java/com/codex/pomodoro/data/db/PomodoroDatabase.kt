package com.codex.pomodoro.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CategoryEntity::class,
        TimerRecordEntity::class,
    ],
    version = 2,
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
            )
                .addMigrations(MIGRATION_1_2)
                .build()

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE categories ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_categories_sortOrder ON categories(sortOrder)")
            }
        }
    }
}
