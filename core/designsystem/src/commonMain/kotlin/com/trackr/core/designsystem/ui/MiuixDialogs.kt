@file:Suppress("unused", "UNUSED_PARAMETER")

package com.trackr.core.designsystem.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.trackr.core.designsystem.theme.TrackrTheme
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.basic.DropdownItem as MiuixDropdownItem
import top.yukonga.miuix.kmp.basic.SnackbarHost as MiuixSnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState as MiuixSnackbarHostState
import top.yukonga.miuix.kmp.basic.SnackbarDuration as MiuixSnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarResult as MiuixSnackbarResult
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField
import top.yukonga.miuix.kmp.basic.PullToRefreshState as MiuixPullToRefreshState
import top.yukonga.miuix.kmp.basic.rememberPullToRefreshState as miuixRememberPullToRefreshState

typealias PullToRefreshState = MiuixPullToRefreshState

enum class SnackbarDuration { Short, Long, Indefinite }
enum class SnackbarResult { Dismissed, ActionPerformed }

class SnackbarHostState {
    internal val miuix: MiuixSnackbarHostState = MiuixSnackbarHostState()

    suspend fun showSnackbar(
        message: String,
        actionLabel: String? = null,
        withDismissAction: Boolean = false,
        duration: SnackbarDuration = SnackbarDuration.Short,
    ): SnackbarResult {
        val d = when (duration) {
            SnackbarDuration.Short -> MiuixSnackbarDuration.Short
            SnackbarDuration.Long -> MiuixSnackbarDuration.Long
            SnackbarDuration.Indefinite -> MiuixSnackbarDuration.Indefinite
        }
        val r = miuix.showSnackbar(message = message, actionLabel = actionLabel, withDismissAction = withDismissAction, duration = d)
        return if (r == MiuixSnackbarResult.ActionPerformed) SnackbarResult.ActionPerformed else SnackbarResult.Dismissed
    }
}

@Composable
fun rememberPullToRefreshState(): MiuixPullToRefreshState = miuixRememberPullToRefreshState()

@Composable
fun SnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    MiuixSnackbarHost(state = hostState.miuix, modifier = modifier)
}

// ============================== TextField ==============================

@Composable
fun OutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = com.trackr.core.designsystem.ui.LocalTextStyle.current,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    prefix: (@Composable () -> Unit)? = null,
    suffix: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
    interactionSource: Any? = null,
    shape: Shape? = null,
    colors: Any? = null,
    testTag: String? = null,
    /** 直接套在内部输入框上的修饰符（外层 [modifier] 只管整个输入列）。长辈版用它保证可点击区域 ≥ 64dp。 */
    fieldModifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        if (label != null) {
            Box(modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)) {
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalContentColor provides if (isError) TrackrTheme.colorScheme.error else TrackrTheme.colorScheme.onSurfaceVariant,
                ) { label() }
            }
        }
        MiuixTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = fieldModifier
                .fillMaxWidth()
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
            enabled = enabled,
            readOnly = readOnly,
            label = "",
            textStyle = textStyle,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            singleLine = singleLine,
            maxLines = maxLines,
            minLines = minLines,
            visualTransformation = visualTransformation,
        )
        if (placeholder != null && value.isEmpty()) {
            Box(modifier = Modifier.padding(start = 16.dp, top = 2.dp)) { placeholder() }
        }
        if (supportingText != null) {
            Box(modifier = Modifier.padding(start = 16.dp, top = 4.dp)) { supportingText() }
        }
    }
}

@Composable
fun TextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = com.trackr.core.designsystem.ui.LocalTextStyle.current,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
    shape: Shape? = null,
    colors: Any? = null,
) = OutlinedTextField(
    value = value,
    onValueChange = onValueChange,
    modifier = modifier,
    enabled = enabled,
    readOnly = readOnly,
    textStyle = textStyle,
    label = label,
    placeholder = placeholder,
    leadingIcon = leadingIcon,
    trailingIcon = trailingIcon,
    supportingText = supportingText,
    isError = isError,
    keyboardOptions = keyboardOptions,
    keyboardActions = keyboardActions,
    singleLine = singleLine,
    maxLines = maxLines,
    minLines = minLines,
    shape = shape,
    colors = colors,
)

// ============================== Dialog ==============================

@Composable
fun AlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    containerColor: Color = TrackrTheme.colorScheme.surfaceContainerHigh,
    shape: Shape? = null,
    properties: Any? = null,
) {
    OverlayDialog(
        show = true,
        modifier = modifier,
        title = null,
        onDismissRequest = onDismissRequest,
        backgroundColor = containerColor,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (icon != null) icon()
            if (title != null) title()
            if (text != null) text()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (dismissButton != null) dismissButton()
                Spacer(Modifier.width(8.dp))
                confirmButton()
            }
        }
    }
}

// ============================== BottomSheet ==============================

enum class SheetValue { Hidden, Expanded, PartiallyExpanded }

@Stable
class SheetState internal constructor(initialValue: SheetValue) {
    var currentValue by mutableStateOf(initialValue)
        internal set
    var targetValue by mutableStateOf(initialValue)
        internal set
    val isVisible: Boolean get() = currentValue != SheetValue.Hidden
    suspend fun show() { currentValue = SheetValue.Expanded; targetValue = SheetValue.Expanded }
    suspend fun hide() { currentValue = SheetValue.Hidden; targetValue = SheetValue.Hidden }
    suspend fun expand() { show() }
    suspend fun partialExpand() { show() }
}

@Composable
fun rememberBottomSheetState(
    initialValue: SheetValue = SheetValue.Hidden,
    enabledValues: Set<SheetValue> = setOf(SheetValue.Hidden, SheetValue.Expanded),
): SheetState = remember { SheetState(initialValue) }

@Composable
fun rememberModalBottomSheetState(skipPartiallyExpanded: Boolean = false): SheetState =
    remember { SheetState(SheetValue.Hidden) }

@Immutable
class ModalBottomSheetProperties(val isFocusable: Boolean = true)

object BottomSheetDefaults {
    val ContainerColor: Color
        @Composable get() = TrackrTheme.colorScheme.surfaceContainerLow
    val Elevation: Dp = 0.dp
    val ScrimColor: Color
        @Composable get() = Color.Black.copy(alpha = 0.32f)
    val sheetMaxWidth: Dp = 640.dp

    @Composable
    fun DragHandle() {
        Box(
            modifier = Modifier
                .padding(top = 8.dp, bottom = 4.dp)
                .size(width = 36.dp, height = 4.dp)
                .background(TrackrTheme.colorScheme.outlineVariant, CircleShape),
        )
    }
}

@Composable
fun ModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(),
    shape: Shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    containerColor: Color = TrackrTheme.colorScheme.surfaceContainerLow,
    contentColor: Color = contentColorFor(containerColor).takeIf { it != Color.Unspecified } ?: TrackrTheme.colorScheme.onSurface,
    tonalElevation: Dp = 0.dp,
    scrimColor: Color = Color.Black.copy(alpha = 0.32f),
    // null = 用 miuix overlay 自带的居中手柄；自定义手柄会在 Column 里左对齐，
    // 表现为弹窗左上角多出一条横线（与居中手柄重复）
    dragHandle: (@Composable () -> Unit)? = null,
    contentWindowInsets: Any? = null,
    properties: ModalBottomSheetProperties = ModalBottomSheetProperties(),
    content: @Composable ColumnScope.() -> Unit,
) {
    androidx.compose.runtime.CompositionLocalProvider(LocalContentColor provides contentColor) {
        OverlayBottomSheet(
            show = true,
            modifier = modifier,
            onDismissRequest = onDismissRequest,
            backgroundColor = containerColor,
            cornerRadius = 24.dp,
        ) {
            if (dragHandle != null) dragHandle()
            Column(content = content)
        }
    }
}

// ============================== DropdownMenu ==============================

@Composable
fun DropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: androidx.compose.ui.unit.DpOffset = androidx.compose.ui.unit.DpOffset.Zero,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!expanded) return
    Popup(
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = true),
    ) {
        Column(
            modifier = modifier
                .clip(RoundedCornerShape(16.dp))
                .background(TrackrTheme.colorScheme.surfaceContainer)
                .padding(vertical = 4.dp),
            content = content,
        )
    }
}

@Composable
fun DropdownMenuItem(
    text: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    colors: Any? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    interactionSource: Any? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (leadingIcon != null) leadingIcon()
        Box(Modifier.weight(1f)) { text() }
        if (trailingIcon != null) trailingIcon()
    }
}

// ============================== Chips ==============================

@Immutable
data class ChipColors(
    val containerColor: Color,
    val labelColor: Color,
    val iconColor: Color,
    val disabledContainerColor: Color = containerColor,
    val disabledLabelColor: Color = labelColor,
    val disabledIconColor: Color = iconColor,
)

object FilterChipDefaults {
    @Composable
    fun filterChipColors(
        containerColor: Color = TrackrTheme.colorScheme.surfaceContainerHigh,
        labelColor: Color = TrackrTheme.colorScheme.onSurfaceVariant,
        iconColor: Color = labelColor,
        disabledContainerColor: Color = containerColor,
        disabledLabelColor: Color = labelColor.copy(alpha = 0.38f),
        disabledLeadingIconColor: Color = iconColor.copy(alpha = 0.38f),
        disabledTrailingIconColor: Color = iconColor.copy(alpha = 0.38f),
        selectedContainerColor: Color = TrackrTheme.colorScheme.secondaryContainer,
        disabledSelectedContainerColor: Color = selectedContainerColor.copy(alpha = 0.38f),
        selectedLabelColor: Color = TrackrTheme.colorScheme.onSecondaryContainer,
        selectedLeadingIconColor: Color = selectedLabelColor,
        selectedTrailingIconColor: Color = selectedLabelColor,
    ): ChipColors = ChipColors(containerColor, labelColor, iconColor, disabledContainerColor, disabledLabelColor, iconColor)
    val height: Dp = 32.dp
    val shape: Shape = CircleShape
    @Composable fun filterChipBorder(enabled: Boolean, selected: Boolean): BorderStroke = BorderStroke(1.dp, TrackrTheme.colorScheme.outlineVariant)
}

@Composable
fun FilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    shape: Shape = CircleShape,
    colors: ChipColors = FilterChipDefaults.filterChipColors(),
    border: BorderStroke? = null,
    elevation: Dp? = null,
    interactionSource: Any? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
) {
    val bg = if (selected) TrackrTheme.colorScheme.secondaryContainer else colors.containerColor
    val fg = if (selected) TrackrTheme.colorScheme.onSecondaryContainer else colors.labelColor
    androidx.compose.runtime.CompositionLocalProvider(LocalContentColor provides fg) {
        Row(
            modifier = modifier
                .clip(shape)
                .background(bg)
                .clickable(enabled = enabled, onClick = onClick)
                .padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (leadingIcon != null) leadingIcon()
            label()
            if (trailingIcon != null) trailingIcon()
        }
    }
}

@Composable
fun InputChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selectedIcon: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    avatar: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    shape: Shape = RoundedCornerShape(8.dp),
    colors: ChipColors = FilterChipDefaults.filterChipColors(),
    border: BorderStroke? = null,
    colors2: Any? = null,
    elevation: Dp? = null,
    interactionSource: Any? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
) = FilterChip(
    selected = selected,
    onClick = onClick,
    label = label,
    modifier = modifier,
    enabled = enabled,
    leadingIcon = avatar ?: selectedIcon ?: leadingIcon,
    trailingIcon = trailingIcon,
    shape = shape,
    colors = colors,
    border = border,
    contentPadding = contentPadding,
)

// ============================== ListItem ==============================

@Immutable
data class ListItemColors(
    val containerColor: Color,
    val headlineColor: Color,
    val supportingColor: Color,
    val overlineColor: Color,
    val leadingIconColor: Color,
    val trailingIconColor: Color,
)

object ListItemDefaults {
    @Composable
    fun colors(
        containerColor: Color = TrackrTheme.colorScheme.surface,
        headlineColor: Color = TrackrTheme.colorScheme.onSurface,
        supportingColor: Color = TrackrTheme.colorScheme.onSurfaceVariant,
        overlineColor: Color = TrackrTheme.colorScheme.onSurfaceVariant,
        leadingIconColor: Color = TrackrTheme.colorScheme.onSurfaceVariant,
        trailingIconColor: Color = TrackrTheme.colorScheme.onSurfaceVariant,
        disabledHeadlineColor: Color = headlineColor.copy(alpha = 0.38f),
        disabledSupportingColor: Color = supportingColor.copy(alpha = 0.38f),
    ) = ListItemColors(containerColor, headlineColor, supportingColor, overlineColor, leadingIconColor, trailingIconColor)
}

@Composable
fun ListItem(
    modifier: Modifier = Modifier,
    overlineContent: (@Composable () -> Unit)? = null,
    supportingContent: (@Composable () -> Unit)? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    colors: ListItemColors = ListItemDefaults.colors(),
    tonalElevation: Dp = 0.dp,
    shadowElevation: Dp = 0.dp,
    onClick: (() -> Unit)? = null,
    headlineContent: @Composable () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.containerColor)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (leadingContent != null) leadingContent()
        Column(Modifier.weight(1f)) {
            if (overlineContent != null) {
                androidx.compose.runtime.CompositionLocalProvider(LocalContentColor provides colors.overlineColor) { overlineContent() }
            }
            androidx.compose.runtime.CompositionLocalProvider(LocalContentColor provides colors.headlineColor) { headlineContent() }
            if (supportingContent != null) {
                androidx.compose.runtime.CompositionLocalProvider(LocalContentColor provides colors.supportingColor) { supportingContent() }
            }
        }
        if (trailingContent != null) trailingContent()
    }
}

// ============================== Tabs ==============================

@Composable
fun TabRow(
    selectedTabIndex: Int,
    modifier: Modifier = Modifier,
    containerColor: Color = TrackrTheme.colorScheme.surface,
    contentColor: Color = contentColorFor(containerColor).takeIf { it != Color.Unspecified } ?: TrackrTheme.colorScheme.onSurface,
    indicator: @Composable () -> Unit = {},
    divider: @Composable () -> Unit = {},
    tabs: @Composable () -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth().background(containerColor)) {
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) { tabs() }
        divider()
    }
}

@Composable
fun PrimaryTabRow(
    selectedTabIndex: Int,
    modifier: Modifier = Modifier,
    containerColor: Color = TrackrTheme.colorScheme.surface,
    contentColor: Color = contentColorFor(containerColor).takeIf { it != Color.Unspecified } ?: TrackrTheme.colorScheme.onSurface,
    indicator: @Composable () -> Unit = {},
    divider: @Composable () -> Unit = {},
    tabs: @Composable () -> Unit,
) = TabRow(selectedTabIndex, modifier, containerColor, contentColor, indicator, divider, tabs)

@Composable
fun Tab(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: (@Composable () -> Unit)? = null,
    selectedContentColor: Color = TrackrTheme.colorScheme.primary,
    unselectedContentColor: Color = TrackrTheme.colorScheme.onSurfaceVariant,
    text: (@Composable () -> Unit)? = null,
) {
    val color = if (selected) selectedContentColor else unselectedContentColor
    Box(
        modifier = modifier
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.runtime.CompositionLocalProvider(LocalContentColor provides color) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (icon != null) icon()
                if (text != null) text()
            }
        }
    }
}

// ============================== TimePicker ==============================

@Stable
class TimePickerState(initialHour: Int, initialMinute: Int, val is24Hour: Boolean) {
    var hour by mutableIntStateOf(initialHour)
    var minute by mutableIntStateOf(initialMinute)
}

@Composable
fun rememberTimePickerState(initialHour: Int = 0, initialMinute: Int = 0, is24Hour: Boolean = true): TimePickerState =
    remember { TimePickerState(initialHour, initialMinute, is24Hour) }

@Composable
fun TimePicker(state: TimePickerState, modifier: Modifier = Modifier, colors: Any? = null, layoutType: Any? = null) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MiuixTextField(
            value = state.hour.toString().padStart(2, '0'),
            onValueChange = { text ->
                text.filter { it.isDigit() }.take(2).toIntOrNull()?.let { state.hour = it.coerceIn(0, 23) }
            },
            modifier = Modifier.weight(1f),
            label = "时",
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
        )
        MiuixTextField(
            value = state.minute.toString().padStart(2, '0'),
            onValueChange = { text ->
                text.filter { it.isDigit() }.take(2).toIntOrNull()?.let { state.minute = it.coerceIn(0, 59) }
            },
            modifier = Modifier.weight(1f),
            label = "分",
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
        )
    }
}
