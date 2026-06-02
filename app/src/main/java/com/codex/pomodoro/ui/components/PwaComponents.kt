package com.codex.pomodoro.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.codex.pomodoro.ui.theme.PomodoroColors
import com.codex.pomodoro.ui.theme.PomodoroMotion
import com.codex.pomodoro.ui.theme.PomodoroRadius
import com.codex.pomodoro.ui.theme.PomodoroSpacing

data class SegmentOption<T>(
    val value: T,
    val label: String,
)

@Composable
fun PwaPageHeader(
    eyebrow: String,
    title: String,
    modifier: Modifier = Modifier,
    eyebrowColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    actions: @Composable () -> Unit = {},
) {
    val borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .drawBehind {
                val stroke = 0.5.dp.toPx()
                drawLine(
                    color = borderColor,
                    start = androidx.compose.ui.geometry.Offset(0f, size.height - stroke / 2f),
                    end = androidx.compose.ui.geometry.Offset(size.width, size.height - stroke / 2f),
                    strokeWidth = stroke,
                )
            }
            .padding(
                start = PomodoroSpacing.ScreenHorizontal,
                top = PomodoroSpacing.HeaderTop,
                end = PomodoroSpacing.ScreenHorizontal,
                bottom = PomodoroSpacing.HeaderBottom,
            ),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    eyebrow,
                    style = MaterialTheme.typography.labelMedium,
                    color = eyebrowColor,
                    fontWeight = FontWeight.Medium,
                )
                Text(title, style = MaterialTheme.typography.headlineMedium)
            }
            actions()
        }
    }
}

@Composable
fun PwaCard(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outline,
    radius: Dp = PomodoroRadius.Md,
    contentPadding: Dp = PomodoroSpacing.CardPadding,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(radius)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 12.dp,
                shape = shape,
                ambientColor = Color(0x05000000),
                spotColor = Color(0x0D000000),
            ),
        color = color,
        shape = shape,
        border = BorderStroke(0.5.dp, borderColor.copy(alpha = 0.6f)),
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content,
        )
    }
}

@Composable
fun <T> PwaSegmentedControl(
    options: List<SegmentOption<T>>,
    selectedValue: T,
    onSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (options.isEmpty()) return

    val selectedIndex = options.indexOfFirst { it.value == selectedValue }.coerceAtLeast(0)
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(PomodoroRadius.Md),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .padding(horizontal = 4.dp, vertical = 4.dp),
        ) {
            val itemWidth = maxWidth / options.size.toFloat()
            val indicatorOffset by animateDpAsState(
                targetValue = itemWidth * selectedIndex.toFloat(),
                animationSpec = tween(PomodoroMotion.Normal),
                label = "segmentIndicatorOffset",
            )

            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset(x = indicatorOffset)
                    .width(itemWidth)
                    .height(3.dp)
                    .padding(horizontal = 10.dp)
                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(PomodoroRadius.Pill)),
            )

            Row(modifier = Modifier.fillMaxSize()) {
                options.forEach { option ->
                    val selected = option.value == selectedValue
                    val content by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = tween(PomodoroMotion.Normal),
                        label = "segmentContent",
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clickable { onSelected(option.value) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(option.label, style = MaterialTheme.typography.labelLarge, color = content)
                    }
                }
            }
        }
    }
}

@Composable
fun PwaButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = true,
    height: Dp = PomodoroSpacing.ControlHeight,
    containerColor: Color? = null,
    contentColor: Color? = null,
    borderColor: Color? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) PomodoroMotion.PressScale else 1f,
        animationSpec = tween(PomodoroMotion.Fast),
        label = "buttonPress",
    )
    val shape = RoundedCornerShape(PomodoroRadius.Md)
    if (primary) {
        val resolvedContainer = containerColor ?: MaterialTheme.colorScheme.primary
        val resolvedContent = contentColor ?: MaterialTheme.colorScheme.onPrimary
        Button(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier
                .height(height)
                .scale(scale),
            shape = shape,
            interactionSource = interactionSource,
            colors = ButtonDefaults.buttonColors(
                containerColor = resolvedContainer,
                contentColor = resolvedContent,
                disabledContainerColor = resolvedContainer.copy(alpha = 0.3f),
                disabledContentColor = resolvedContent.copy(alpha = 0.8f),
            ),
        ) {
            Text(text, style = MaterialTheme.typography.titleSmall)
        }
    } else {
        val resolvedContent = contentColor ?: MaterialTheme.colorScheme.onSurface
        val resolvedBorder = borderColor ?: MaterialTheme.colorScheme.outline
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier
                .height(height)
                .scale(scale),
            shape = shape,
            border = BorderStroke(0.5.dp, resolvedBorder.copy(alpha = 0.6f)),
            interactionSource = interactionSource,
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = containerColor ?: Color.Transparent,
                contentColor = resolvedContent,
                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            ),
        ) {
            Text(text, style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
fun PwaIconButton(
    @DrawableRes icon: Int,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    size: Dp = PomodoroSpacing.IconButton,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) PomodoroMotion.PressScale else 1f,
        animationSpec = tween(PomodoroMotion.Fast),
        label = "iconPress",
    )
    Box(
        modifier = modifier
            .size(size)
            .scale(scale)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = contentDescription,
            tint = tint,
        )
    }
}

@Composable
fun ColorIndicator(
    color: Color,
    modifier: Modifier = Modifier,
    width: Dp = 4.dp,
    height: Dp = 18.dp,
) {
    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .background(color, RoundedCornerShape(2.dp)),
    )
}

@Composable
fun CategoryBadge(
    label: String?,
    color: Color,
    quiet: Boolean,
    modifier: Modifier = Modifier,
) {
    val empty = label == null
    val container = when {
        empty -> MaterialTheme.colorScheme.surfaceVariant
        quiet -> Color.Transparent
        else -> color.copy(alpha = 0.10f)
    }
    val content = when {
        empty -> MaterialTheme.colorScheme.onSurfaceVariant
        quiet -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> color
    }
    Surface(
        modifier = modifier,
        color = container,
        shape = RoundedCornerShape(PomodoroRadius.Pill),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (quiet && !empty) 0.dp else 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (!empty) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(content.copy(alpha = 0.8f), CircleShape),
                )
            }
            Text(
                label ?: "待选择任务",
                style = MaterialTheme.typography.labelLarge,
                color = content,
            )
        }
    }
}

@Composable
fun PwaTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    textAlign: TextAlign = TextAlign.Start,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val borderColor by animateColorAsState(
        targetValue = if (focused) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = tween(PomodoroMotion.Normal),
        label = "pwaTextFieldBorder",
    )
    val backgroundColor by animateColorAsState(
        targetValue = if (focused) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant,
        animationSpec = tween(PomodoroMotion.Normal),
        label = "pwaTextFieldBackground",
    )
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .then(if (singleLine) Modifier.height(48.dp) else Modifier.heightIn(min = 48.dp))
            .background(backgroundColor, RoundedCornerShape(PomodoroRadius.Md))
            .border(0.5.dp, borderColor.copy(alpha = 0.75f), RoundedCornerShape(PomodoroRadius.Md)),
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        textStyle = MaterialTheme.typography.bodyMedium.copy(
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = textAlign,
        ),
        keyboardOptions = keyboardOptions,
        visualTransformation = visualTransformation,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        interactionSource = interactionSource,
        decorationBox = { innerTextField ->
            Box(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = if (textAlign == TextAlign.Center) Alignment.Center else Alignment.CenterStart,
            ) {
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    Text(
                        placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                        textAlign = textAlign,
                    )
                }
                innerTextField()
            }
        },
    )
}

@Composable
fun PwaSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val trackColor by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.primary else Color(0x7394A3B8),
        animationSpec = tween(PomodoroMotion.Normal),
        label = "switchTrack",
    )
    val knobOffset by animateFloatAsState(
        targetValue = if (checked) 18f else 0f,
        animationSpec = tween(PomodoroMotion.Normal),
        label = "switchKnob",
    )
    Box(
        modifier = modifier
            .width(42.dp)
            .height(24.dp)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = { onCheckedChange(!checked) },
            )
            .background(trackColor, CircleShape)
            .padding(3.dp),
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .offset(x = knobOffset.dp)
                .background(Color.White, CircleShape),
        )
    }
}

@Composable
fun PwaModal(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 280.dp,
    horizontalAlignment: Alignment.Horizontal = Alignment.CenterHorizontally,
    verticalSpacing: Dp = 8.dp,
    contentPadding: Dp = 28.dp,
    dismissOnScrimClick: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = dismissOnScrimClick,
            dismissOnClickOutside = dismissOnScrimClick,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PomodoroColors.Scrim)
                .then(
                    if (dismissOnScrimClick) {
                        Modifier.clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() },
                            onClick = onDismiss,
                        )
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = modifier
                    .width(width)
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = {},
                    ),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(PomodoroRadius.Modal),
            ) {
                Column(
                    modifier = Modifier.padding(contentPadding),
                    horizontalAlignment = horizontalAlignment,
                    verticalArrangement = Arrangement.spacedBy(verticalSpacing),
                    content = content,
                )
            }
        }
    }
}

@Composable
fun <T> ThreeColumnGrid(
    items: List<T>,
    modifier: Modifier = Modifier,
    horizontalGap: Dp = 10.dp,
    verticalGap: Dp = 10.dp,
    itemContent: @Composable (T) -> Unit,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(verticalGap)) {
        items.chunked(3).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(horizontalGap),
            ) {
                rowItems.forEach { item ->
                    Box(modifier = Modifier.weight(1f)) {
                        itemContent(item)
                    }
                }
                repeat(3 - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
