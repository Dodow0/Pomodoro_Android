package com.codex.pomodoro.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codex.pomodoro.ui.theme.PomodoroColors
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

data class ChartSlice(
    val label: String,
    val seconds: Int,
    val color: Color,
)

@Composable
fun PieChart(
    slices: List<ChartSlice>,
    modifier: Modifier = Modifier,
) {
    val total = slices.sumOf { it.seconds }.coerceAtLeast(1)
    Canvas(modifier = modifier.size(168.dp)) {
        val strokeWidth = 34.dp.toPx()
        val diameter = size.minDimension - strokeWidth
        var startAngle = -90f
        slices.forEach { slice ->
            val sweep = slice.seconds.toFloat() / total.toFloat() * 360f
            drawArc(
                color = slice.color,
                startAngle = startAngle,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(strokeWidth / 2, strokeWidth / 2),
                size = Size(diameter, diameter),
                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
            )
            startAngle += sweep
        }
    }
}

@Composable
fun DurationBars(
    slices: List<ChartSlice>,
    labelStrideOverride: Int? = null,
    modifier: Modifier = Modifier,
) {
    val axisColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    val barColor = PomodoroColors.LightAccent
    val maxMinutes = max(1, ceil((slices.maxOfOrNull { it.seconds } ?: 1) / 60f).toInt())

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(200.dp),
    ) {
        val top = 10.dp.toPx()
        val right = 10.dp.toPx()
        val bottom = 30.dp.toPx()
        val left = 48.dp.toPx()
        val chartWidth = size.width - left - right
        val chartHeight = size.height - top - bottom
        if (chartWidth <= 0f || chartHeight <= 0f || slices.isEmpty()) return@Canvas

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = axisColor.toArgb()
            textSize = 11.sp.toPx()
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val yPaint = Paint(labelPaint).apply {
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val xPaint = Paint(labelPaint).apply {
            textAlign = Paint.Align.CENTER
        }

        repeat(5) { index ->
            val fraction = index / 4f
            val y = top + chartHeight * fraction
            drawLine(
                color = gridColor,
                start = Offset(left, y),
                end = Offset(left + chartWidth, y),
                strokeWidth = 1.dp.toPx(),
            )
            val value = ((1f - fraction) * maxMinutes).toInt()
            drawIntoCanvas {
                it.nativeCanvas.drawText(
                    value.toString(),
                    left - 8.dp.toPx(),
                    y + labelPaint.textSize / 3,
                    yPaint,
                )
            }
        }

        val step = chartWidth / slices.size
        val barWidth = min(36.dp.toPx(), step * 0.56f)
        val labelStride = labelStrideOverride ?: max(1, ceil(slices.size / 7f).toInt())
        slices.forEachIndexed { index, slice ->
            val minutes = slice.seconds / 60f
            val barHeight = chartHeight * (minutes / maxMinutes).coerceIn(0f, 1f)
            val centerX = left + step * index + step / 2
            drawRoundRect(
                color = barColor,
                topLeft = Offset(centerX - barWidth / 2, top + chartHeight - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
            )
            if (index % labelStride == 0 || index == slices.lastIndex) {
                drawIntoCanvas {
                    it.nativeCanvas.drawText(
                        slice.label,
                        centerX,
                        size.height - 8.dp.toPx(),
                        xPaint,
                    )
                }
            }
        }
    }
}

@Composable
fun HeatmapGrid(
    dailyTotals: Map<String, Int>,
    month: YearMonth,
    modifier: Modifier = Modifier,
) {
    val valuesForMonth = remember(dailyTotals, month) {
        dailyTotals.filterKeys { key ->
            runCatching { YearMonth.from(LocalDate.parse(key)) == month }.getOrDefault(false)
        }
    }
    val maxValue = max(1, valuesForMonth.values.maxOrNull() ?: 1)
    val rows = ceil(month.lengthOfMonth() / 7f).toInt()

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val heatmapWidthModifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 280.dp)
            .align(Alignment.CenterHorizontally)

        Row(modifier = heatmapWidthModifier) {
            listOf("一", "二", "三", "四", "五", "六", "日").forEach { day ->
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        day,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF9CA3AF),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        Canvas(
            modifier = heatmapWidthModifier.height((rows * 40 - 4).dp),
        ) {
            val gap = 4.dp.toPx()
            val cellSize = min(36.dp.toPx(), (size.width - gap * 6) / 7)
            val totalWidth = cellSize * 7 + gap * 6
            val startX = (size.width - totalWidth) / 2
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textAlign = Paint.Align.CENTER
                textSize = 11.sp.toPx()
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }

            for (day in 1..month.lengthOfMonth()) {
                val date = month.atDay(day).toString()
                val value = valuesForMonth[date] ?: 0
                val intensity = value.toFloat() / maxValue.toFloat()
                val col = (day - 1) % 7
                val row = (day - 1) / 7
                val x = startX + col * (cellSize + gap)
                val y = row * (cellSize + gap)

                drawRoundRect(
                    color = heatmapColor(intensity),
                    topLeft = Offset(x, y),
                    size = Size(cellSize, cellSize),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                )
                textPaint.color = if (intensity > 0.5f) Color.White.toArgb() else Color(0xFF9CA3AF).toArgb()
                drawIntoCanvas {
                    it.nativeCanvas.drawText(
                        day.toString(),
                        x + cellSize / 2,
                        y + cellSize / 2 + textPaint.textSize / 3,
                        textPaint,
                    )
                }
            }
        }

        HeatmapLegend(modifier = heatmapWidthModifier)
    }
}

@Composable
private fun ColumnScope.HeatmapLegend(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("少", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9CA3AF))
        Spacer(Modifier.width(6.dp))
        repeat(5) { index ->
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .background(heatmapColor((index + 1) / 5f), RoundedCornerShape(3.dp)),
            )
            if (index < 4) Spacer(Modifier.width(3.dp))
        }
        Spacer(Modifier.width(6.dp))
        Text("多", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9CA3AF))
    }
}

@Composable
fun ChartLegend(
    slices: List<ChartSlice>,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        slices.forEach { slice ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(slice.color),
                )
                Spacer(Modifier.width(8.dp))
                Text(slice.label, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

fun parseColorOrDefault(raw: String, fallback: Color): Color =
    runCatching { Color(android.graphics.Color.parseColor(raw)) }.getOrDefault(fallback)

private fun heatmapColor(intensity: Float): Color {
    if (intensity <= 0f) return Color(0xFFF3F4F6)
    return Color(
        red = lerpColor(219f / 255f, 59f / 255f, intensity),
        green = lerpColor(234f / 255f, 130f / 255f, intensity),
        blue = lerpColor(254f / 255f, 246f / 255f, intensity),
        alpha = 1f,
    )
}

private fun lerpColor(start: Float, end: Float, fraction: Float): Float =
    start + (end - start) * fraction.coerceIn(0f, 1f)
