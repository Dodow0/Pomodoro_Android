package com.codex.pomodoro.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.codex.pomodoro.AppContainer
import com.codex.pomodoro.data.PomodoroRepository
import com.codex.pomodoro.data.db.CategoryEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CategoryViewModel(
    private val repository: PomodoroRepository,
) : ViewModel() {
    val activeCategories: StateFlow<List<CategoryEntity>> = repository.activeCategories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allCategories: StateFlow<List<CategoryEntity>> = repository.allCategories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _durationByCategory = MutableStateFlow<Map<Long, Int>>(emptyMap())
    val durationByCategory: StateFlow<Map<Long, Int>> = _durationByCategory

    init {
        viewModelScope.launch {
            loadDurations()
        }
    }

    fun addCategory(
        name: String,
        color: String,
        parentId: Long?,
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.addCategory(name = name, color = color, parentId = parentId)
            loadDurations()
        }
    }

    fun updateCategory(
        id: Long,
        name: String,
        color: String,
        parentId: Long?,
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.updateCategory(id = id, name = name, color = color, parentId = parentId)
            loadDurations()
        }
    }

    fun archiveCategory(id: Long) {
        viewModelScope.launch {
            repository.archiveCategory(id, archived = true)
            loadDurations()
        }
    }

    fun unarchiveCategory(id: Long) {
        viewModelScope.launch {
            repository.archiveCategory(id, archived = false)
            loadDurations()
        }
    }

    fun deleteCategory(id: Long) {
        viewModelScope.launch {
            repository.deleteCategory(id)
            loadDurations()
        }
    }

    fun moveCategory(
        id: Long,
        direction: Int,
    ) {
        viewModelScope.launch {
            repository.moveCategory(id, direction)
        }
    }

    fun setCategoryOrder(
        parentId: Long?,
        orderedIds: List<Long>,
    ) {
        viewModelScope.launch {
            repository.setCategoryOrder(parentId, orderedIds)
        }
    }

    private suspend fun loadDurations() {
        _durationByCategory.value = repository.getTotalDurationByCategory()
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return CategoryViewModel(container.repository) as T
                }
            }
    }
}
