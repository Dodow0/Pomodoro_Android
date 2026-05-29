package com.codex.pomodoro.ui.screens

import android.app.DatePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.codex.pomodoro.AppContainer
import com.codex.pomodoro.R
import com.codex.pomodoro.data.db.TimerRecordEntity
import com.codex.pomodoro.domain.DateHelpers
import com.codex.pomodoro.domain.StatsRangeMode
import com.codex.pomodoro.ui.components.ChartLegend
import com.codex.pomodoro.ui.components.ChartSlice
import com.codex.pomodoro.ui.components.DurationBars
import com.codex.pomodoro.ui.components.HeatmapGrid
import com.codex.pomodoro.ui.components.PieChart
import com.codex.pomodoro.ui.components.PwaButton
import com.codex.pomodoro.ui.components.PwaCard
import com.codex.pomodoro.ui.components.PwaIconButton
import com.codex.pomodoro.ui.components.PwaModal
import com.codex.pomodoro.ui.components.PwaSegmentedControl
import com.codex.pomodoro.ui.components.SegmentOption
import com.codex.pomodoro.ui.components.parseColorOrDefault
import com.codex.pomodoro.ui.theme.PomodoroColors
import com.codex.pomodoro.ui.theme.PomodoroRadius
import com.codex.pomodoro.ui.theme.PomodoroSpacing
import com.codex.pomodoro.ui.viewmodel.StatsUiState
import com.codex.pomodoro.ui.viewmodel.StatsViewModel
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun StatsScreen(
    container: AppContainer,
    modifier: Modifier = Modifier,
) {
    val statsViewModel: StatsViewModel = viewModel(factory = StatsViewModel.factory(container))
    val state by statsViewModel.uiState.collectAsStateWithLifecycle()

    var customStart by rememberSaveable { mutableStateOf(state.customStart) }
    var customEnd by rememberSaveable { mutableStateOf(state.customEnd) }
    var pieView by rememberSaveable { mutableStateOf(PieView.Child) }
    var expandedDates by remember { mutableStateOf(emptySet<String>()) }
    var pendingDelete by remember { mutableStateOf<TimerRecordEntity?>(null) }

    val fallbackColors = listOf(
        Color(0xFFE05C4B),
        Color(0xFF4B8FE0),
        Color(0xFF4BE075),
        Color(0xFFE0C44B),
        Color(0xFFB44BE0),
    )
    val childSlices = state.categoryTotals.entries
        .sortedByDescending { it.value }
        .mapIndexed { index, entry ->
            val category = state.categories[entry.key]
            ChartSlice(
                label = category?.name ?: "已删除分类",
                seconds = entry.value,
                color = parseColorOrDefault(category?.color.orEmpty(), fallbackColors[index % fallbackColors.size]),
            )
        }
    val parentSlices = remember(state.categoryTotals, state.categories) {
        buildMap<Long, Int> {
            state.categoryTotals.forEach { (categoryId, seconds) ->
                val category = state.categories[categoryId]
                val parentId = category?.parentId ?: categoryId
                put(parentId, (get(parentId) ?: 0) + seconds)
            }
        }.entries
            .sortedByDescending { it.value }
            .mapIndexed { index, entry ->
                val category = state.categories[entry.key]
                ChartSlice(
                    label = category?.name ?: "已删除分类",
                    seconds = entry.value,
                    color = parseColorOrDefault(category?.color.orEmpty(), fallbackColors[index % fallbackColors.size]),
                )
            }
    }
    val dateSlices = state.dateTotals.entries
        .sortedBy { it.key }
        .map { ChartSlice(label = it.key.takeLast(5), seconds = it.value, color = MaterialTheme.colorScheme.primary) }

    pendingDelete?.let { record ->
        PwaConfirmDialog(
            title = "删除这条记录？",
            subtitle = "${state.categories[record.categoryId]?.name ?: "已删除分类"} · ${DateHelpers.formatDuration(record.duration)}",
            confirmText = "删除",
            danger = true,
            onDismiss = { pendingDelete = null },
            onConfirm = {
                statsViewModel.deleteRecord(record.id)
                pendingDelete = null
            },
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        StatsHeader(
            state = state,
            customStart = customStart,
            customEnd = customEnd,
            onModeChange = { statsViewModel.setMode(it) },
            onCustomStartChange = {
                customStart = it
                statsViewModel.setCustomRange(customStart, customEnd)
            },
            onCustomEndChange = {
                customEnd = it
                statsViewModel.setCustomRange(customStart, customEnd)
            },
            onPrevious = statsViewModel::previous,
            onNext = statsViewModel::next,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(PomodoroSpacing.ScreenHorizontal),
            verticalArrangement = Arrangement.spacedBy(PomodoroSpacing.SectionGap),
        ) {
            if (state.records.isEmpty()) {
                EmptyStats()
            } else {
                SummaryCard(totalDuration = state.totalDuration)

                ChartCard(
                    title = "分类占比",
                    trailing = {
                        PwaSegmentedControl(
                            options = listOf(
                                SegmentOption(PieView.Parent, "大类"),
                                SegmentOption(PieView.Child, "小类"),
                            ),
                            selectedValue = pieView,
                            onSelected = { pieView = it },
                            modifier = Modifier.width(112.dp),
                        )
                    },
                ) {
                    val slices = if (pieView == PieView.Parent) parentSlices else childSlices
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PieChart(slices = slices)
                        ChartLegend(slices = slices.take(5), modifier = Modifier.weight(1f))
                    }
                }

                if (state.mode != StatsRangeMode.Day) {
                    ChartCard(title = "每日时长趋势（分钟）") {
                        DurationBars(
                            slices = dateSlices,
                            labelStrideOverride = if (state.mode == StatsRangeMode.Month) 7 else null,
                        )
                    }
                }

                if (state.mode == StatsRangeMode.Month) {
                    val heatmapMonth = remember(state.range.start) {
                        runCatching { YearMonth.from(LocalDate.parse(state.range.start)) }
                            .getOrDefault(YearMonth.now())
                    }
                    ChartCard(title = "月度热力图") {
                        HeatmapGrid(
                            dailyTotals = state.dateTotals,
                            month = heatmapMonth,
                        )
                    }
                }

                RecordsCard(
                    state = state,
                    expandedDates = expandedDates,
                    onToggleDate = { date ->
                        expandedDates = if (date in expandedDates) expandedDates - date else expandedDates + date
                    },
                    onDelete = { pendingDelete = it },
                )
            }
        }
    }
}

@Composable
private fun StatsHeader(
    state: StatsUiState,
    customStart: String,
    customEnd: String,
    onModeChange: (StatsRangeMode) -> Unit,
    onCustomStartChange: (String) -> Unit,
    onCustomEndChange: (String) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(
                start = PomodoroSpacing.ScreenHorizontal,
                top = PomodoroSpacing.HeaderTop,
                end = PomodoroSpacing.ScreenHorizontal,
                bottom = PomodoroSpacing.HeaderBottom,
            ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "数据可视化",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text("统计", style = MaterialTheme.typography.headlineMedium)
        }

        StatsModeControl(
            selected = state.mode,
            onModeChange = onModeChange,
            modifier = Modifier.fillMaxWidth(),
        )

        if (state.mode == StatsRangeMode.Custom) {
            PwaCard(
                color = MaterialTheme.colorScheme.surfaceVariant,
                contentPadding = 12.dp,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    DateInput(
                        label = "从",
                        value = customStart,
                        onValueChange = onCustomStartChange,
                        modifier = Modifier.weight(1f),
                    )
                    DateInput(
                        label = "至",
                        value = customEnd,
                        onValueChange = onCustomEndChange,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        } else {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(PomodoroRadius.Md),
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PwaIconButton(R.drawable.ic_lucide_chevron_left, "上一个周期", onPrevious, size = 28.dp)
                    Text(state.range.label, style = MaterialTheme.typography.labelLarge)
                    Box(modifier = Modifier.alpha(if (state.offset < 0) 1f else 0.3f)) {
                        PwaIconButton(
                            R.drawable.ic_lucide_chevron_right,
                            "下一个周期",
                            onClick = { if (state.offset < 0) onNext() },
                            size = 28.dp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatsModeControl(
    selected: StatsRangeMode,
    onModeChange: (StatsRangeMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    PwaSegmentedControl(
        options = listOf(
            SegmentOption(StatsRangeMode.Day, "日"),
            SegmentOption(StatsRangeMode.Week, "周"),
            SegmentOption(StatsRangeMode.Month, "月"),
            SegmentOption(StatsRangeMode.Custom, "自定义"),
        ),
        selectedValue = selected,
        onSelected = onModeChange,
        modifier = modifier,
    )
}

@Composable
private fun DateInput(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val selectedDate = remember(value) {
        runCatching { LocalDate.parse(value) }.getOrDefault(LocalDate.now())
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold,
        )
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    DatePickerDialog(
                        context,
                        { _, year, month, dayOfMonth ->
                            onValueChange(
                                LocalDate.of(year, month + 1, dayOfMonth)
                                    .format(DateTimeFormatter.ISO_LOCAL_DATE),
                            )
                        },
                        selectedDate.year,
                        selectedDate.monthValue - 1,
                        selectedDate.dayOfMonth,
                    ).show()
                },
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(PomodoroRadius.Md),
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
        ) {
            Text(
                text = value.ifBlank { "选择日期" },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                style = MaterialTheme.typography.labelLarge,
                color = if (value.isBlank()) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
        }
    }
}

@Composable
private fun SummaryCard(totalDuration: Int) {
    PwaCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("查询期内总计", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(DateHelpers.formatDuration(totalDuration), style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun EmptyStats() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 80.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("暂无记录", style = MaterialTheme.typography.titleMedium)
        Text("去计时页面开始计时或调整查询日期", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ChartCard(
    title: String,
    trailing: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    PwaCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
            trailing()
        }
        content()
    }
}

@Composable
private fun RecordsCard(
    state: StatsUiState,
    expandedDates: Set<String>,
    onToggleDate: (String) -> Unit,
    onDelete: (TimerRecordEntity) -> Unit,
) {
    val grouped = state.records
        .groupBy { it.date }
        .toSortedMap(compareByDescending { it })

    ChartCard(title = "计时记录") {
        grouped.forEach { (date, records) ->
            val total = records.sumOf { it.duration }
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleDate(date) }
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(if (date in expandedDates) "▾" else "▸", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(formatDateLabel(date), style = MaterialTheme.typography.labelLarge)
                    }
                    Text(DateHelpers.formatDuration(total), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (date in expandedDates) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                        records.sortedByDescending { it.startTime }.forEach { record ->
                            RecordRow(
                                record = record,
                                categoryName = state.categories[record.categoryId]?.name ?: "已删除分类",
                                categoryColor = parseColorOrDefault(
                                    state.categories[record.categoryId]?.color.orEmpty(),
                                    MaterialTheme.colorScheme.outline,
                                ),
                                onDelete = { onDelete(record) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordRow(
    record: TimerRecordEntity,
    categoryName: String,
    categoryColor: Color,
    onDelete: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(categoryColor, CircleShape),
                )
                Column {
                    Text(categoryName, style = MaterialTheme.typography.labelLarge)
                    Text(
                        DateHelpers.formatTimeRange(record.startTime, record.duration),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(DateHelpers.formatDuration(record.duration), style = MaterialTheme.typography.labelLarge)
            PwaIconButton(R.drawable.ic_lucide_trash_2, "删除记录", onDelete, size = 30.dp)
        }
    }
}

@Composable
private fun PwaConfirmDialog(
    title: String,
    subtitle: String,
    confirmText: String,
    danger: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    PwaModal(onDismiss = onDismiss, width = 280.dp, verticalSpacing = 8.dp) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(
            subtitle,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PwaButton("取消", onClick = onDismiss, modifier = Modifier.weight(1f), primary = false, height = 46.dp)
            PwaButton(
                confirmText,
                onClick = onConfirm,
                modifier = Modifier.weight(1f),
                height = 46.dp,
                containerColor = if (danger) PomodoroColors.Danger else null,
                contentColor = if (danger) Color.White else null,
            )
        }
    }
}

private fun formatDateLabel(date: String): String {
    val parsed = runCatching { LocalDate.parse(date) }.getOrNull() ?: return date
    val today = LocalDate.now()
    if (parsed == today) return "今天"
    if (parsed == today.minusDays(1)) return "昨天"
    return parsed.format(DateTimeFormatter.ofPattern("M月d日 E", Locale.CHINA))
}

private enum class PieView {
    Parent,
    Child,
}
