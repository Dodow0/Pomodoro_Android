package com.codex.pomodoro.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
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
import com.codex.pomodoro.ui.theme.PomodoroRadius
import com.codex.pomodoro.ui.theme.PomodoroSpacing
import com.codex.pomodoro.ui.viewmodel.CategoryViewModel
import android.graphics.Color as AndroidColor

@Composable
fun CategoriesScreen(
    container: AppContainer,
    modifier: Modifier = Modifier,
) {
    val viewModel: CategoryViewModel = viewModel(factory = CategoryViewModel.factory(container))
    val activeCategories by viewModel.activeCategories.collectAsStateWithLifecycle()
    val allCategories by viewModel.allCategories.collectAsStateWithLifecycle()
    val durationByCategory by viewModel.durationByCategory.collectAsStateWithLifecycle()

    val parents = activeCategories.filter { it.parentId == null }
    val childrenByParent = activeCategories.filter { it.parentId != null }.groupBy { it.parentId }
    val archivedList = allCategories.filter { it.archived }

    var expandedIds by rememberSaveable { mutableStateOf(emptySet<Long>()) }
    var showArchived by rememberSaveable { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var draftName by rememberSaveable { mutableStateOf("") }
    var draftColor by rememberSaveable { mutableStateOf(defaultColor) }
    var draftParentId by rememberSaveable { mutableStateOf<Long?>(null) }
    var parentMenuExpanded by rememberSaveable { mutableStateOf(false) }
    var colorPickerOpen by rememberSaveable { mutableStateOf(false) }
    var scrollToFormRequest by rememberSaveable { mutableStateOf(0) }
    var pendingAction by remember { mutableStateOf<CategoryAction?>(null) }
    val listState = rememberLazyListState()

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
        expandedIds = expandedIds + parent.id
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

    LaunchedEffect(scrollToFormRequest, parents.size) {
        if (scrollToFormRequest > 0) {
            listState.animateScrollToItem(index = parents.size)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        PwaPageHeader(eyebrow = "任务管理", title = "分类")

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(PomodoroSpacing.ScreenHorizontal),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(parents, key = { it.id }) { parent ->
                val expanded = parent.id in expandedIds
                val children = childrenByParent[parent.id].orEmpty()
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CategoryRow(
                        category = parent,
                        durationText = durationFor(parent).takeIf { it > 0 }?.let(DateHelpers::formatDuration),
                        isParent = true,
                        expanded = expanded,
                        onToggleExpand = {
                            expandedIds = if (expanded) expandedIds - parent.id else expandedIds + parent.id
                        },
                        onEdit = { startEdit(parent) },
                        onAddChild = { startAddChild(parent) },
                        onArchive = { pendingAction = CategoryAction.Archive(parent) },
                        onDelete = { pendingAction = CategoryAction.Delete(parent) },
                    )
                    if (expanded) {
                        children.forEach { child ->
                            CategoryRow(
                                category = child,
                                durationText = durationFor(child).takeIf { it > 0 }?.let(DateHelpers::formatDuration),
                                isParent = false,
                                expanded = false,
                                onToggleExpand = {},
                                onEdit = { startEdit(child) },
                                onAddChild = {},
                                onArchive = {},
                                onDelete = { pendingAction = CategoryAction.Delete(child) },
                            )
                        }
                    }
                }
            }

            item {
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
                            draftParentId?.let { expandedIds = expandedIds + it }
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

            item {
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

@Composable
private fun CategoryRow(
    category: CategoryEntity,
    durationText: String?,
    isParent: Boolean,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onEdit: () -> Unit,
    onAddChild: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit,
) {
    val categoryColor = parseColorOrDefault(category.color, MaterialTheme.colorScheme.primary)
    val background = if (isParent) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = if (isParent) 0.dp else 16.dp)
            .clickable(onClick = onEdit),
        color = background,
        shape = RoundedCornerShape(PomodoroRadius.Md),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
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
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(category.name, style = MaterialTheme.typography.titleSmall)
                    durationText?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isParent) {
                    PwaIconButton(
                        icon = R.drawable.ic_lucide_plus,
                        contentDescription = "添加小类",
                        onClick = onAddChild,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    PwaIconButton(
                        icon = R.drawable.ic_lucide_archive,
                        contentDescription = "归档分类",
                        onClick = onArchive,
                    )
                }
                PwaIconButton(
                    icon = R.drawable.ic_lucide_trash_2,
                    contentDescription = "删除分类",
                    onClick = onDelete,
                )
            }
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
    val selectedParentName = parentOptions.firstOrNull { it.id == parentId }?.name ?: "无（作为大类）"

    PwaCard(contentPadding = 24.dp) {
        Text(
            when {
                isEditing -> "编辑分类"
                parentId != null -> "新增小类"
                else -> "新增大类"
            },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Bold,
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
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(PomodoroRadius.Md),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(selectedParentName, style = MaterialTheme.typography.labelLarge)
                            Icon(
                                painter = painterResource(R.drawable.ic_lucide_chevron_right),
                                contentDescription = null,
                                modifier = Modifier.rotate(90f),
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = parentMenuExpanded,
                        onDismissRequest = { onParentMenuExpandedChange(false) },
                    ) {
                        DropdownMenuItem(
                            text = { Text("无（作为大类）") },
                            onClick = {
                                onParentChange(null)
                                onParentMenuExpandedChange(false)
                            },
                        )
                        parentOptions.forEach { parent ->
                            DropdownMenuItem(
                                text = { Text(parent.name) },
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
            border = BorderStroke(2.dp, MaterialTheme.colorScheme.outline),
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
                border = BorderStroke(2.dp, MaterialTheme.colorScheme.outline),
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
                                width = if (color.equals(swatch, ignoreCase = true)) 3.dp else 1.dp,
                                color = if (color.equals(swatch, ignoreCase = true)) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.outline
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
            style = Stroke(width = 2.dp.toPx()),
        )
        drawCircle(
            color = Color.Black.copy(alpha = 0.55f),
            radius = 11.dp.toPx(),
            center = indicator,
            style = Stroke(width = 1.dp.toPx()),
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
            style = Stroke(width = 1.dp.toPx()),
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
                .clickable(onClick = onToggle),
            shape = RoundedCornerShape(PomodoroRadius.Md),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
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
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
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
