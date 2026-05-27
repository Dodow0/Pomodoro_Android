package com.codex.pomodoro.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.codex.pomodoro.AppContainer
import com.codex.pomodoro.data.PomodoroRepository
import com.codex.pomodoro.data.db.CategoryEntity
import com.codex.pomodoro.data.db.TimerRecordEntity
import com.codex.pomodoro.domain.DateHelpers
import com.codex.pomodoro.domain.DateRange
import com.codex.pomodoro.domain.StatsRangeMode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private data class StatsFilter(
    val mode: StatsRangeMode,
    val offset: Int,
    val customStart: String,
    val customEnd: String,
    val range: DateRange,
)

data class StatsUiState(
    val mode: StatsRangeMode = StatsRangeMode.Day,
    val offset: Int = 0,
    val range: DateRange = DateHelpers.getDateRange(StatsRangeMode.Day),
    val records: List<TimerRecordEntity> = emptyList(),
    val categories: Map<Long, CategoryEntity> = emptyMap(),
    val categoryTotals: Map<Long, Int> = emptyMap(),
    val dateTotals: Map<String, Int> = emptyMap(),
    val totalDuration: Int = 0,
    val customStart: String = "",
    val customEnd: String = "",
)

@OptIn(ExperimentalCoroutinesApi::class)
class StatsViewModel(
    private val repository: PomodoroRepository,
) : ViewModel() {
    private val mode = MutableStateFlow(StatsRangeMode.Day)
    private val offset = MutableStateFlow(0)
    private val customStart = MutableStateFlow("")
    private val customEnd = MutableStateFlow("")

    private val filter = combine(mode, offset, customStart, customEnd) {
            selectedMode,
            selectedOffset,
            selectedCustomStart,
            selectedCustomEnd,
        ->
        val selectedRange = if (selectedMode == StatsRangeMode.Custom) {
            DateHelpers.customDateRange(selectedCustomStart, selectedCustomEnd)
        } else {
            DateHelpers.getDateRange(selectedMode, selectedOffset)
        }
        StatsFilter(
            mode = selectedMode,
            offset = selectedOffset,
            customStart = selectedCustomStart,
            customEnd = selectedCustomEnd,
            range = selectedRange,
        )
    }

    private val records = filter.flatMapLatest {
        if (it.range.start.isBlank() || it.range.end.isBlank()) {
            flowOf(emptyList())
        } else {
            repository.observeRecordsByRange(it.range.start, it.range.end)
        }
    }

    val uiState: StateFlow<StatsUiState> = combine(
        filter,
        records,
        repository.allCategories,
    ) { selectedFilter, selectedRecords, categories ->
        val categoriesById = categories.associateBy { it.id }
        val categoryTotals = selectedRecords
            .groupBy { it.categoryId }
            .mapValues { entry -> entry.value.sumOf { it.duration } }
        val dateTotals = selectedRecords
            .groupBy { it.date }
            .mapValues { entry -> entry.value.sumOf { it.duration } }
        StatsUiState(
            mode = selectedFilter.mode,
            offset = selectedFilter.offset,
            range = selectedFilter.range,
            records = selectedRecords,
            categories = categoriesById,
            categoryTotals = categoryTotals,
            dateTotals = dateTotals,
            totalDuration = selectedRecords.sumOf { it.duration },
            customStart = selectedFilter.customStart,
            customEnd = selectedFilter.customEnd,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState())

    fun setMode(mode: StatsRangeMode) {
        this.mode.value = mode
        this.offset.value = 0
    }

    fun previous() {
        offset.value -= 1
    }

    fun next() {
        if (mode.value != StatsRangeMode.Custom && offset.value >= 0) return
        offset.value += 1
    }

    fun setCustomRange(start: String, end: String) {
        customStart.value = start
        customEnd.value = end
    }

    fun deleteRecord(id: Long) {
        viewModelScope.launch {
            repository.deleteRecord(id)
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return StatsViewModel(container.repository) as T
                }
            }
    }
}
