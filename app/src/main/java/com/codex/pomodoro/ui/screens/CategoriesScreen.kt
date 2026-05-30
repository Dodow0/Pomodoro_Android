package com.codex.pomodoro.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.codex.pomodoro.AppContainer
import com.codex.pomodoro.R
import com.codex.pomodoro.data.db.CategoryEntity
import com.codex.pomodoro.domain.DateHelpers
import com.codex.pomodoro.ui.components.ColorIndicator
import com.codex.pomodoro.ui.components.PwaButton
import com.codex.pomodoro.ui.components.PwaCard
import com.codex.pomodoro.ui.components.PwaIconButton
import com.codex.pomodoro.ui.components.PwaModal
import com.codex.pomodoro.ui.components.PwaPageHeader
import com.codex.pomodoro.ui.components.PwaTextField
import com.codex.pomodoro.ui.components.parseColorOrDefault
import com.codex.pomodoro.ui.theme.PomodoroColors
import com.codex.pomodoro.ui.theme.PomodoroMotion
import com.codex.pomodoro.ui.theme.PomodoroRadius
import com.codex.pomodoro.ui.theme.PomodoroSpacing
import com.codex.pomodoro.ui.viewmodel.CategoryViewModel
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyGridState
import android.graphics.Color as AndroidColor
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun CategoriesScreen(
    container: AppContainer,
    modifier: Modifier = Modifier,
) {
    val viewModel: CategoryViewModel = viewModel(factory = CategoryViewModel.factory(container))
    val activeCategories by viewModel.activeCategories.collectAsStateWithLifecycle()
    val allCategories by viewModel.allCategories.collectAsStateWithLifecycle()
    val durationByCategory by viewModel.durationByCategory.collectAsStateWithLifecycle()

    var expandedIdList by rememberSaveable { mutableStateOf(emptyList<Long>()) }
    var showArchived by rememberSaveable { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var draftName by rememberSaveable { mutableStateOf("") }
    var draftColor by rememberSaveable { mutableStateOf(defaultColor) }
    var draftParentId by rememberSaveable { mutableStateOf<Long?>(null) }
    var parentMenuExpanded by rememberSaveable { mutableStateOf(false) }
    var colorPickerOpen by rememberSaveable { mutableStateOf(false) }
    var scrollToFormRequest by rememberSaveable { mutableStateOf(0) }
    var pendingAction by remember { mutableStateOf<CategoryAction?>(null) }
    var orderedCategories by remember { mutableStateOf<List<CategoryEntity>>(emptyList()) }
    var isReordering by remember { mutableStateOf(false) }
    var revealedCategoryId by rememberSaveable { mutableLongStateOf(0L) }
    val gridState = rememberLazyGridState()
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(activeCategories, isReordering) {
        if (!isReordering) {
            orderedCategories = activeCategories
        }
    }

    val displayCategories = orderedCategories.takeIf { it.isNotEmpty() } ?: activeCategories
    val parents = displayCategories.filter { it.parentId == null }
    val childrenByParent = displayCategories.filter { it.parentId != null }.groupBy { it.parentId }
    val archivedList = allCategories.filter { it.archived }
    val expandedIds = expandedIdList.toSet()
    val hasReorderableSiblings = parents.size > 1 || childrenByParent.values.any { it.size > 1 }
    val gridItems = remember(parents, childrenByParent, expandedIds) {
        buildList {
            parents.forEach { parent ->
                add(CategoryGridItem.Category(parent))
                if (parent.id in expandedIds) {
                    childrenByParent[parent.id].orEmpty().forEach { child ->
                        add(CategoryGridItem.Category(child))
                    }
                }
            }
        }
    }
    val reorderableGridState = if (hasReorderableSiblings) {
        rememberReorderableLazyGridState(gridState) { from, to ->
            val fromItem = gridItems.getOrNull(from.index) as? CategoryGridItem.Category ?: return@rememberReorderableLazyGridState
            val toItem = gridItems.getOrNull(to.index) as? CategoryGridItem.Category ?: return@rememberReorderableLazyGridState
            val parentId = fromItem.category.parentId
            if (parentId != toItem.category.parentId) return@rememberReorderableLazyGridState

            val siblingIds = displayCategories
                .filter { !it.archived && it.parentId == parentId }
                .map { it.id }
            val fromSiblingIndex = siblingIds.indexOf(fromItem.category.id)
            val toSiblingIndex = siblingIds.indexOf(toItem.category.id)
            if (fromSiblingIndex == -1 || toSiblingIndex == -1 || fromSiblingIndex == toSiblingIndex) {
                return@rememberReorderableLazyGridState
            }

            val nextSiblingIds = siblingIds.toMutableList().apply {
                val moved = removeAt(fromSiblingIndex)
                add(toSiblingIndex, moved)
            }
            orderedCategories = applyCategoryOrder(displayCategories, parentId, nextSiblingIds)
            viewModel.setCategoryOrder(parentId, nextSiblingIds)
        }
    } else {
        null
    }

    fun resetForm() {
        editingCategory = null
        draftName = ""
        draftColor = defaultColor
        draftParentId = null
        parentMenuExpanded = false
        colorPickerOpen = false
    }

    fun startEdit(category: CategoryEntity) {
        editingCategory = category
        draftName = category.name
        draftColor = normalizeColorDraft(category.color)
        draftParentId = category.parentId
        parentMenuExpanded = false
        colorPickerOpen = false
        scrollToFormRequest++
    }

    fun startAddChild(parent: CategoryEntity) {
        expandedIdList = (expandedIdList + parent.id).distinct()
        editingCategory = null
        draftName = ""
        draftColor = normalizeColorDraft(parent.color)
        draftParentId = parent.id
        parentMenuExpanded = false
        colorPickerOpen = false
        scrollToFormRequest++
    }

    fun durationFor(category: CategoryEntity): Int {
        val own = durationByCategory[category.id] ?: 0
        return if (category.parentId != null) {
            own
        } else {
            own + childrenByParent[category.id].orEmpty().sumOf { durationByCategory[it.id] ?: 0 }
        }
    }

    pendingAction?.let { action ->
        ConfirmDialog(
            action = action,
            onDismiss = { pendingAction = null },
            onConfirm = {
                when (action) {
                    is CategoryAction.Archive -> viewModel.archiveCategory(action.category.id)
                    is CategoryAction.Delete -> viewModel.deleteCategory(action.category.id)
                }
                if (editingCategory?.id == action.category.id) resetForm()
                pendingAction = null
            },
        )
    }

    LaunchedEffect(scrollToFormRequest) {
        if (scrollToFormRequest > 0) {
            gridState.animateScrollToItem(index = gridItems.size)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        PwaPageHeader(eyebrow = "任务管理", title = "分类")

        LazyVerticalGrid(
            columns = GridCells.Fixed(1),
            state = gridState,
            modifier = Modifier
                .fillMaxSize(),
            contentPadding = PaddingValues(PomodoroSpacing.ScreenHorizontal),
            horizontalArrangement = Arrangement.spacedBy(0.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(
                items = gridItems,
                key = { it.key },
            ) { item ->
                val category = item.category
                val isParent = category.parentId == null
                val expanded = category.id in expandedIds
                val siblings = if (isParent) parents else childrenByParent[category.parentId].orEmpty()

                if (reorderableGridState == null) {
                    CategoryGridCard(
                        category = category,
                        durationText = durationFor(category).takeIf { it > 0 }?.let(DateHelpers::formatDuration),
                        isParent = isParent,
                        expanded = expanded,
                        isDragging = false,
                        actionsRevealed = revealedCategoryId == category.id,
                        onActionsRevealedChange = { revealed ->
                            revealedCategoryId = if (revealed) {
                                category.id
                            } else {
                                0L
                            }
                        },
                        onToggleExpand = {
                            expandedIdList = if (expanded) {
                                expandedIdList - category.id
                            } else {
                                (expandedIdList + category.id).distinct()
                            }
                        },
                        onEdit = { startEdit(category) },
                        onAddChild = { startAddChild(category) },
                        onArchive = { pendingAction = CategoryAction.Archive(category) },
                        onDelete = { pendingAction = CategoryAction.Delete(category) },
                    )
                } else {
                    ReorderableItem(
                        state = reorderableGridState,
                        key = item.key,
                    ) { isDragging ->
                        CategoryGridCard(
                            category = category,
                            durationText = durationFor(category).takeIf { it > 0 }?.let(DateHelpers::formatDuration),
                            isParent = isParent,
                            expanded = expanded,
                            isDragging = isDragging,
                            actionsRevealed = revealedCategoryId == category.id,
                            onActionsRevealedChange = { revealed ->
                                revealedCategoryId = if (revealed) {
                                    category.id
                                } else {
                                    0L
                                }
                            },
                            onToggleExpand = {
                                expandedIdList = if (expanded) {
                                    expandedIdList - category.id
                                } else {
                                    (expandedIdList + category.id).distinct()
                                }
                            },
                            onEdit = { startEdit(category) },
                            onAddChild = { startAddChild(category) },
                            onArchive = { pendingAction = CategoryAction.Archive(category) },
                            onDelete = { pendingAction = CategoryAction.Delete(category) },
                            modifier = Modifier.then(
                                if (siblings.size > 1) {
                                    Modifier.longPressDraggableHandle(
                                        onDragStarted = {
                                            isReordering = true
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        },
                                        onDragStopped = {
                                            isReordering = false
                                        },
                                    )
                                } else {
                                    Modifier
                                },
                            ),
                        )
                    }
                }
            }

            item(
                span = { GridItemSpan(maxLineSpan) },
            ) {
                CategoryFormCard(
                    editingCategory = editingCategory,
                    name = draftName,
                    color = draftColor,
                    parentId = draftParentId,
                    parentOptions = parents.filter { it.id != editingCategory?.id },
                    parentMenuExpanded = parentMenuExpanded,
                    colorPickerOpen = colorPickerOpen,
                    onParentMenuExpandedChange = { parentMenuExpanded = it },
                    onColorPickerOpenChange = { colorPickerOpen = it },
                    onNameChange = { draftName = it },
                    onColorChange = { draftColor = normalizeColorDraft(it) },
                    onParentChange = { draftParentId = it },
                    onSave = {
                        val savedColor = normalizeColorForSave(draftColor)
                        val editing = editingCategory
                        if (editing == null) {
                            viewModel.addCategory(
                                name = draftName,
                                color = savedColor,
                                parentId = draftParentId,
                            )
                            draftParentId?.let { expandedIdList = (expandedIdList + it).distinct() }
                        } else {
                            viewModel.updateCategory(
                                id = editing.id,
                                name = draftName,
                                color = savedColor,
                                parentId = editing.parentId,
                            )
                        }
                        resetForm()
                    },
                    onCancel = { resetForm() },
                )
            }

            item(
                span = { GridItemSpan(maxLineSpan) },
            ) {
                ArchiveSection(
                    archivedCategories = archivedList,
                    expanded = showArchived,
                    allCategories = allCategories,
                    onToggle = { showArchived = !showArchived },
                    onRestore = { viewModel.unarchiveCategory(it.id) },
                    onDelete = { pendingAction = CategoryAction.Delete(it) },
                )
            }
        }
    }
}

private sealed class CategoryGridItem(
    val key: String,
) {
    abstract val category: CategoryEntity

    data class Category(
        override val category: CategoryEntity,
    ) : CategoryGridItem("category-${category.id}")
}

private fun applyCategoryOrder(
    categories: List<CategoryEntity>,
    parentId: Long?,
    orderedIds: List<Long>,
): List<CategoryEntity> {
    val categoriesById = categories.associateBy { it.id }
    val reorderedSiblings = orderedIds.mapNotNull(categoriesById::get)
    var siblingIndex = 0
    return categories.map { category ->
        if (!category.archived && category.parentId == parentId && siblingIndex < reorderedSiblings.size) {
            reorderedSiblings[siblingIndex++]
        } else {
            category
        }
    }
}

@Composable
private fun CategoryGridCard(
    category: CategoryEntity,
    durationText: String?,
    isParent: Boolean,
    expanded: Boolean,
    isDragging: Boolean,
    actionsRevealed: Boolean,
    onActionsRevealedChange: (Boolean) -> Unit,
    onToggleExpand: () -> Unit,
    onEdit: () -> Unit,
    onAddChild: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val categoryColor = parseColorOrDefault(category.color, MaterialTheme.colorScheme.primary)
    val background = if (isParent) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant
    val shape = RoundedCornerShape(PomodoroRadius.Md)
    val borderColor = if (isDragging) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
    }
    val revealWidthPx = with(LocalDensity.current) { SwipeRevealWidth.toPx() }
    val coroutineScope = rememberCoroutineScope()
    val swipeOffset = remember(category.id) {
        Animatable(if (actionsRevealed) -revealWidthPx else 0f)
    }
    var isSwiping by remember { mutableStateOf(false) }
    LaunchedEffect(actionsRevealed, revealWidthPx) {
        if (!isSwiping) {
            swipeOffset.animateTo(
                targetValue = if (actionsRevealed) -revealWidthPx else 0f,
                animationSpec = tween(PomodoroMotion.Normal),
            )
        }
    }
    val swipeOffsetPx = swipeOffset.value
    val revealProgress = (-swipeOffsetPx / revealWidthPx).coerceIn(0f, 1f)
    val actionContentAlpha = revealProgress
    val archiveActionColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.58f + revealProgress * 0.34f),
        animationSpec = tween(PomodoroMotion.Fast),
        label = "categoryArchiveActionColor",
    )
    val deleteActionColor by animateColorAsState(
        targetValue = PomodoroColors.DangerDark.copy(alpha = 0.62f + revealProgress * 0.38f),
        animationSpec = tween(PomodoroMotion.Fast),
        label = "categoryDeleteActionColor",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = if (isParent) 0.dp else 16.dp)
            .clip(shape),
    ) {
        Row(
            modifier = Modifier
                .matchParentSize()
                .background(MaterialTheme.colorScheme.surfaceVariant),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SwipeActionButton(
                icon = R.drawable.ic_lucide_archive,
                label = "归档",
                backgroundColor = archiveActionColor,
                contentAlpha = actionContentAlpha,
                onClick = {
                    onActionsRevealedChange(false)
                    onArchive()
                },
                modifier = Modifier
                    .width(SwipeActionWidth)
                    .fillMaxHeight(),
            )
            SwipeActionButton(
                icon = R.drawable.ic_lucide_trash_2,
                label = "删除",
                backgroundColor = deleteActionColor,
                contentAlpha = actionContentAlpha,
                onClick = {
                    onActionsRevealedChange(false)
                    onDelete()
                },
                modifier = Modifier
                    .width(SwipeActionWidth)
                    .fillMaxHeight(),
            )
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(swipeOffsetPx.roundToInt(), 0) }
                .pointerInput(revealWidthPx) {
                    var dragStartOffsetPx = 0f
                    var dragAmountTotalPx = 0f
                    var dragCurrentOffsetPx = swipeOffset.value
                    var snapJob: Job? = null
                    detectHorizontalDragGestures(
                        onDragStart = {
                            isSwiping = true
                            snapJob?.cancel()
                            dragStartOffsetPx = swipeOffset.value
                            dragAmountTotalPx = 0f
                            dragCurrentOffsetPx = dragStartOffsetPx
                            coroutineScope.launch {
                                swipeOffset.stop()
                            }
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            dragAmountTotalPx += dragAmount
                            dragCurrentOffsetPx = (dragStartOffsetPx + dragAmountTotalPx).coerceIn(-revealWidthPx, 0f)
                            snapJob?.cancel()
                            snapJob = coroutineScope.launch {
                                swipeOffset.snapTo(dragCurrentOffsetPx)
                            }
                        },
                        onDragEnd = {
                            snapJob?.cancel()
                            val shouldReveal = dragCurrentOffsetPx <= -revealWidthPx * 0.42f
                            onActionsRevealedChange(shouldReveal)
                            isSwiping = false
                            coroutineScope.launch {
                                swipeOffset.snapTo(dragCurrentOffsetPx)
                                swipeOffset.animateTo(
                                    targetValue = if (shouldReveal) -revealWidthPx else 0f,
                                    animationSpec = tween(PomodoroMotion.Normal),
                                )
                            }
                        },
                        onDragCancel = {
                            snapJob?.cancel()
                            val target = if (actionsRevealed) -revealWidthPx else 0f
                            isSwiping = false
                            coroutineScope.launch {
                                swipeOffset.animateTo(
                                    targetValue = target,
                                    animationSpec = tween(PomodoroMotion.Normal),
                                )
                            }
                        },
                    )
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        if (actionsRevealed) {
                            onActionsRevealedChange(false)
                        } else {
                            onEdit()
                        }
                    },
                ),
            color = background,
            border = BorderStroke(if (isDragging) 1.dp else 0.5.dp, borderColor),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (isParent) {
                        PwaIconButton(
                            icon = R.drawable.ic_lucide_chevron_right,
                            contentDescription = if (expanded) "收起小类" else "展开小类",
                            onClick = onToggleExpand,
                            modifier = Modifier.rotate(if (expanded) 90f else 0f),
                            size = 32.dp,
                        )
                    } else {
                        Spacer(Modifier.width(32.dp))
                    }
                    ColorIndicator(color = categoryColor)
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            category.name,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        durationText?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isParent) {
                        PwaIconButton(
                            icon = R.drawable.ic_lucide_plus,
                            contentDescription = "添加小类",
                            onClick = onAddChild,
                            tint = MaterialTheme.colorScheme.primary,
                            size = 28.dp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SwipeActionButton(
    icon: Int,
    label: String,
    backgroundColor: Color,
    contentAlpha: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .background(backgroundColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.alpha(contentAlpha),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(16.dp),
            )
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun CategoryFormCard(
    editingCategory: CategoryEntity?,
    name: String,
    color: String,
    parentId: Long?,
    parentOptions: List<CategoryEntity>,
    parentMenuExpanded: Boolean,
    colorPickerOpen: Boolean,
    onParentMenuExpandedChange: (Boolean) -> Unit,
    onColorPickerOpenChange: (Boolean) -> Unit,
    onNameChange: (String) -> Unit,
    onColorChange: (String) -> Unit,
    onParentChange: (Long?) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
) {
    val isEditing = editingCategory != null
    val previewColor = parseColorOrDefault(color, MaterialTheme.colorScheme.primary)
    val selectedParent = parentOptions.firstOrNull { it.id == parentId }
    val selectedParentName = selectedParent?.name ?: "无（作为大类）"

    PwaCard(contentPadding = 24.dp) {
        Text(
            when {
                isEditing -> "编辑分类"
                parentId != null -> "新增小类"
                else -> "新增大类"
            },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold,
        )

        PwaTextField(
            value = name,
            onValueChange = onNameChange,
            placeholder = if (parentId == null) "输入大类名称..." else "输入小类名称...",
            modifier = Modifier.fillMaxWidth(),
        )

        if (!isEditing) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("所属大类", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Box {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onParentMenuExpandedChange(true) },
                        color = if (parentMenuExpanded) {
                            MaterialTheme.colorScheme.surface
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        shape = RoundedCornerShape(PomodoroRadius.Md),
                        border = BorderStroke(
                            0.5.dp,
                            if (parentMenuExpanded) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
                            } else {
                                Color.Transparent
                            },
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                selectedParent?.let { parent ->
                                    ColorIndicator(
                                        color = parseColorOrDefault(parent.color, MaterialTheme.colorScheme.primary),
                                        width = 14.dp,
                                        height = 4.dp,
                                    )
                                }
                                Text(
                                    selectedParentName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selectedParent == null) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                            }
                            Surface(
                                modifier = Modifier.size(28.dp),
                                color = if (parentMenuExpanded) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                                } else {
                                    Color.Transparent
                                },
                                shape = RoundedCornerShape(PomodoroRadius.Sm),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_lucide_chevron_right),
                                        contentDescription = null,
                                        modifier = Modifier.rotate(90f),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                    DropdownMenu(
                        expanded = parentMenuExpanded,
                        onDismissRequest = { onParentMenuExpandedChange(false) },
                        modifier = Modifier.background(MaterialTheme.colorScheme.surface),
                    ) {
                        DropdownMenuItem(
                            text = {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Spacer(Modifier.width(14.dp))
                                    Text(
                                        "无（作为大类）",
                                        color = if (parentId == null) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                }
                            },
                            onClick = {
                                onParentChange(null)
                                onParentMenuExpandedChange(false)
                            },
                        )
                        parentOptions.forEach { parent ->
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        ColorIndicator(
                                            color = parseColorOrDefault(parent.color, MaterialTheme.colorScheme.primary),
                                            width = 14.dp,
                                            height = 4.dp,
                                        )
                                        Text(
                                            parent.name,
                                            color = if (parent.id == parentId) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                        )
                                    }
                                },
                                onClick = {
                                    onParentChange(parent.id)
                                    onParentMenuExpandedChange(false)
                                },
                            )
                        }
                    }
                }
            }
        }

        ColorPickerRow(
            previewColor = previewColor,
            onOpenChange = onColorPickerOpenChange,
        )

        if (colorPickerOpen) {
            ColorPickerDialog(
                color = color,
                previewColor = previewColor,
                onColorChange = onColorChange,
                onDismiss = { onColorPickerOpenChange(false) },
            )
        }

        PwaButton(
            text = if (isEditing) "保存修改" else "确认添加",
            enabled = name.isNotBlank(),
            onClick = onSave,
            modifier = Modifier.fillMaxWidth(),
        )
        if (isEditing) {
            PwaButton(
                text = "取消",
                onClick = onCancel,
                modifier = Modifier.fillMaxWidth(),
                primary = false,
            )
        }
    }
}

@Composable
private fun ColorPickerRow(
    previewColor: Color,
    onOpenChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenChange(true) },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "选择主题色",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Surface(
            modifier = Modifier.size(36.dp),
            color = previewColor,
            shape = RoundedCornerShape(PomodoroRadius.Md),
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
        ) {}
    }
}

@Composable
private fun ColorPickerDialog(
    color: String,
    previewColor: Color,
    onColorChange: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val hsv = remember(color) { colorToHsv(color) }

    PwaModal(
        onDismiss = onDismiss,
        width = 300.dp,
        horizontalAlignment = Alignment.Start,
        verticalSpacing = 14.dp,
    ) {
        Text("选择主题色", style = MaterialTheme.typography.titleMedium)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("当前颜色", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Surface(
                modifier = Modifier.size(44.dp),
                color = previewColor,
                shape = RoundedCornerShape(PomodoroRadius.Md),
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
            ) {}
        }

        ColorSpectrum(
            hue = hsv[0],
            saturation = hsv[1],
            value = hsv[2],
            onColorChange = { saturation, value ->
                onColorChange(hsvToHex(hsv[0], saturation, value))
            },
        )

        HueSlider(
            hue = hsv[0],
            onHueChange = { hue ->
                onColorChange(hsvToHex(hue, hsv[1], hsv[2]))
            },
        )

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            colorPresets.chunked(5).forEach { rowColors ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    rowColors.forEach { swatch ->
                        Surface(
                            modifier = Modifier
                                .size(40.dp)
                                .clickable { onColorChange(swatch) },
                            color = parseColorOrDefault(swatch, MaterialTheme.colorScheme.primary),
                            shape = RoundedCornerShape(PomodoroRadius.Md),
                            border = BorderStroke(
                                width = 0.5.dp,
                                color = if (color.equals(swatch, ignoreCase = true)) {
                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                                } else {
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                                },
                            ),
                        ) {}
                    }
                }
            }
        }
        PwaButton("完成", onClick = onDismiss, modifier = Modifier.fillMaxWidth(), height = 46.dp)
    }
}

@Composable
private fun ColorSpectrum(
    hue: Float,
    saturation: Float,
    value: Float,
    onColorChange: (Float, Float) -> Unit,
) {
    val currentOnColorChange by rememberUpdatedState(onColorChange)

    fun updateColor(offset: Offset, width: Float, height: Float) {
        val nextSaturation = (offset.x / width).coerceIn(0f, 1f)
        val nextValue = (1f - offset.y / height).coerceIn(0f, 1f)
        currentOnColorChange(nextSaturation, nextValue)
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1.55f)
            .pointerInput(hue) {
                detectTapGestures { offset ->
                    updateColor(offset, size.width.toFloat(), size.height.toFloat())
                }
            }
            .pointerInput(hue) {
                detectDragGestures(
                    onDragStart = { offset ->
                        updateColor(offset, size.width.toFloat(), size.height.toFloat())
                    },
                    onDrag = { change, _ ->
                        updateColor(change.position, size.width.toFloat(), size.height.toFloat())
                    },
                )
            },
    ) {
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(Color.White, Color.hsv(hue, 1f, 1f)),
            ),
        )
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, Color.Black),
            ),
        )

        val indicator = Offset(
            x = saturation.coerceIn(0f, 1f) * size.width,
            y = (1f - value.coerceIn(0f, 1f)) * size.height,
        )
        drawCircle(
            color = Color.White,
            radius = 9.dp.toPx(),
            center = indicator,
            style = Stroke(width = 0.5.dp.toPx()),
        )
        drawCircle(
            color = Color.Black.copy(alpha = 0.55f),
            radius = 11.dp.toPx(),
            center = indicator,
            style = Stroke(width = 0.5.dp.toPx()),
        )
    }
}

@Composable
private fun HueSlider(
    hue: Float,
    onHueChange: (Float) -> Unit,
) {
    val currentOnHueChange by rememberUpdatedState(onHueChange)

    fun updateHue(offset: Offset, width: Float) {
        currentOnHueChange((offset.x / width).coerceIn(0f, 1f) * 360f)
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .size(width = 300.dp, height = 32.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    updateHue(offset, size.width.toFloat())
                }
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        updateHue(offset, size.width.toFloat())
                    },
                    onDrag = { change, _ ->
                        updateHue(change.position, size.width.toFloat())
                    },
                )
            },
    ) {
        val centerY = size.height / 2f
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Red,
                    Color.Yellow,
                    Color.Green,
                    Color.Cyan,
                    Color.Blue,
                    Color.Magenta,
                    Color.Red,
                ),
            ),
            start = Offset(0f, centerY),
            end = Offset(size.width, centerY),
            strokeWidth = 16.dp.toPx(),
            cap = StrokeCap.Round,
        )

        val x = (hue / 360f).coerceIn(0f, 1f) * size.width
        drawCircle(
            color = Color.White,
            radius = 9.dp.toPx(),
            center = Offset(x, centerY),
        )
        drawCircle(
            color = Color.Black.copy(alpha = 0.55f),
            radius = 10.dp.toPx(),
            center = Offset(x, centerY),
            style = Stroke(width = 0.5.dp.toPx()),
        )
    }
}

@Composable
private fun ArchiveSection(
    archivedCategories: List<CategoryEntity>,
    expanded: Boolean,
    allCategories: List<CategoryEntity>,
    onToggle: () -> Unit,
    onRestore: (CategoryEntity) -> Unit,
    onDelete: (CategoryEntity) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onToggle,
                ),
            shape = RoundedCornerShape(PomodoroRadius.Md),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "已归档分类（${archivedCategories.size}）",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Icon(
                    painter = painterResource(R.drawable.ic_lucide_chevron_right),
                    contentDescription = null,
                    modifier = Modifier.rotate(if (expanded) 90f else 0f),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (expanded) {
            if (archivedCategories.isEmpty()) {
                Text("暂无归档分类", modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                archivedCategories.forEach { category ->
                    ArchivedCategoryRow(
                        category = category,
                        parentName = category.parentId?.let { pid -> allCategories.firstOrNull { it.id == pid }?.name },
                        onRestore = { onRestore(category) },
                        onDelete = { onDelete(category) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ArchivedCategoryRow(
    category: CategoryEntity,
    parentName: String?,
    onRestore: () -> Unit,
    onDelete: () -> Unit,
) {
    val categoryColor = parseColorOrDefault(category.color, MaterialTheme.colorScheme.outline)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(0.72f),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(PomodoroRadius.Md),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ColorIndicator(color = categoryColor)
                Column {
                    Text(category.name, style = MaterialTheme.typography.titleSmall)
                    if (parentName != null) {
                        Text(parentName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            PwaIconButton(R.drawable.ic_lucide_rotate_ccw, "恢复分类", onRestore, tint = MaterialTheme.colorScheme.secondary)
            PwaIconButton(R.drawable.ic_lucide_trash_2, "永久删除", onDelete)
        }
    }
}

@Composable
private fun ConfirmDialog(
    action: CategoryAction,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val category = action.category
    val isDelete = action is CategoryAction.Delete
    PwaModal(onDismiss = onDismiss, width = 280.dp, verticalSpacing = 8.dp) {
        Text(if (isDelete) "删除“${category.name}”?" else "归档“${category.name}”?", style = MaterialTheme.typography.titleMedium)
        Text(
            if (isDelete) {
                "删除分类会同时删除该分类下的所有计时记录，此操作不可逆。"
            } else {
                "归档后的分类会移动到页面底部的已归档列表中。"
            },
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
                if (isDelete) "删除" else "归档",
                onClick = onConfirm,
                modifier = Modifier.weight(1f),
                height = 46.dp,
                containerColor = if (isDelete) PomodoroColors.Danger else null,
                contentColor = if (isDelete) Color.White else null,
            )
        }
    }
}

private sealed class CategoryAction(open val category: CategoryEntity) {
    data class Archive(override val category: CategoryEntity) : CategoryAction(category)
    data class Delete(override val category: CategoryEntity) : CategoryAction(category)
}

private val colorPresets = listOf(
    "#3B82F6",
    "#22C55E",
    "#F59E0B",
    "#EF4444",
    "#A855F7",
    "#06B6D4",
    "#84CC16",
    "#F97316",
    "#EC4899",
    "#6366F1",
    "#14B8A6",
    "#EAB308",
    "#64748B",
    "#111827",
    "#8B5CF6",
)

private val SwipeActionWidth = 72.dp
private val SwipeRevealWidth = 144.dp

private const val defaultColor = "#3B82F6"

private fun normalizeColorDraft(raw: String): String {
    val body = raw.trim().removePrefix("#").filter { it.isDigit() || it.lowercaseChar() in 'a'..'f' }
    return "#${body.take(6)}".uppercase()
}

private fun normalizeColorForSave(raw: String): String =
    normalizeColorDraft(raw).takeIf { Regex("^#[0-9A-Fa-f]{6}$").matches(it) } ?: defaultColor

private fun colorToHsv(raw: String): FloatArray {
    val hsv = FloatArray(3)
    val colorInt = runCatching {
        AndroidColor.parseColor(normalizeColorForSave(raw))
    }.getOrDefault(AndroidColor.parseColor(defaultColor))
    AndroidColor.colorToHSV(colorInt, hsv)
    return hsv
}

private fun hsvToHex(
    hue: Float,
    saturation: Float,
    value: Float,
): String {
    val colorInt = AndroidColor.HSVToColor(
        floatArrayOf(
            hue.coerceIn(0f, 360f),
            saturation.coerceIn(0f, 1f),
            value.coerceIn(0f, 1f),
        ),
    )
    return "#%06X".format(colorInt and 0xFFFFFF)
}
