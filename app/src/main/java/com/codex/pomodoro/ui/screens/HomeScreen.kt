package com.codex.pomodoro.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items as lazyColumnItems
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.codex.pomodoro.AppContainer
import com.codex.pomodoro.R
import com.codex.pomodoro.data.db.CategoryEntity
import com.codex.pomodoro.domain.TimerMode
import com.codex.pomodoro.ui.components.CategoryBadge
import com.codex.pomodoro.ui.components.PwaButton
import com.codex.pomodoro.ui.components.PwaPageHeader
import com.codex.pomodoro.ui.components.PwaSegmentedControl
import com.codex.pomodoro.ui.components.SegmentOption
import com.codex.pomodoro.ui.components.parseColorOrDefault
import com.codex.pomodoro.ui.theme.PomodoroColors
import com.codex.pomodoro.ui.theme.PomodoroMotion
import com.codex.pomodoro.ui.theme.PomodoroRadius
import com.codex.pomodoro.ui.theme.PomodoroSpacing
import com.codex.pomodoro.ui.theme.OutfitFontFamily
import com.codex.pomodoro.ui.theme.TabularNums
import com.codex.pomodoro.ui.viewmodel.CategoryViewModel
import com.codex.pomodoro.ui.viewmodel.TimerViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private const val MinCircularMinutes = 1
private const val MaxCircularMinutes = 180
private const val MaxManualMinutes = 999

@Composable
fun HomeScreen(
    container: AppContainer,
    onRequestTimerNotificationPermission: (() -> Unit) -> Unit,
    darkTheme: Boolean,
    isInPictureInPicture: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val categoryViewModel: CategoryViewModel = viewModel(
        factory = CategoryViewModel.factory(container),
    )
    val timerViewModel: TimerViewModel = viewModel(
        factory = TimerViewModel.factory(container),
    )
    val categories by categoryViewModel.activeCategories.collectAsStateWithLifecycle()
    val timerState by timerViewModel.uiState.collectAsStateWithLifecycle()

    var selectedCategoryId by rememberSaveable { mutableLongStateOf(0L) }
    var targetMinutesText by rememberSaveable {
        mutableStateOf((timerState.session.targetDuration / 60).toString())
    }
    var durationKeypadOpen by rememberSaveable { mutableStateOf(false) }
    var categoryPickerOpen by rememberSaveable { mutableStateOf(false) }

    val lockedCategoryId = timerState.session.selectedCategoryId ?: 0L
    val effectiveCategoryId = if (lockedCategoryId > 0) lockedCategoryId else selectedCategoryId
    val selectedCategory = categories.firstOrNull { it.id == effectiveCategoryId }
    val isTiming = !timerState.session.isFinished &&
        (timerState.session.isRunning || timerState.elapsedSeconds > 0)
    val appBackground by animateColorAsState(
        targetValue = if (isTiming) {
            if (darkTheme) PomodoroColors.FocusDarkBackground else PomodoroColors.FocusLightBackground
        } else {
            MaterialTheme.colorScheme.surface
        },
        animationSpec = tween(PomodoroMotion.Focus),
        label = "homeBackground",
    )
    val todayLabel = remember {
        LocalDate.now().format(DateTimeFormatter.ofPattern("M月d日 EEEE", Locale.CHINA))
    }

    if (isInPictureInPicture) {
        TimerPictureInPictureContent(
            displayTime = timerState.displayTime,
            mode = timerState.session.mode,
            progress = timerState.progress,
            selectedCategory = selectedCategory,
            isDark = darkTheme,
            modifier = modifier,
        )
        return
    }

    LaunchedEffect(timerState.session.targetDuration) {
        val minutes = (timerState.session.targetDuration / 60).coerceAtLeast(1)
        if (targetMinutesText.toIntOrNull() != minutes) {
            targetMinutesText = minutes.toString()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(appBackground),
    ) {
        if (isTiming) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(appBackground),
                contentAlignment = Alignment.Center,
            ) {
                TimerSection(
                    timerViewModel = timerViewModel,
                    mode = timerState.session.mode,
                    displayTime = timerState.displayTime,
                    progress = timerState.progress,
                    selectedCategory = selectedCategory,
                    isTiming = true,
                    isDark = darkTheme,
                    isRunning = timerState.session.isRunning,
                    isIdle = false,
                    categories = categories,
                    selectedCategoryId = effectiveCategoryId,
                    targetMinutesText = targetMinutesText,
                    focusRingSize = minOf(maxWidth * 0.76f, 300.dp),
                    onCategoryPickerClick = {},
                    onTargetMinutesChange = {},
                    onTimeClick = {},
                    onPresetMinutes = {},
                    onStart = {},
                    onPauseResume = {
                        if (timerState.session.isRunning) {
                            timerViewModel.pause()
                        } else {
                            onRequestTimerNotificationPermission {
                                timerViewModel.resume()
                            }
                        }
                    },
                    onStop = timerViewModel::stop,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
            ) {
                PwaPageHeader(eyebrow = todayLabel, title = "专注计时")

                TimerSection(
                    timerViewModel = timerViewModel,
                    mode = timerState.session.mode,
                    displayTime = timerState.displayTime,
                    progress = timerState.progress,
                    selectedCategory = selectedCategory,
                    isTiming = false,
                    isDark = darkTheme,
                    isRunning = timerState.session.isRunning,
                    isIdle = !timerState.session.isFinished &&
                        !timerState.session.isRunning &&
                        timerState.elapsedSeconds == 0,
                    categories = categories,
                    selectedCategoryId = selectedCategoryId,
                    targetMinutesText = targetMinutesText,
                    focusRingSize = 300.dp,
                    onCategoryPickerClick = { categoryPickerOpen = true },
                    onTargetMinutesChange = { minutes ->
                        targetMinutesText = minutes.toString()
                        timerViewModel.setTargetDuration(minutes * 60)
                    },
                    onTimeClick = { durationKeypadOpen = true },
                    onPresetMinutes = { minutes ->
                        targetMinutesText = minutes.toString()
                        timerViewModel.setTargetDuration(minutes * 60)
                    },
                    onStart = {
                        selectedCategory?.let { category ->
                            onRequestTimerNotificationPermission {
                                timerViewModel.start(category)
                            }
                        }
                    },
                    onPauseResume = {
                        if (timerState.session.isRunning) {
                            timerViewModel.pause()
                        } else {
                            onRequestTimerNotificationPermission {
                                timerViewModel.resume()
                            }
                        }
                    },
                    onStop = timerViewModel::stop,
                )

            }
        }

        if (categoryPickerOpen && !isTiming) {
            CategoryPickerBottomSheet(
                categories = categories,
                selectedCategoryId = selectedCategoryId,
                onDismiss = { categoryPickerOpen = false },
                onSelect = { category ->
                    selectedCategoryId = category.id
                    categoryPickerOpen = false
                },
            )
        }

        if (durationKeypadOpen && !isTiming) {
            CustomDurationKeypadBottomSheet(
                currentMinutes = targetMinutesText.toIntOrNull()
                    ?.coerceIn(MinCircularMinutes, MaxManualMinutes)
                    ?: (timerState.session.targetDuration / 60).coerceIn(MinCircularMinutes, MaxManualMinutes),
                onDismiss = { durationKeypadOpen = false },
                onConfirm = { minutes ->
                    targetMinutesText = minutes.toString()
                    timerViewModel.setTargetDuration(minutes * 60)
                    durationKeypadOpen = false
                },
            )
        }

        if (timerState.session.isFinished) {
            FinishOverlay(
                minutes = timerState.session.targetDuration / 60,
                onDismiss = timerViewModel::dismissFinished,
            )
        }
    }
}

@Composable
private fun TimerPictureInPictureContent(
    displayTime: String,
    mode: TimerMode,
    progress: Float,
    selectedCategory: CategoryEntity?,
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    val background = if (isDark) PomodoroColors.FocusDarkBackground else PomodoroColors.FocusLightBackground
    val foreground = if (isDark) PomodoroColors.FocusDarkForeground else PomodoroColors.FocusLightForeground
    val trackColor = foreground.copy(alpha = 0.14f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(background)
            .padding(10.dp),
        contentAlignment = Alignment.Center,
    ) {
        val minSide = minOf(maxWidth, maxHeight)
        val ringInset = if (minSide < 170.dp) 8.dp else 14.dp
        val ringSize = if (minSide > ringInset + ringInset) {
            minSide - ringInset - ringInset
        } else {
            minSide
        }
        val strokeWidth = if (minSide < 180.dp) 2.dp else 3.dp
        val timeSize = when {
            minSide < 150.dp -> 24.sp
            minSide < 210.dp -> 32.sp
            else -> 42.sp
        }
        val countUpTimeSize = when {
            minSide < 150.dp -> 32.sp
            minSide < 210.dp -> 44.sp
            else -> 58.sp
        }
        val categoryTextSize = if (minSide < 170.dp) 10.sp else 12.sp

        if (mode == TimerMode.CountUp) {
            Text(
                text = displayTime,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                fontSize = countUpTimeSize,
                fontWeight = FontWeight.Medium,
                fontFamily = OutfitFontFamily,
                maxLines = 1,
                softWrap = false,
                style = TextStyle(
                    letterSpacing = 0.sp,
                    fontFeatureSettings = TabularNums,
                ),
                color = foreground,
                textAlign = TextAlign.Center,
            )
        } else {
            Box(
                modifier = Modifier.size(ringSize),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = strokeWidth.toPx()
                    val diameter = size.minDimension - stroke
                    val topLeft = stroke / 2f
                    drawArc(
                        color = trackColor,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = androidx.compose.ui.geometry.Offset(topLeft, topLeft),
                        size = Size(diameter, diameter),
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                    drawArc(
                        color = foreground,
                        startAngle = -90f,
                        sweepAngle = 360f * (1f - progress.coerceIn(0f, 1f)),
                        useCenter = false,
                        topLeft = androidx.compose.ui.geometry.Offset(topLeft, topLeft),
                        size = Size(diameter, diameter),
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                }
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = displayTime,
                        modifier = Modifier.fillMaxWidth(),
                        fontSize = timeSize,
                        fontWeight = FontWeight.Medium,
                        fontFamily = OutfitFontFamily,
                        maxLines = 1,
                        softWrap = false,
                        style = TextStyle(
                            letterSpacing = 0.sp,
                            fontFeatureSettings = TabularNums,
                        ),
                        color = foreground,
                        textAlign = TextAlign.Center,
                    )
                    selectedCategory?.let { category ->
                        Text(
                            text = category.name,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp),
                            fontSize = categoryTextSize,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = foreground.copy(alpha = 0.72f),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TimerSection(
    timerViewModel: TimerViewModel,
    mode: TimerMode,
    displayTime: String,
    progress: Float,
    selectedCategory: CategoryEntity?,
    isTiming: Boolean,
    isDark: Boolean,
    isRunning: Boolean,
    isIdle: Boolean,
    categories: List<CategoryEntity>,
    selectedCategoryId: Long,
    targetMinutesText: String,
    focusRingSize: Dp,
    onCategoryPickerClick: () -> Unit,
    onTargetMinutesChange: (Int) -> Unit,
    onTimeClick: () -> Unit,
    onPresetMinutes: (Int) -> Unit,
    onStart: () -> Unit,
    onPauseResume: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val timerBackground by animateColorAsState(
        targetValue = if (isTiming) {
            if (isDark) PomodoroColors.FocusDarkBackground else PomodoroColors.FocusLightBackground
        } else {
            MaterialTheme.colorScheme.surface
        },
        animationSpec = tween(PomodoroMotion.Focus),
        label = "timerSectionBackground",
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(timerBackground)
            .padding(horizontal = PomodoroSpacing.ScreenHorizontal, vertical = if (isTiming) 56.dp else 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        if (isIdle) {
            SegmentedModeControl(
                mode = mode,
                onModeChange = timerViewModel::setMode,
            )
        }

        TimerRing(
            displayTime = displayTime,
            mode = mode,
            progress = progress,
            selectedCategory = selectedCategory,
            ringSize = if (isTiming) focusRingSize else 210.dp,
            active = isTiming,
            isDark = isDark,
            dragEnabled = isIdle && mode == TimerMode.CountDown,
            targetMinutes = targetMinutesText.toIntOrNull()
                ?: MinCircularMinutes,
            onTargetMinutesChange = onTargetMinutesChange,
            onTimeClick = onTimeClick,
        )

        if (isIdle) {
            CategoryPickerButton(
                selectedCategory = categories.firstOrNull { it.id == selectedCategoryId },
                onClick = onCategoryPickerClick,
            )
        }

        if (isIdle && mode == TimerMode.CountDown) {
            CountdownPresets(
                targetMinutesText = targetMinutesText,
                onPresetMinutes = onPresetMinutes,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (isIdle) {
                PwaButton(
                    text = "开始专注",
                    enabled = selectedCategory != null &&
                        (mode != TimerMode.CountDown || (targetMinutesText.toIntOrNull() ?: 0) > 0),
                    onClick = onStart,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    primary = true,
                )
            } else {
                PwaButton(
                    text = if (isRunning) "暂停" else "继续",
                    onClick = onPauseResume,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    primary = false,
                    containerColor = if (isTiming) {
                        if (isDark) PomodoroColors.FocusDarkForeground.copy(alpha = 0.07f) else Color.Transparent
                    } else {
                        null
                    },
                    contentColor = if (isTiming) {
                        if (isDark) PomodoroColors.FocusDarkForeground.copy(alpha = 0.86f) else PomodoroColors.FocusLightForeground.copy(alpha = 0.76f)
                    } else {
                        null
                    },
                    borderColor = if (isTiming) {
                        if (isDark) PomodoroColors.FocusDarkForeground.copy(alpha = 0.25f) else PomodoroColors.FocusLightForeground.copy(alpha = 0.22f)
                    } else {
                        null
                    },
                )
                PwaButton(
                    text = "保存记录",
                    onClick = onStop,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    primary = true,
                    containerColor = if (isTiming) {
                        if (isDark) PomodoroColors.FocusDarkForeground.copy(alpha = 0.9f) else PomodoroColors.FocusLightForeground
                    } else {
                        null
                    },
                    contentColor = if (isTiming) {
                        if (isDark) PomodoroColors.FocusDarkBackground else Color.White
                    } else {
                        null
                    },
                )
            }
        }
    }
}

@Composable
private fun SegmentedModeControl(
    mode: TimerMode,
    onModeChange: (TimerMode) -> Unit,
) {
    PwaSegmentedControl(
        options = listOf(
            SegmentOption(TimerMode.CountUp, "正向计时"),
            SegmentOption(TimerMode.CountDown, "倒计时"),
        ),
        selectedValue = mode,
        onSelected = onModeChange,
        modifier = Modifier.width(210.dp),
    )
}

@Composable
private fun TimerRing(
    displayTime: String,
    mode: TimerMode,
    progress: Float,
    selectedCategory: CategoryEntity?,
    ringSize: Dp,
    active: Boolean,
    isDark: Boolean,
    dragEnabled: Boolean,
    targetMinutes: Int,
    onTargetMinutesChange: (Int) -> Unit,
    onTimeClick: () -> Unit,
) {
    val animatedSize by animateDpAsState(
        targetValue = ringSize,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow,
        ),
        label = "timerRingSize",
    )
    val timerTextScale = remember(displayTime) { timerTextScale(displayTime) }
    val animatedTimeSize by animateFloatAsState(
        targetValue = (if (active) 82f else 56f) * timerTextScale,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow,
        ),
        label = "timerTimeSize",
    )
    val focusForeground = if (isDark) PomodoroColors.FocusDarkForeground else PomodoroColors.FocusLightForeground
    val ringColor = if (active) focusForeground.copy(alpha = 0.88f) else MaterialTheme.colorScheme.primary
    val trackColor = if (active) focusForeground.copy(alpha = 0.12f) else MaterialTheme.colorScheme.outline
    val thumbFill = MaterialTheme.colorScheme.surface
    val currentOnTargetMinutesChange by rememberUpdatedState(onTargetMinutesChange)
    var circularDragActive by remember { mutableStateOf(false) }
    val circularMinutes = targetMinutes.coerceIn(MinCircularMinutes, MaxCircularMinutes)
    val circularFraction = circularMinutesFraction(circularMinutes)
    val dragModifier = if (dragEnabled) {
        Modifier.pointerInput(Unit) {
            detectDragGestures(
                onDragStart = { offset ->
                    circularDragActive = isOnTimerRing(offset, size.width, size.height)
                    if (circularDragActive) {
                        currentOnTargetMinutesChange(circularMinutesFromOffset(offset, size.width, size.height))
                    }
                },
                onDrag = { change, _ ->
                    if (circularDragActive) {
                        currentOnTargetMinutesChange(circularMinutesFromOffset(change.position, size.width, size.height))
                    }
                },
                onDragEnd = {
                    circularDragActive = false
                },
                onDragCancel = {
                    circularDragActive = false
                },
            )
        }
    } else {
        Modifier
    }

    Box(
        modifier = Modifier
            .size(animatedSize)
            .then(dragModifier),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val canvasSize = this.size
            val strokeWidth = if (active) 1.5.dp.toPx() else 4.dp.toPx()
            val diameter = canvasSize.minDimension - strokeWidth
            val topLeft = (strokeWidth / 2)
            val center = Offset(canvasSize.width / 2f, canvasSize.height / 2f)
            if (mode == TimerMode.CountDown) {
                drawArc(
                    color = trackColor,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = androidx.compose.ui.geometry.Offset(topLeft, topLeft),
                    size = Size(diameter, diameter),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = 360f * if (dragEnabled) {
                        circularFraction
                    } else {
                        1f - progress.coerceIn(0f, 1f)
                    },
                    useCenter = false,
                    topLeft = androidx.compose.ui.geometry.Offset(topLeft, topLeft),
                    size = Size(diameter, diameter),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
                if (dragEnabled) {
                    val angleRadians = (circularFraction * 360f - 90f) * (PI.toFloat() / 180f)
                    val thumbCenter = Offset(
                        x = center.x + cos(angleRadians) * (diameter / 2f),
                        y = center.y + sin(angleRadians) * (diameter / 2f),
                    )
                    drawCircle(
                        color = ringColor,
                        radius = 5.dp.toPx(),
                        center = thumbCenter,
                    )
                    drawCircle(
                        color = thumbFill,
                        radius = 2.2.dp.toPx(),
                        center = thumbCenter,
                    )
                }
            } else {
                drawCircle(
                    color = ringColor,
                    radius = (canvasSize.minDimension - strokeWidth) / 2,
                    style = Stroke(width = strokeWidth),
                )
            }
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = displayTime,
                modifier = Modifier.clickable(enabled = dragEnabled, onClick = onTimeClick),
                fontSize = animatedTimeSize.sp,
                fontWeight = if (active) FontWeight.Medium else FontWeight.SemiBold,
                fontFamily = OutfitFontFamily,
                style = TextStyle(
                    letterSpacing = if (active) 0.sp else (4f * timerTextScale).sp,
                    fontFeatureSettings = TabularNums,
                ),
                color = if (active) focusForeground else MaterialTheme.colorScheme.onSurface,
            )
            CategoryBadge(
                label = selectedCategory?.name,
                color = parseColorOrDefault(selectedCategory?.color.orEmpty(), MaterialTheme.colorScheme.primary),
                quiet = active,
            )
        }
    }
}

private fun circularMinutesFraction(minutes: Int): Float {
    val span = (MaxCircularMinutes - MinCircularMinutes).coerceAtLeast(1)
    return (minutes.coerceIn(MinCircularMinutes, MaxCircularMinutes) - MinCircularMinutes).toFloat() / span
}

private fun circularMinutesFromOffset(position: Offset, width: Int, height: Int): Int {
    val centerX = width / 2f
    val centerY = height / 2f
    val degrees = (Math.toDegrees(atan2(position.y - centerY, position.x - centerX).toDouble()) + 90.0 + 360.0) % 360.0
    val fraction = (degrees / 360.0).toFloat()
    return (MinCircularMinutes + fraction * (MaxCircularMinutes - MinCircularMinutes))
        .roundToInt()
        .coerceIn(MinCircularMinutes, MaxCircularMinutes)
}

private fun isOnTimerRing(position: Offset, width: Int, height: Int): Boolean {
    val centerX = width / 2f
    val centerY = height / 2f
    val radius = minOf(width, height) / 2f
    val distance = sqrt(
        (position.x - centerX) * (position.x - centerX) +
            (position.y - centerY) * (position.y - centerY),
    )
    return distance in (radius * 0.72f)..(radius * 1.12f)
}

private fun timerTextScale(text: String): Float {
    val standardLength = 5
    val length = text.length.coerceAtLeast(1)
    return if (length <= standardLength) 1f else standardLength.toFloat() / length
}

@Composable
private fun CountdownPresets(
    targetMinutesText: String,
    onPresetMinutes: (Int) -> Unit,
) {
    val presetMinutes = listOf(25, 45, 60)
    val selectedMinutes = targetMinutesText.toIntOrNull()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        presetMinutes.forEach { minutes ->
            CountdownPresetButton(
                minutes = minutes,
                selected = selectedMinutes == minutes,
                onClick = { onPresetMinutes(minutes) },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
            )
        }
    }
}

@Composable
private fun CountdownPresetButton(
    minutes: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(
            0.5.dp,
            if (selected) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
            } else {
                Color.Transparent
            },
        ),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                "${minutes}分",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun CategoryPickerButton(
    selectedCategory: CategoryEntity?,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .height(40.dp)
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(PomodoroRadius.Pill),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            selectedCategory?.let { category ->
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(
                            parseColorOrDefault(category.color, MaterialTheme.colorScheme.primary),
                            CircleShape,
                        ),
                )
            }
            Text(
                selectedCategory?.name ?: "选择分类",
                style = MaterialTheme.typography.labelLarge,
                color = if (selectedCategory == null) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
            )
            Icon(
                painter = painterResource(R.drawable.ic_lucide_chevron_right),
                contentDescription = null,
                modifier = Modifier
                    .size(14.dp)
                    .rotate(90f),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryPickerBottomSheet(
    categories: List<CategoryEntity>,
    selectedCategoryId: Long,
    onSelect: (CategoryEntity) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val activeCategories = remember(categories) { categories.filterNot { it.archived } }
    val parents = remember(activeCategories) { activeCategories.filter { it.parentId == null } }
    val activeParentIds = remember(parents) { parents.map { it.id }.toSet() }
    val childrenByParent = remember(activeCategories) {
        activeCategories
            .filter { it.parentId != null && it.parentId in activeParentIds }
            .groupBy { it.parentId }
    }
    var expandedParentIds by rememberSaveable { mutableStateOf(emptyList<Long>()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                "选择分类",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (activeCategories.isEmpty()) {
                Text(
                    "暂无分类",
                    modifier = Modifier.padding(vertical = 12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    parents.forEach { parent ->
                        val children = childrenByParent[parent.id].orEmpty()
                        val expanded = parent.id in expandedParentIds
                        item(key = "parent-${parent.id}") {
                            CategoryPickerRow(
                                category = parent,
                                selected = selectedCategoryId == parent.id,
                                isParent = true,
                                hasChildren = children.isNotEmpty(),
                                expanded = expanded,
                                onClick = {
                                    if (children.isEmpty()) {
                                        onSelect(parent)
                                    } else {
                                        expandedParentIds = if (expanded) {
                                            expandedParentIds - parent.id
                                        } else {
                                            (expandedParentIds + parent.id).distinct()
                                        }
                                    }
                                },
                            )
                        }
                        if (expanded) {
                            lazyColumnItems(
                                items = children,
                                key = { child -> "child-${child.id}" },
                            ) { child ->
                                CategoryPickerRow(
                                    category = child,
                                    selected = selectedCategoryId == child.id,
                                    isParent = false,
                                    onClick = { onSelect(child) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryPickerRow(
    category: CategoryEntity,
    selected: Boolean,
    isParent: Boolean,
    hasChildren: Boolean = false,
    expanded: Boolean = false,
    onClick: () -> Unit,
) {
    val categoryColor = parseColorOrDefault(category.color, MaterialTheme.colorScheme.primary)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        color = if (selected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent,
        shape = RoundedCornerShape(PomodoroRadius.Md),
    ) {
        Row(
            modifier = Modifier.padding(
                start = if (isParent) 12.dp else 44.dp,
                end = 12.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (!isParent) {
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(24.dp)
                        .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.38f)),
                )
            }
            Box(
                modifier = Modifier
                    .size(if (isParent) 8.dp else 4.dp)
                    .background(
                        if (isParent) {
                            categoryColor.copy(alpha = 0.9f)
                        } else {
                            categoryColor.copy(alpha = 0.45f)
                        },
                        CircleShape,
                    ),
            )
            Text(
                category.name,
                modifier = Modifier.weight(1f),
                style = if (isParent) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = when {
                    isParent -> FontWeight.SemiBold
                    selected -> FontWeight.Medium
                    else -> FontWeight.Normal
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (isParent && hasChildren) {
                Icon(
                    painter = painterResource(R.drawable.ic_lucide_chevron_right),
                    contentDescription = if (expanded) "折叠小类" else "展开小类",
                    modifier = Modifier
                        .size(16.dp)
                        .rotate(if (expanded) 90f else 0f),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            AnimatedVisibility(
                visible = selected,
                enter = fadeIn() + expandHorizontally(),
                exit = fadeOut() + shrinkHorizontally(),
            ) {
                Text(
                    "✓",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomDurationKeypadBottomSheet(
    currentMinutes: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var draft by rememberSaveable(currentMinutes) {
        mutableStateOf(currentMinutes.coerceIn(MinCircularMinutes, MaxManualMinutes).toString())
    }
    val parsedMinutes = draft.toIntOrNull()
    val canConfirm = parsedMinutes != null && parsedMinutes in MinCircularMinutes..MaxManualMinutes
    val keys = remember {
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "退格", "0", "确定")
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text(
                "自定义倒计时",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(PomodoroRadius.Md),
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
            ) {
                Text(
                    text = if (draft.isBlank()) "-- 分钟" else "${draft} 分钟",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp),
                    style = MaterialTheme.typography.headlineMedium,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = if (canConfirm) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(238.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                userScrollEnabled = false,
            ) {
                items(keys) { key ->
                    DurationKeypadButton(
                        label = key,
                        enabled = key != "确定" || canConfirm,
                        primary = key == "确定",
                        destructive = key == "退格",
                        onClick = {
                            when (key) {
                                "退格" -> draft = draft.dropLast(1)
                                "确定" -> parsedMinutes?.let(onConfirm)
                                else -> if (draft.length < 3) {
                                    draft = (draft + key).trimStart('0').ifEmpty { "0" }
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun DurationKeypadButton(
    label: String,
    enabled: Boolean,
    primary: Boolean,
    destructive: Boolean,
    onClick: () -> Unit,
) {
    val containerColor = when {
        primary && enabled -> MaterialTheme.colorScheme.primary
        destructive -> MaterialTheme.colorScheme.surfaceVariant
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val contentColor = when {
        primary && enabled -> MaterialTheme.colorScheme.onPrimary
        destructive -> PomodoroColors.Danger
        enabled -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clickable(enabled = enabled, onClick = onClick),
        color = if (enabled) containerColor else containerColor.copy(alpha = 0.5f),
        shape = RoundedCornerShape(PomodoroRadius.Md),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = if (enabled) 0.5f else 0.22f)),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                label,
                style = MaterialTheme.typography.titleSmall,
                color = contentColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun FinishOverlay(
    minutes: Int,
    onDismiss: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PomodoroColors.Scrim),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.width(280.dp),
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(PomodoroRadius.Modal),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 32.dp, vertical = 40.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_lucide_party_popper),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp),
                )
                Text(
                    "专注完成！",
                    style = MaterialTheme.typography.headlineMedium,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "${minutes} 分钟已自动保存",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                PwaButton(
                    text = "好的",
                    onClick = onDismiss,
                    modifier = Modifier.width(180.dp),
                    height = 58.dp,
                )
            }
        }
    }
}
