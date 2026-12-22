@file:Suppress("unused", "UNUSED_PARAMETER")

package com.trackr.core.designsystem.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Button as MiuixButton
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.Checkbox as MiuixCheckbox
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator as MiuixCircularProgressIndicator
import top.yukonga.miuix.kmp.basic.HorizontalDivider as MiuixHorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator as MiuixLinearProgressIndicator
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior as miuixScrollBehavior
import top.yukonga.miuix.kmp.basic.RadioButton as MiuixRadioButton
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.basic.ScrollBehavior as MiuixScrollBehaviorInterface
import top.yukonga.miuix.kmp.basic.Surface as MiuixSurface
import top.yukonga.miuix.kmp.basic.Switch as MiuixSwitch
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField
import top.yukonga.miuix.kmp.basic.PullToRefreshState as MiuixPullToRefreshState
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.trackr.core.designsystem.theme.TrackrTheme

val LocalContentColor = staticCompositionLocalOf { Color(0xFF15181D) }

/** 亮底上的黑图标 token（与 [LocalContentColor] 默认值同源）。 */
private val ContentColorDarkToken = Color(0xFF15181D)

/** 暗底上的白图标 token。 */
private val ContentColorLightToken = Color.White

/** 当前文本默认样式（由主题提供 bodyLarge）。 */
val LocalTextStyle = staticCompositionLocalOf { TextStyle.Default }

/** 最小触控尺寸（标准 48dp / 长辈版 64dp）。 */
val LocalMinimumInteractiveComponentSize = staticCompositionLocalOf { 48.dp }

fun Modifier.minimumInteractiveComponentSize(): Modifier = this

@Composable
fun contentColorFor(backgroundColor: Color): Color {
    val scheme = TrackrTheme.colorScheme
    return when (backgroundColor) {
        scheme.primary -> scheme.onPrimary
        scheme.primaryContainer -> scheme.onPrimaryContainer
        scheme.secondary -> scheme.onSecondary
        scheme.secondaryContainer -> scheme.onSecondaryContainer
        scheme.tertiary -> scheme.onTertiary
        scheme.tertiaryContainer -> scheme.onTertiaryContainer
        scheme.surface -> scheme.onSurface
        scheme.surfaceVariant -> scheme.onSurfaceVariant
        scheme.surfaceContainer -> scheme.onSurface
        scheme.surfaceContainerHigh -> scheme.onSurface
        scheme.surfaceContainerHighest -> scheme.onSurface
        scheme.surfaceContainerLow -> scheme.onSurface
        scheme.surfaceContainerLowest -> scheme.onSurface
        scheme.background -> scheme.onBackground
        scheme.error -> scheme.onError
        scheme.errorContainer -> scheme.onErrorContainer
        scheme.inverseSurface -> scheme.inverseOnSurface
        else -> Color.Unspecified
    }
}

// ============================== Text / Icon ==============================

@Composable
fun Text(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    onTextLayout: ((androidx.compose.ui.text.TextLayoutResult) -> Unit)? = null,
    style: TextStyle = LocalTextStyle.current,
) {
    MiuixText(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontStyle = fontStyle,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        letterSpacing = letterSpacing,
        textDecoration = textDecoration,
        textAlign = textAlign,
        lineHeight = lineHeight,
        overflow = overflow,
        softWrap = softWrap,
        maxLines = maxLines,
        minLines = minLines,
        onTextLayout = onTextLayout ?: {},
        style = style,
    )
}

@Composable
fun Text(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    onTextLayout: ((androidx.compose.ui.text.TextLayoutResult) -> Unit)? = null,
    style: TextStyle = LocalTextStyle.current,
) {
    MiuixText(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontStyle = fontStyle,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        letterSpacing = letterSpacing,
        textDecoration = textDecoration,
        textAlign = textAlign,
        lineHeight = lineHeight,
        overflow = overflow,
        softWrap = softWrap,
        maxLines = maxLines,
        minLines = minLines,
        onTextLayout = onTextLayout ?: {},
        style = style,
    )
}

@Composable
fun Icon(
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) = MiuixIcon(imageVector = imageVector, contentDescription = contentDescription, modifier = modifier, tint = tint)

@Composable
fun Icon(
    bitmap: ImageBitmap,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) = MiuixIcon(bitmap = bitmap, contentDescription = contentDescription, modifier = modifier, tint = tint)

@Composable
fun Icon(
    painter: Painter,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) = MiuixIcon(painter = painter, contentDescription = contentDescription, modifier = modifier, tint = tint)

// ============================== Surface / Card ==============================

@Composable
fun Surface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    color: Color = TrackrTheme.colorScheme.surface,
    contentColor: Color = contentColorFor(color).takeIf { it != Color.Unspecified } ?: TrackrTheme.colorScheme.onSurface,
    tonalElevation: Dp = 0.dp,
    shadowElevation: Dp = 0.dp,
    border: BorderStroke? = null,
    content: @Composable () -> Unit,
) {
    MiuixSurface(
        modifier = modifier,
        shape = shape,
        color = color,
        contentColor = contentColor,
        border = border,
        shadowElevation = shadowElevation,
        content = content,
    )
}

@Composable
fun Surface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(16.dp),
    color: Color = TrackrTheme.colorScheme.surface,
    contentColor: Color = contentColorFor(color).takeIf { it != Color.Unspecified } ?: TrackrTheme.colorScheme.onSurface,
    tonalElevation: Dp = 0.dp,
    shadowElevation: Dp = 0.dp,
    border: BorderStroke? = null,
    interactionSource: androidx.compose.foundation.interaction.MutableInteractionSource? = null,
    content: @Composable () -> Unit,
) {
    MiuixSurface(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = shape,
        color = color,
        contentColor = contentColor,
        border = border,
        shadowElevation = shadowElevation,
        interactionSource = interactionSource,
        content = content,
    )
}

@Immutable
data class CardColors(val containerColor: Color, val contentColor: Color, val disabledContainerColor: Color = containerColor, val disabledContentColor: Color = contentColor)

object CardDefaults {
    @Composable
    fun cardColors(
        containerColor: Color = TrackrTheme.colorScheme.surfaceContainerLow,
        contentColor: Color = contentColorFor(containerColor).takeIf { it != Color.Unspecified } ?: TrackrTheme.colorScheme.onSurface,
        disabledContainerColor: Color = containerColor,
        disabledContentColor: Color = contentColor,
    ): CardColors = CardColors(containerColor, contentColor, disabledContainerColor, disabledContentColor)

    @Composable
    fun outlinedCardColors(
        containerColor: Color = TrackrTheme.colorScheme.surface,
        contentColor: Color = contentColorFor(containerColor).takeIf { it != Color.Unspecified } ?: TrackrTheme.colorScheme.onSurface,
        disabledContainerColor: Color = containerColor,
        disabledContentColor: Color = contentColor,
    ): CardColors = CardColors(containerColor, contentColor, disabledContainerColor, disabledContentColor)

    fun cardElevation(
        defaultElevation: Dp = 0.dp,
        pressedElevation: Dp = 0.dp,
        focusedElevation: Dp = 0.dp,
        hoveredElevation: Dp = 0.dp,
        draggedElevation: Dp = 0.dp,
        disabledElevation: Dp = 0.dp,
    ): Dp = defaultElevation
}

@Composable
fun Card(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    colors: CardColors = CardDefaults.cardColors(),
    elevation: Dp = 0.dp,
    border: BorderStroke? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val surfaceModifier = modifier.clip(shape).then(if (border != null) Modifier.border(border, shape) else Modifier)
    if (onClick != null) {
        MiuixSurface(
            onClick = onClick,
            modifier = surfaceModifier,
            shape = shape,
            color = colors.containerColor,
            contentColor = colors.contentColor,
            shadowElevation = elevation,
        ) {
            Column(content = content)
        }
    } else {
        MiuixSurface(
            modifier = surfaceModifier,
            shape = shape,
            color = colors.containerColor,
            contentColor = colors.contentColor,
            shadowElevation = elevation,
        ) {
            Column(content = content)
        }
    }
}

@Composable
fun OutlinedCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    colors: CardColors = CardDefaults.outlinedCardColors(),
    elevation: Dp = 0.dp,
    border: BorderStroke = BorderStroke(1.dp, TrackrTheme.colorScheme.outlineVariant),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) = Card(modifier = modifier, shape = shape, colors = colors, elevation = elevation, border = border, onClick = onClick, content = content)

// ============================== Button 家族 ==============================

@Immutable
data class ButtonColors(
    val containerColor: Color,
    val contentColor: Color,
    val disabledContainerColor: Color = containerColor,
    val disabledContentColor: Color = contentColor,
)

object ButtonDefaults {
    val CornerRadius: Dp = 16.dp
    val MinWidth: Dp = 58.dp
    val MinHeight: Dp = 40.dp
    val InsideMargin: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 13.dp)

    @Composable
    fun buttonColors(
        containerColor: Color = TrackrTheme.colorScheme.primary,
        contentColor: Color = contentColorFor(containerColor).takeIf { it != Color.Unspecified } ?: TrackrTheme.colorScheme.onPrimary,
        disabledContainerColor: Color = TrackrTheme.colorScheme.onSurface.copy(alpha = 0.12f),
        disabledContentColor: Color = TrackrTheme.colorScheme.onSurface.copy(alpha = 0.38f),
    ): ButtonColors = ButtonColors(containerColor, contentColor, disabledContainerColor, disabledContentColor)

    @Composable
    fun textButtonColors(
        containerColor: Color = Color.Transparent,
        contentColor: Color = TrackrTheme.colorScheme.primary,
        disabledContainerColor: Color = Color.Transparent,
        disabledContentColor: Color = TrackrTheme.colorScheme.onSurface.copy(alpha = 0.38f),
    ): ButtonColors = ButtonColors(containerColor, contentColor, disabledContainerColor, disabledContentColor)

    @Composable
    fun outlinedButtonColors(
        containerColor: Color = Color.Transparent,
        contentColor: Color = TrackrTheme.colorScheme.primary,
        disabledContainerColor: Color = Color.Transparent,
        disabledContentColor: Color = TrackrTheme.colorScheme.onSurface.copy(alpha = 0.38f),
    ): ButtonColors = ButtonColors(containerColor, contentColor, disabledContainerColor, disabledContentColor)

    @Composable
    fun filledTonalButtonColors(
        containerColor: Color = TrackrTheme.colorScheme.secondaryContainer,
        contentColor: Color = contentColorFor(containerColor).takeIf { it != Color.Unspecified } ?: TrackrTheme.colorScheme.onSecondaryContainer,
        disabledContainerColor: Color = TrackrTheme.colorScheme.onSurface.copy(alpha = 0.12f),
        disabledContentColor: Color = TrackrTheme.colorScheme.onSurface.copy(alpha = 0.38f),
    ): ButtonColors = ButtonColors(containerColor, contentColor, disabledContainerColor, disabledContentColor)
}

@Composable
private fun MiuixButtonFromColors(
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    colors: ButtonColors,
    contentPadding: PaddingValues?,
    cornerRadius: Dp,
    content: @Composable RowScope.() -> Unit,
) {
    val miuixColors = MiuixButtonDefaults.buttonColors(
        color = colors.containerColor,
        contentColor = colors.contentColor,
        disabledColor = colors.disabledContainerColor,
        disabledContentColor = colors.disabledContentColor,
    )
    // miuix Button 只向 miuix 自己的 LocalContentColor 提供内容色，本包的 Icon/Text 读的是
    // 上面的自定义 LocalContentColor —— 不补一层提供的话，按钮内 Icon 的 tint 会落到深色默认值
    // （蓝底白字按钮里出现黑图标）。
    CompositionLocalProvider(LocalContentColor provides if (enabled) colors.contentColor else colors.disabledContentColor) {
        MiuixButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            cornerRadius = cornerRadius,
            colors = miuixColors,
            insideMargin = contentPadding ?: MiuixButtonDefaults.InsideMargin,
            content = content,
        )
    }
}

@Composable
fun Button(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape? = null,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    contentPadding: PaddingValues? = null,
    border: BorderStroke? = null,
    content: @Composable RowScope.() -> Unit,
) = MiuixButtonFromColors(onClick, modifier, enabled, colors, contentPadding, 16.dp, content)

@Composable
fun TextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape? = null,
    colors: ButtonColors = ButtonDefaults.textButtonColors(),
    contentPadding: PaddingValues? = null,
    content: @Composable RowScope.() -> Unit,
) = MiuixButtonFromColors(onClick, modifier, enabled, colors, contentPadding, 16.dp, content)

@Composable
fun TextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape? = null,
    colors: ButtonColors = ButtonDefaults.textButtonColors(),
    contentPadding: PaddingValues? = null,
    content: @Composable RowScope.() -> Unit,
) = MiuixButtonFromColors(onClick, modifier, enabled, colors, contentPadding, 16.dp, content)

@Composable
fun OutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape? = null,
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(),
    contentPadding: PaddingValues? = null,
    border: BorderStroke? = null,
    content: @Composable RowScope.() -> Unit,
) {
    // 修饰符直接套在 miuix 按钮上（不套外层 Box）：长辈版等场景把 heightIn(min=64dp)/fillMaxWidth
    // 放在 modifier 上，可点击的语义节点是按钮本身，套 Box 会让尺寸约束到不了按钮（LazyColumn
    // 里高度不受限时 fillMaxSize 也救不回来）。
    MiuixButtonFromColors(onClick, modifier, enabled, colors, contentPadding, 16.dp, content)
}

@Composable
fun FilledTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape? = null,
    colors: ButtonColors = ButtonDefaults.filledTonalButtonColors(),
    contentPadding: PaddingValues? = null,
    border: BorderStroke? = null,
    content: @Composable RowScope.() -> Unit,
) = MiuixButtonFromColors(onClick, modifier, enabled, colors, contentPadding, 16.dp, content)

@Composable
fun IconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape? = null,
    content: @Composable () -> Unit,
) = MiuixIconButton(onClick = onClick, modifier = modifier, enabled = enabled, content = content)

@Composable
fun FilledTonalIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape? = null,
    content: @Composable () -> Unit,
) {
    val container = TrackrTheme.colorScheme.secondaryContainer
    // 图标随底色亮度取黑/白：miuix 的 onSecondaryContainer 在浅色下是中灰（tone 68），
    // 落在浅灰底上几乎不可见（用户反馈「跟随亮按色显示黑/白色」），改按容器亮度硬判定
    val fg = if (container.luminance() > 0.5f) ContentColorDarkToken else ContentColorLightToken
    // 同 Button：miuix IconButton 不提供本包 LocalContentColor，图标 tint 会落到深色默认值
    CompositionLocalProvider(LocalContentColor provides fg) {
        MiuixIconButton(onClick = onClick, modifier = modifier, enabled = enabled, backgroundColor = container, content = content)
    }
}

// ============================== Divider / Progress ==============================

@Composable
fun HorizontalDivider(
    modifier: Modifier = Modifier,
    thickness: Dp = 1.dp,
    color: Color = TrackrTheme.colorScheme.outlineVariant,
) = MiuixHorizontalDivider(modifier = modifier, thickness = thickness, color = color)

@Composable
fun VerticalDivider(
    modifier: Modifier = Modifier,
    thickness: Dp = 1.dp,
    color: Color = TrackrTheme.colorScheme.outlineVariant,
) {
    Box(modifier = modifier.size(width = thickness, height = 24.dp).background(color))
}

@Composable
fun CircularProgressIndicator(
    modifier: Modifier = Modifier,
    color: Color = TrackrTheme.colorScheme.primary,
    strokeWidth: Dp = 4.dp,
    trackColor: Color = Color.Transparent,
    strokeCap: Any? = null,
) {
    MiuixCircularProgressIndicator(modifier = modifier, progress = null)
}

@Composable
fun LinearProgressIndicator(
    modifier: Modifier = Modifier,
    color: Color = TrackrTheme.colorScheme.primary,
    trackColor: Color = TrackrTheme.colorScheme.surfaceVariant,
    strokeCap: Any? = null,
) {
    MiuixLinearProgressIndicator(modifier = modifier)
}

@Composable
fun LinearProgressIndicator(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    color: Color = TrackrTheme.colorScheme.primary,
    trackColor: Color = TrackrTheme.colorScheme.surfaceVariant,
    strokeCap: Any? = null,
) {
    MiuixLinearProgressIndicator(progress = progress, modifier = modifier)
}

// ============================== Checkbox / RadioButton / Switch ==============================

@Composable
fun Checkbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: Any? = null,
) {
    MiuixCheckbox(
        state = if (checked) androidx.compose.ui.state.ToggleableState.On else androidx.compose.ui.state.ToggleableState.Off,
        onClick = onCheckedChange?.let { { it(!checked) } },
        modifier = modifier,
        enabled = enabled,
    )
}

@Composable
fun Checkbox(
    state: androidx.compose.ui.state.ToggleableState,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: Any? = null,
) {
    MiuixCheckbox(state = state, onClick = onClick, modifier = modifier, enabled = enabled)
}

@Composable
fun RadioButton(
    selected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: Any? = null,
) {
    MiuixRadioButton(selected = selected, onClick = onClick, modifier = modifier, enabled = enabled)
}

@Composable
fun Switch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    thumbContent: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    colors: Any? = null,
) {
    MiuixSwitch(checked = checked, onCheckedChange = onCheckedChange, modifier = modifier, enabled = enabled)
}

// ============================== Scaffold ==============================

enum class FabPosition { Start, Center, End, EndOverlay, CenterOverlay }

@Composable
fun Scaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    floatingActionButtonPosition: FabPosition = FabPosition.End,
    // miuix 语义：background 是窗口色（纯白/纯黑），surface 才是 miuix 页面的默认底色
    // （miuix Scaffold 自身的 containerColor 默认就是 surface）。用 background 会让白底
    // 控件（白圆钮、白底栏）融进页面 → 底栏看起来消失。
    containerColor: Color = TrackrTheme.colorScheme.surface,
    contentColor: Color = contentColorFor(containerColor).takeIf { it != Color.Unspecified } ?: TrackrTheme.colorScheme.onSurface,
    contentWindowInsets: androidx.compose.foundation.layout.WindowInsets = androidx.compose.foundation.layout.WindowInsets.systemBars,
    /** 当前页是否允许根底栏 scrim 采样本页内容层做渐进纹理模糊；全屏原生地图页须置 false。 */
    allowBottomScrimTextureBlur: Boolean = true,
    /** 是否为根容器 Scaffold：其整树层只作无页面层时的兜底，不参与页面层采样竞争（防返回错位）。 */
    isRootBackdropContainer: Boolean = false,
    content: @Composable (PaddingValues) -> Unit,
) {
    val miuixFabPosition = when (floatingActionButtonPosition) {
        FabPosition.Start -> top.yukonga.miuix.kmp.basic.FabPosition.Start
        FabPosition.Center -> top.yukonga.miuix.kmp.basic.FabPosition.Center
        FabPosition.EndOverlay -> top.yukonga.miuix.kmp.basic.FabPosition.EndOverlay
        else -> top.yukonga.miuix.kmp.basic.FabPosition.End
    }
    // 页级玻璃取景层（Kiba 同款结构）：内容槽挂 layerBackdrop，顶栏槽采样同一层。
    //
    // 作用域要点：provider 必须包在 MiuixScaffold **外面**。topBar 与 content 是
    // ScaffoldLayout 里的两个兄弟槽，CompositionLocal 不跨兄弟槽传播——provider 写在
    // content 内部时顶栏只能读到 default(null)，玻璃按钮便回落到实色 fill、顶栏底带
    // 也失去采样变成实色渐变带（用户反馈「按钮底板丢了，还是实体底栏」的根因）。
    //
    // 层只记录内容槽的绘制，顶栏在槽外 → 顶栏玻璃按钮采样时不会包含自身子树，
    // 无自采样递归（HyperOS RenderThread 栈溢出）。
    //
    // 底色必须铺在**层内**：Modifier 链上 .background 写在 .layerBackdrop 左边时属于层外，
    // 不会进入取景层，玻璃柔光就没有不透明底可采（用户反馈「页面需要铺一层底色才能正常
    // 显示，否则有柔光渲染问题」）。这里用官方 rememberLayerBackdrop(backgroundColor)
    // 直接把主题底色铺进取景层，再在层内补一层 containerColor，采样到的就是页面真实底色。
    val pageBaseColor = if (containerColor.alpha > 0f) containerColor else TrackrTheme.colorScheme.surface
    val glassBackdrop = rememberLayerBackdrop(backgroundColor = pageBaseColor)
    val backdropHolder = LocalPageGlassBackdropState.current
    val backdropOwner = remember { Any() }
    // key 必须包含 glassBackdrop：rememberLayerBackdrop 会随 rememberGraphicsResourceGeneration()
    // 重建（图形资源重置时），旧 LayerBackdrop 的 layerCoordinates 会失效、采样到空内容，
    // 导致底栏底板与圆钮「偶现消失」。仅监听 backdropHolder 时注册表会一直留着失效旧对象，
    // 而顶栏走 LocalTopBarGlassBackdrop 拿到的是新对象——所以只有底栏消失、顶栏正常。
    DisposableEffect(backdropHolder, glassBackdrop, allowBottomScrimTextureBlur, isRootBackdropContainer) {
        backdropHolder?.put(
            owner = backdropOwner,
            backdrop = glassBackdrop,
            allowScrimTextureBlur = allowBottomScrimTextureBlur,
            isRoot = isRootBackdropContainer,
        )
        onDispose { backdropHolder?.remove(backdropOwner) }
    }
    // content 里不能再读到本层的取景源：本层的 layerBackdrop 正包着 content，若 content 内的
    // 玻璃控件采样本层就会形成 RenderNode 投影环（RenderThread 栈溢出原生 SIGSEGV）。
    // 普通页面的顶栏 / 底栏槽都在内容层外，仍分别读本层与根注册表；只有 content 子树拿到
    // 排除本层（及祖先内容层）的过滤视图，未来往 content 里加玻璃控件也只会安全回落。
    val contentBackdropHolder = remember(backdropHolder, backdropOwner) {
        backdropHolder?.forDescendants(backdropOwner)
    }
    CompositionLocalProvider(LocalTopBarGlassBackdrop provides glassBackdrop) {
        MiuixScaffold(
            modifier = modifier,
            topBar = topBar,
            bottomBar = bottomBar,
            snackbarHost = snackbarHost,
            floatingActionButton = floatingActionButton,
            floatingActionButtonPosition = miuixFabPosition,
            containerColor = containerColor,
            contentWindowInsets = contentWindowInsets,
            content = { innerPadding ->
                // 底色铺在层内（.layerBackdrop 在左、.background 在右）：底色进入取景层，
                // 顶栏/底栏玻璃采样到的才是页面真实底色，柔光渲染才有不透明底可依。
                Box(
                    Modifier
                        .fillMaxSize()
                        .layerBackdrop(glassBackdrop)
                        .background(containerColor)
                ) {
                    // LocalTopBarGlassBackdrop 在 content 子树里清空：页面自己的 Scaffold 会重新
                    // provide 自己那层给 topBar；没有包 Scaffold 的顶栏拿不到「含自己的根层」，
                    // 只会走 miuix 无 backdrop 的安全底板，不再可能自采样。
                    CompositionLocalProvider(
                        LocalPageGlassBackdropState provides contentBackdropHolder,
                        LocalTopBarGlassBackdrop provides null,
                    ) {
                        content(innerPadding)
                    }
                }
            },
        )
    }
}

// ============================== TopAppBar ==============================

@Immutable
data class TopAppBarColors(
    val containerColor: Color,
    val scrolledContainerColor: Color,
    val navigationIconContentColor: Color,
    val titleContentColor: Color,
    val actionIconContentColor: Color,
)

class TopAppBarScrollBehavior internal constructor(internal val miuix: MiuixScrollBehaviorInterface) {
    val state: top.yukonga.miuix.kmp.basic.TopAppBarState get() = miuix.state
    val isPinned: Boolean get() = miuix.isPinned
    val nestedScrollConnection: NestedScrollConnection get() = miuix.nestedScrollConnection

    /** miuix 原生 ScrollBehavior（玻璃顶栏 / miuix PullToRefresh 托管折叠用）。 */
    val miuixBehavior: top.yukonga.miuix.kmp.basic.ScrollBehavior get() = miuix
}

object TopAppBarDefaults {
    @Composable
    fun topAppBarColors(
        containerColor: Color = TrackrTheme.colorScheme.surface,
        scrolledContainerColor: Color = TrackrTheme.colorScheme.surfaceContainer,
        navigationIconContentColor: Color = TrackrTheme.colorScheme.onSurface,
        titleContentColor: Color = TrackrTheme.colorScheme.onSurface,
        actionIconContentColor: Color = TrackrTheme.colorScheme.onSurfaceVariant,
    ): TopAppBarColors = TopAppBarColors(containerColor, scrolledContainerColor, navigationIconContentColor, titleContentColor, actionIconContentColor)

    @Composable
    fun exitUntilCollapsedScrollBehavior(): TopAppBarScrollBehavior =
        TopAppBarScrollBehavior(miuixScrollBehavior())

    @Composable
    fun pinnedScrollBehavior(): TopAppBarScrollBehavior =
        TopAppBarScrollBehavior(miuixScrollBehavior())

    @Composable
    fun windowInsets(): androidx.compose.foundation.layout.WindowInsets = androidx.compose.foundation.layout.WindowInsets.statusBars
}

@Composable
fun TopAppBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    scrollBehavior: TopAppBarScrollBehavior? = null,
    colors: TopAppBarColors = TopAppBarDefaults.topAppBarColors(),
    windowInsets: androidx.compose.foundation.layout.WindowInsets = TopAppBarDefaults.windowInsets(),
) {
    TopAppBarImpl(title, modifier, navigationIcon, actions, scrollBehavior, colors, windowInsets, large = false)
}

@Composable
fun LargeTopAppBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    scrollBehavior: TopAppBarScrollBehavior? = null,
    colors: TopAppBarColors = TopAppBarDefaults.topAppBarColors(),
    windowInsets: androidx.compose.foundation.layout.WindowInsets = TopAppBarDefaults.windowInsets(),
) {
    TopAppBarImpl(title, modifier, navigationIcon, actions, scrollBehavior, colors, windowInsets, large = true)
}

@Composable
private fun TopAppBarImpl(
    title: @Composable () -> Unit,
    modifier: Modifier,
    navigationIcon: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit,
    scrollBehavior: TopAppBarScrollBehavior?,
    colors: TopAppBarColors,
    windowInsets: androidx.compose.foundation.layout.WindowInsets,
    large: Boolean,
) {
    val fraction = scrollBehavior?.state?.collapsedFraction ?: 0f
    val container = androidx.compose.ui.graphics.lerp(colors.containerColor, colors.scrolledContainerColor, fraction.coerceIn(0f, 1f))
    val expandedHeight = if (large) 112.dp else 56.dp
    val height = if (large) (112f - 56f * fraction.coerceIn(0f, 1f)).dp else 56.dp
    CompositionLocalProvider(LocalContentColor provides colors.titleContentColor) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .background(container)
                .then(if (windowInsets != androidx.compose.foundation.layout.WindowInsets(0)) Modifier.statusBarsPadding() else Modifier)
                .heightIn(min = height)
                .padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = if (large) 4.dp else 4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().height(48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CompositionLocalProvider(LocalContentColor provides colors.navigationIconContentColor) {
                    navigationIcon()
                }
                Spacer(Modifier.weight(1f))
                CompositionLocalProvider(LocalContentColor provides colors.actionIconContentColor) {
                    Row(verticalAlignment = Alignment.CenterVertically, content = actions)
                }
            }
            if (large) {
                Box(modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 4.dp)) {
                    CompositionLocalProvider(LocalContentColor provides colors.titleContentColor) {
                        title()
                    }
                }
            }
        }
    }
}

// 供兼容旧调用：CenterAlignedTopAppBar 等按普通 TopAppBar 处理
@Composable
fun CenterAlignedTopAppBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    scrollBehavior: TopAppBarScrollBehavior? = null,
    colors: TopAppBarColors = TopAppBarDefaults.topAppBarColors(),
    windowInsets: androidx.compose.foundation.layout.WindowInsets = TopAppBarDefaults.windowInsets(),
) = TopAppBar(title, modifier, navigationIcon, actions, scrollBehavior, colors, windowInsets)
