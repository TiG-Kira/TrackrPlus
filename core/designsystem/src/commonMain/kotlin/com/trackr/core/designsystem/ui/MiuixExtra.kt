@file:Suppress("unused", "UNUSED_PARAMETER")

package com.trackr.core.designsystem.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.trackr.core.designsystem.theme.TrackrTheme
import top.yukonga.miuix.kmp.basic.FloatingActionButton as MiuixFloatingActionButton
import top.yukonga.miuix.kmp.basic.Slider as MiuixSlider
import top.yukonga.miuix.kmp.basic.Surface as MiuixSurface

@Composable
fun FloatingActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    containerColor: Color = TrackrTheme.colorScheme.primaryContainer,
    contentColor: Color = contentColorFor(containerColor).takeIf { it != Color.Unspecified } ?: TrackrTheme.colorScheme.onPrimaryContainer,
    content: @Composable () -> Unit,
) {
    MiuixSurface(
        onClick = onClick,
        modifier = modifier.size(56.dp),
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
        shadowElevation = 6.dp,
    ) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}

@Composable
fun ExtendedFloatingActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    containerColor: Color = TrackrTheme.colorScheme.primaryContainer,
    contentColor: Color = contentColorFor(containerColor).takeIf { it != Color.Unspecified } ?: TrackrTheme.colorScheme.onPrimaryContainer,
    icon: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    content: (@Composable RowScope.() -> Unit)? = null,
) {
    MiuixSurface(
        onClick = onClick,
        modifier = modifier,
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            icon?.invoke()
            text?.invoke()
            content?.invoke(this)
        }
    }
}

@Composable
fun SingleChoiceSegmentedButtonRow(
    modifier: Modifier = Modifier,
    space: Dp = 0.dp,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(space),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Immutable
data class SegmentedButtonColors(
    val containerColor: Color,
    val contentColor: Color,
    val borderColor: Color,
    val disabledContainerColor: Color = containerColor,
    val disabledContentColor: Color = contentColor.copy(alpha = 0.38f),
    val disabledBorderColor: Color = borderColor,
)

object SegmentedButtonDefaults {
    @Composable
    fun colors(
        activeContainerColor: Color = TrackrTheme.colorScheme.secondaryContainer,
        activeContentColor: Color = TrackrTheme.colorScheme.onSecondaryContainer,
        activeBorderColor: Color = TrackrTheme.colorScheme.secondary,
        inactiveContainerColor: Color = TrackrTheme.colorScheme.surface,
        inactiveContentColor: Color = TrackrTheme.colorScheme.onSurfaceVariant,
        inactiveBorderColor: Color = TrackrTheme.colorScheme.outline,
        disabledActiveContainerColor: Color = activeContainerColor.copy(alpha = 0.38f),
        disabledActiveContentColor: Color = activeContentColor.copy(alpha = 0.38f),
        disabledActiveBorderColor: Color = activeBorderColor.copy(alpha = 0.38f),
        disabledInactiveContainerColor: Color = inactiveContainerColor.copy(alpha = 0.38f),
        disabledInactiveContentColor: Color = inactiveContentColor.copy(alpha = 0.38f),
        disabledInactiveBorderColor: Color = inactiveBorderColor.copy(alpha = 0.38f),
    ): SegmentedButtonColors = SegmentedButtonColors(activeContainerColor, activeContentColor, activeBorderColor)
    fun itemShape(index: Int, count: Int): Shape = RoundedCornerShape(12.dp)
}

@Composable
fun SegmentedButton(
    selected: Boolean,
    onClick: () -> Unit,
    shape: Shape,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: SegmentedButtonColors = SegmentedButtonDefaults.colors(),
    border: androidx.compose.foundation.BorderStroke? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    icon: @Composable () -> Unit = {},
    label: @Composable () -> Unit,
) {
    val bg = if (selected) colors.containerColor else TrackrTheme.colorScheme.surface
    val fg = if (selected) colors.contentColor else TrackrTheme.colorScheme.onSurfaceVariant
    androidx.compose.runtime.CompositionLocalProvider(LocalContentColor provides fg) {
        Row(
            modifier = modifier
                .clip(shape)
                .background(bg)
                .clickable(enabled = enabled, onClick = onClick)
                .padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            icon()
            label()
        }
    }
}

@Composable
fun Slider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: Any? = null,
    interactionSource: Any? = null,
    track: (@Composable () -> Unit)? = null,
) {
    MiuixSlider(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        valueRange = valueRange,
        steps = steps,
        onValueChangeFinished = onValueChangeFinished,
    )
}
