package com.codex.pomodoro.data

import androidx.room.withTransaction
import com.codex.pomodoro.data.db.CategoryEntity
import com.codex.pomodoro.data.db.PomodoroDatabase
import com.codex.pomodoro.data.db.TimerRecordEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class PomodoroRepository(
    private val database: PomodoroDatabase,
    private val onMutated: suspend () -> Unit,
) {
    private val categoryDao = database.categoryDao()
    private val recordDao = database.timerRecordDao()

    val activeCategories: Flow<List<CategoryEntity>> = categoryDao.observeActiveCategories()
    val allCategories: Flow<List<CategoryEntity>> = categoryDao.observeAllCategories()

    suspend fun ensureDefaultCategories() = withContext(Dispatchers.IO) {
        if (categoryDao.getAllCategories().isNotEmpty()) return@withContext

        defaultCategories.forEach { category ->
            categoryDao.insert(category)
        }
        onMutated()
    }

    suspend fun getActiveCategories(): List<CategoryEntity> = withContext(Dispatchers.IO) {
        categoryDao.getActiveCategories()
    }

    suspend fun getAllCategories(): List<CategoryEntity> = withContext(Dispatchers.IO) {
        categoryDao.getAllCategories()
    }

    suspend fun findCategoryById(id: Long): CategoryEntity? = withContext(Dispatchers.IO) {
        categoryDao.findById(id)
    }

    suspend fun addCategory(
        name: String,
        color: String,
        parentId: Long? = null,
    ): Long = withContext(Dispatchers.IO) {
        val id = categoryDao.insert(
            CategoryEntity(
                name = name.trim(),
                color = color,
                parentId = parentId,
            ),
        )
        onMutated()
        id
    }

    suspend fun updateCategory(
        id: Long,
        name: String,
        color: String,
        parentId: Long?,
    ) = withContext(Dispatchers.IO) {
        val existing = categoryDao.findById(id) ?: return@withContext
        categoryDao.update(
            existing.copy(
                name = name.trim(),
                color = color,
                parentId = parentId,
            ),
        )
        onMutated()
    }

    suspend fun deleteCategory(id: Long) = withContext(Dispatchers.IO) {
        val existing = categoryDao.findById(id) ?: return@withContext
        database.withTransaction {
            recordDao.deleteByCategoryId(id)
            categoryDao.delete(existing)
        }
        onMutated()
    }

    suspend fun archiveCategory(id: Long, archived: Boolean = true) = withContext(Dispatchers.IO) {
        categoryDao.setArchived(id, archived)
        onMutated()
    }

    suspend fun addRecord(record: TimerRecordEntity): Long = withContext(Dispatchers.IO) {
        val id = recordDao.insert(record)
        onMutated()
        id
    }

    suspend fun addRecords(records: List<TimerRecordEntity>) = withContext(Dispatchers.IO) {
        if (records.isEmpty()) return@withContext
        recordDao.insertAll(records)
        onMutated()
    }

    suspend fun deleteRecord(id: Long) = withContext(Dispatchers.IO) {
        recordDao.deleteById(id)
        onMutated()
    }

    fun observeRecordsByRange(startDate: String, endDate: String): Flow<List<TimerRecordEntity>> =
        recordDao.observeRecordsByRange(startDate, endDate)

    suspend fun getRecordsByRange(startDate: String, endDate: String): List<TimerRecordEntity> =
        withContext(Dispatchers.IO) {
            recordDao.getRecordsByRange(startDate, endDate)
        }

    suspend fun getAllRecords(): List<TimerRecordEntity> = withContext(Dispatchers.IO) {
        recordDao.getAllRecords()
    }

    suspend fun getTotalDurationByCategory(): Map<Long, Int> = withContext(Dispatchers.IO) {
        recordDao.getTotalDurationByCategory().associate { it.categoryId to it.totalDuration.toInt() }
    }

    suspend fun replaceAll(
        categories: List<CategoryEntity>,
        records: List<TimerRecordEntity>,
        markAsMutated: Boolean,
    ) = withContext(Dispatchers.IO) {
        database.withTransaction {
            recordDao.clear()
            categoryDao.clear()
            categoryDao.insertAll(categories)
            recordDao.insertAll(records)
        }
        if (markAsMutated) onMutated()
    }

    companion object {
        private val defaultCategories = listOf(
            CategoryEntity(name = "工作", color = "#e05c4b"),
            CategoryEntity(name = "学习", color = "#4b8fe0"),
            CategoryEntity(name = "运动", color = "#4be075"),
            CategoryEntity(name = "娱乐", color = "#e0c44b"),
            CategoryEntity(name = "阅读", color = "#b44be0"),
        )
    }
}
