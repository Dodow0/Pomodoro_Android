package com.codex.pomodoro.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class CategoryDuration(
    val categoryId: Long,
    val totalDuration: Long,
)

@Dao
interface TimerRecordDao {
    @Insert
    suspend fun insert(record: TimerRecordEntity): Long

    @Insert
    suspend fun insertAll(records: List<TimerRecordEntity>): List<Long>

    @Query("SELECT * FROM records WHERE date BETWEEN :startDate AND :endDate ORDER BY date ASC, startTime ASC")
    fun observeRecordsByRange(startDate: String, endDate: String): Flow<List<TimerRecordEntity>>

    @Query("SELECT * FROM records WHERE date BETWEEN :startDate AND :endDate ORDER BY date ASC, startTime ASC")
    suspend fun getRecordsByRange(startDate: String, endDate: String): List<TimerRecordEntity>

    @Query("SELECT * FROM records WHERE date = :date ORDER BY startTime ASC")
    suspend fun getRecordsByDate(date: String): List<TimerRecordEntity>

    @Query("SELECT * FROM records ORDER BY date ASC, startTime ASC")
    suspend fun getAllRecords(): List<TimerRecordEntity>

    @Query("SELECT categoryId, SUM(duration) AS totalDuration FROM records GROUP BY categoryId")
    suspend fun getTotalDurationByCategory(): List<CategoryDuration>

    @Delete
    suspend fun delete(record: TimerRecordEntity)

    @Query("DELETE FROM records WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM records WHERE categoryId = :categoryId")
    suspend fun deleteByCategoryId(categoryId: Long)

    @Query("DELETE FROM records")
    suspend fun clear()
}
