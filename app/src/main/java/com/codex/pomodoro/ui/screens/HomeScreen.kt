package com.codex.pomodoro.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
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
import com.codex.pomodoro.ui.components.ColorIndicator
import com.codex.pomodoro.ui.components.PwaButton
import com.codex.pomodoro.ui.components.PwaIconButton
import com.codex.pomodoro.ui.components.PwaPageHeader
import com.codex.pomodoro.ui.components.PwaSegmentedControl
import com.codex.pomodoro.ui.components.PwaTextField
import com.codex.pomodoro.ui.components.SegmentOption
import com.codex.pomodoro.ui.components.ThreeColumnGrid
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

    val parents = categories.filter { it.parentId == null }
    val childrenByParent = categories.filter { it.parentId != null }.groupBy { it.parentId }

    var selectedCategoryId by rememberSaveable { mutableLongStateOf(0L) }
    var selectedParentId by rememberSaveable { mutableLongStateOf(0L) }
    var targetMinutesText by rememberSaveable {
        mutableStateOf((timerState.session.targetDuration / 60).toString())
    }

    val lockedCategoryId = timerState.session.selectedCategoryId ?: 0L
    val effectiveCategoryId = if (lockedCategoryId > 0) lockedCategoryId else selectedCategoryId
    val selectedCategory = categories.firstOrNull { it.id == effectiveCategoryId }
    val selectedParent = parents.firstOrNull { it.id == selectedParentId }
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
                    targetMinutesText = targetMinutesText,
                    focusRingSize = minOf(maxWidth * 0.76f, 300.dp),
                    onTargetMinutesTextChange = {},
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
                    targetMinutesText = targetMinutesText,
                    focusRingSize = 300.dp,
                    onTargetMinutesTextChange = { value ->
                        val digits = value.filter { it.isDigit() }.take(3)
                        targetMinutesText = digits
                        val minutes = digits.toIntOrNull()
                        if (minutes != null && minutes > 0) {
                            timerViewModel.setTargetDuration(minutes * 60)
                        }
                    },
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

                CategorySection(
                    parents = parents,
                    childrenByParent = childrenByParent,
                    selectedParent = selectedParent,
                    selectedCategoryId = selectedCategoryId,
                    onSelectParent = { parent ->
                        if (selectedParentId != parent.id) {
                            selectedParentId = parent.id
                            selectedCategoryId = 0L
                        } else {
                            selectedParentId = 0L
                            selectedCategoryId = 0L
                        }
                    },
                    onSelectAsCategory = { parent ->
                        selectedCategoryId = if (selectedCategoryId == parent.id) 0L else parent.id
                    },
                    onSelectChild = { child ->
                        selectedCategoryId = if (selectedCategoryId == child.id) {
                            selectedParent?.id ?: 0L
                        } else {
                            child.id
                        }
                    },
                )
            }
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
    targetMinutesText: String,
    focusRingSize: Dp,
    onTargetMinutesTextChange: (String) -> Unit,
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
        )

        if (isIdle && mode == TimerMode.CountDown) {
            CountdownPresets(
                targetMinutesText = targetMinutesText,
                onTargetMinutesTextChange = onTargetMinutesTextChange,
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
) {
    val animatedSize by animateDpAsState(
        targetValue = ringSize,
        animationSpec = tween(PomodoroMotion.Focus),
        label = "timerRingSize",
    )
    val focusForeground = if (isDark) PomodoroColors.FocusDarkForeground else PomodoroColors.FocusLightForeground
    val ringColor = if (active) focusForeground.copy(alpha = 0.88f) else MaterialTheme.colorScheme.primary
    val trackColor = if (active) focusForeground.copy(alpha = 0.12f) else MaterialTheme.colorScheme.outline

    Box(
        modifier = Modifier.size(animatedSize),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val canvasSize = this.size
            val strokeWidth = if (active) 1.5.dp.toPx() else 4.dp.toPx()
            val diameter = canvasSize.minDimension - strokeWidth
            val topLeft = (strokeWidth / 2)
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
                    sweepAngle = 360f * (1f - progress.coerceIn(0f, 1f)),
                    useCenter = false,
                    topLeft = androidx.compose.ui.geometry.Offset(topLeft, topLeft),
                    size = Size(diameter, diameter),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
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
                fontSize = if (active) 82.sp else 56.sp,
                fontWeight = if (active) FontWeight.Medium else FontWeight.SemiBold,
                fontFamily = OutfitFontFamily,
                style = TextStyle(
                    letterSpacing = if (active) 0.sp else 4.sp,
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

@Composable
private fun CountdownPresets(
    targetMinutesText: String,
    onTargetMinutesTextChange: (String) -> Unit,
    onPresetMinutes: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf(25, 45, 60).forEach { minutes ->
            CountdownPresetButton(
                minutes = minutes,
                selected = targetMinutesText.toIntOrNull() == minutes,
                onClick = { onPresetMinutes(minutes) },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
            )
        }
        PwaTextField(
            value = targetMinutesText,
            onValueChange = onTargetMinutesTextChange,
            placeholder = "自定义",
            modifier = Modifier.weight(1f),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            textAlign = TextAlign.Center,
        )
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

@Composable
private fun CategorySection(
    parents: List<CategoryEntity>,
    childrenByParent: Map<Long?, List<CategoryEntity>>,
    selectedParent: CategoryEntity?,
    selectedCategoryId: Long,
    onSelectParent: (CategoryEntity) -> Unit,
    onSelectAsCategory: (CategoryEntity) -> Unit,
    onSelectChild: (CategoryEntity) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "选择分类",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold,
        )

        if (parents.isEmpty()) {
            Text("暂无分类", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            ThreeColumnGrid(
                items = parents,
                horizontalGap = 8.dp,
                verticalGap = 8.dp,
            ) { parent ->
                ParentCategoryCard(
                    parent = parent,
                    hasChildren = childrenByParent[parent.id].orEmpty().isNotEmpty(),
                    expanded = selectedParent?.id == parent.id,
                    selected = selectedCategoryId == parent.id,
                    onExpand = { onSelectParent(parent) },
                    onSelect = { onSelectAsCategory(parent) },
                )
            }

            selectedParent?.let { parent ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "${parent.name} 的细分",
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                    )
                    val children = childrenByParent[parent.id].orEmpty()
                    if (children.isEmpty()) {
                        Text(
                            "该大类下暂无小类，请前往分类页添加",
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        ThreeColumnGrid(
                            items = children,
                            horizontalGap = 8.dp,
                            verticalGap = 8.dp,
                        ) { child ->
                            ChildCategoryCard(
                                category = child,
                                selected = selectedCategoryId == child.id,
                                onSelect = { onSelectChild(child) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ParentCategoryCard(
    parent: CategoryEntity,
    hasChildren: Boolean,
    expanded: Boolean,
    selected: Boolean,
    onExpand: () -> Unit,
    onSelect: () -> Unit,
) {
    val categoryColor = parseColorOrDefault(parent.color, MaterialTheme.colorScheme.primary)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1.58f)
            .clickable(onClick = onSelect),
        color = if (expanded) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(
            0.5.dp,
            if (selected) categoryColor.copy(alpha = 0.72f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ColorIndicator(color = categoryColor, width = 14.dp, height = 4.dp)
                if (hasChildren) {
                    PwaIconButton(
                        icon = R.drawable.ic_lucide_chevron_right,
                        contentDescription = if (expanded) "收起小类" else "展开小类",
                        onClick = onExpand,
                        modifier = Modifier.rotate(if (expanded) 90f else 0f),
                        size = 24.dp,
                    )
                }
            }
            Text(
                parent.name,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun ChildCategoryCard(
    category: CategoryEntity,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    val categoryColor = parseColorOrDefault(category.color, MaterialTheme.colorScheme.primary)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1.75f)
            .clickable(onClick = onSelect),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(
            0.5.dp,
            if (selected) categoryColor.copy(alpha = 0.72f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ColorIndicator(color = categoryColor, width = 14.dp, height = 4.dp)
            Text(
                category.name,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
