package com.codex.pomodoro.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories WHERE archived = 0 ORDER BY sortOrder ASC, createdAt ASC, id ASC")
    fun observeActiveCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, createdAt ASC, id ASC")
    fun observeAllCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE archived = 0 ORDER BY sortOrder ASC, createdAt ASC, id ASC")
    suspend fun getActiveCategories(): List<CategoryEntity>

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, createdAt ASC, id ASC")
    suspend fun getAllCategories(): List<CategoryEntity>

    @Query(
        """
        SELECT * FROM categories
        WHERE archived = 0
        AND (
            (:parentId IS NULL AND parentId IS NULL)
            OR parentId = :parentId
        )
        ORDER BY sortOrder ASC, createdAt ASC, id ASC
        """,
    )
    suspend fun getActiveCategoriesByParent(parentId: Long?): List<CategoryEntity>

    @Query(
        """
        SELECT MAX(sortOrder) FROM categories
        WHERE (:parentId IS NULL AND parentId IS NULL)
        OR parentId = :parentId
        """,
    )
    suspend fun getMaxSortOrder(parentId: Long?): Long?

    @Query("SELECT * FROM categories WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): CategoryEntity?

    @Insert
    suspend fun insert(category: CategoryEntity): Long

    @Insert
    suspend fun insertAll(categories: List<CategoryEntity>): List<Long>

    @Update
    suspend fun update(category: CategoryEntity)

    @Update
    suspend fun updateAll(categories: List<CategoryEntity>)

    @Delete
    suspend fun delete(category: CategoryEntity)

    @Query("UPDATE categories SET archived = :archived WHERE id = :id")
    suspend fun setArchived(id: Long, archived: Boolean)

    @Query("DELETE FROM categories")
    suspend fun clear()
}
