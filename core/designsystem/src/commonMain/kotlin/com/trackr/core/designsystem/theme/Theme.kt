package com.trackr.core.designsystem.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import com.trackr.core.designsystem.icon.TrackrIconPack
import com.trackr.core.designsystem.icon.iconPackFor
import com.trackr.core.designsystem.theme.specs.LayoutSpec
import com.trackr.core.designsystem.theme.specs.TrackrDesignSpecs
import com.trackr.core.designsystem.theme.specs.TrackrMotionSpec
import com.trackr.core.designsystem.ui.LocalMinimumInteractiveComponentSize
import com.trackr.core.designsystem.ui.LocalTextStyle
import com.trackr.core.model.IconPackStyle
import com.trackr.core.model.TabBarStyle
import com.trackr.core.model.UiMode
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import com.trackr.core.designsystem.ui.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

private val LocalDarkTheme = staticCompositionLocalOf { false }
private val LocalResolvedTheme = staticCompositionLocalOf {
    ThemeResolver.resolve(UiMode.Standard)
}
internal val LocalTrackrColorScheme = staticCompositionLocalOf<TrackrColorScheme> { LightColorScheme }
internal val LocalTrackrShapes = staticCompositionLocalOf<Shapes> { StandardShapes }
internal val LocalTrackrTypeScale = staticCompositionLocalOf<Typography> { StandardTypography }
internal val LocalTrackrMotionScheme = staticCompositionLocalOf<MotionScheme> { MotionScheme.expressive() }

/**
 * 应用主题。根页面传入界面模式（标准版 / 长辈版）与深浅色。
 *
 * 全局唯一主题底座是 miuix `MiuixTheme`；追客+ 自有语义 Token 通过 `TrackrTheme.*` 读取。
 */
@Composable
fun TrackrTheme(
    uiMode: UiMode = UiMode.Standard,
    darkTheme: Boolean = isSystemInDarkTheme(),
    reducedMotion: Boolean = rememberSystemReducedMotion(),
    highContrast: Boolean = false,
    content: @Composable () -> Unit,
) {
    val resolved = remember(uiMode, reducedMotion, highContrast) {
        ThemeResolver.resolve(uiMode, reducedMotion, highContrast)
    }
    val tokens = resolved.tokens
    val trackrColors = tokens.colors(darkTheme)
    val trackrTypography = tokens.trackrTypography
    val miuixMode = if (darkTheme) ColorSchemeMode.Dark else ColorSchemeMode.Light

    CompositionLocalProvider(
        LocalDarkTheme provides darkTheme,
        LocalUiMode provides uiMode,
        LocalResolvedTheme provides resolved,
        LocalTrackrColors provides trackrColors,
        LocalTrackrDimens provides tokens.dimens,
        LocalTrackrTypography provides trackrTypography,
        LocalTrackrShapes provides tokens.shapes,
        LocalTrackrTypeScale provides tokens.typography,
        LocalTrackrMotionScheme provides tokens.motion,
        LocalMinimumInteractiveComponentSize provides tokens.dimens.minTouchTarget,
    ) {
        // 全局唯一视觉底座：miuix 主题（控件颜色 / 字体 / 深色模式均来自 miuix）。
        // 标准版：miuix 默认调色板（页面语义色由 toTrackrColorScheme 同源适配）；
        // 长辈版 / 高对比度：把高对比色板灌进 miuix（toMiuixColors），miuix 控件跟随黑/白高对比。
        if (uiMode == UiMode.Elder || highContrast) {
            val highContrastScheme = if (uiMode == UiMode.Elder) {
                if (darkTheme) ElderDarkColorScheme else ElderLightColorScheme
            } else {
                if (darkTheme) HighContrastDarkColorScheme else HighContrastLightColorScheme
            }
            MiuixTheme(
                colors = remember(highContrastScheme) { highContrastScheme.toMiuixColors() },
            ) {
                MiuixThemeContent(colorScheme = highContrastScheme) { content() }
            }
        } else {
            MiuixTheme(
                controller = remember(miuixMode) { ThemeController(colorSchemeMode = miuixMode) },
            ) {
                // 页面语义配色全部取自 miuix（MiuixTheme.colorScheme → TrackrColorScheme 适配），
                // 不再使用旧的 Material3 静态色板；深浅色切换由 miuix 主题驱动。
                val miuixColors = MiuixTheme.colorScheme
                val colorScheme = remember(miuixColors) { miuixColors.toTrackrColorScheme() }
                MiuixThemeContent(colorScheme = colorScheme) { content() }
            }
        }
    }
}

/** miuix 主题内部：语义色、旧语义映射与内容默认色统一在这里提供。 */
@Composable
private fun MiuixThemeContent(
    colorScheme: TrackrColorScheme,
    content: @Composable () -> Unit,
) {
    val trackrColors = LocalTrackrColors.current
    val busColors = remember(trackrColors, colorScheme) { legacyBusColors(trackrColors, colorScheme) }
    val extendedColors = remember(trackrColors, colorScheme) { legacyExtendedColors(trackrColors, colorScheme) }
    val tokens = LocalResolvedTheme.current.tokens
    CompositionLocalProvider(
        LocalTrackrColorScheme provides colorScheme,
        LocalBusSemanticColors provides busColors,
        LocalExtendedColors provides extendedColors,
        LocalContentColor provides colorScheme.onSurface,
        LocalTextStyle provides tokens.typography.bodyLarge,
    ) {
        content()
    }
}

/** 追客+ 语义 Token 与规格读取入口（替代原 MaterialTheme.*）。 */
object TrackrTheme {
    val colorScheme: TrackrColorScheme
        @Composable
        @ReadOnlyComposable
        get() = LocalTrackrColorScheme.current

    val typography: Typography
        @Composable
        @ReadOnlyComposable
        get() = LocalTrackrTypeScale.current

    val shapes: Shapes
        @Composable
        @ReadOnlyComposable
        get() = LocalTrackrShapes.current

    val motionScheme: MotionScheme
        @Composable
        @ReadOnlyComposable
        get() = LocalTrackrMotionScheme.current

    val isDark: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalDarkTheme.current

    val colors: TrackrColors
        @Composable
        @ReadOnlyComposable
        get() = LocalTrackrColors.current

    val dimens: TrackrDimens
        @Composable
        @ReadOnlyComposable
        get() = LocalTrackrDimens.current

    val uiMode: UiMode
        @Composable
        @ReadOnlyComposable
        get() = LocalUiMode.current

    val kit: TrackrComponentKit
        @Composable @ReadOnlyComposable
        get() = LocalResolvedTheme.current.kit

    val specs: TrackrDesignSpecs
        @Composable @ReadOnlyComposable
        get() = LocalResolvedTheme.current.specs

    val layout: LayoutSpec
        @Composable @ReadOnlyComposable
        get() = LocalResolvedTheme.current.specs.layout

    val motion: TrackrMotionSpec
        @Composable @ReadOnlyComposable
        get() = LocalResolvedTheme.current.specs.motion

    val iconPack: IconPackStyle
        @Composable @ReadOnlyComposable
        get() = LocalResolvedTheme.current.iconPack

    val icons: TrackrIconPack
        @Composable @ReadOnlyComposable
        get() = iconPackFor(LocalResolvedTheme.current.iconPack)

    val tabBar: TabBarStyle
        @Composable @ReadOnlyComposable
        get() = LocalResolvedTheme.current.tabBar

    val supportsDynamicColor: Boolean
        @Composable @ReadOnlyComposable
        get() = LocalResolvedTheme.current.supportsDynamicColor
}

internal object StandardTokens : ThemeTokens {
    override fun colorScheme(darkTheme: Boolean) = if (darkTheme) DarkColorScheme else LightColorScheme
    override fun colors(darkTheme: Boolean) = if (darkTheme) DarkTrackrColors else LightTrackrColors
    override val typography = StandardTypography
    override val trackrTypography = StandardTrackrTypography
    override val shapes = StandardShapes
    override val dimens = StandardDimens
    override val motion = MotionScheme.expressive()
}

/**
 * 通用弹性物理动画规格辅助函数
 */
fun <T> expressiveSpringSpec(
    dampingRatio: Float = Spring.DampingRatioMediumBouncy,
    stiffness: Float = Spring.StiffnessMediumLow
): SpringSpec<T> = spring(
    dampingRatio = dampingRatio,
    stiffness = stiffness
)

/**
 * 公交车徽标两站之间平滑物理推进动画规格
 */
fun <T> busChipSpringSpec(): SpringSpec<T> = spring(
    dampingRatio = Spring.DampingRatioLowBouncy,
    stiffness = Spring.StiffnessLow
)

/**
 * 换向 180° 旋转弹簧动画规格
 */
fun <T> expressiveRotateSpringSpec(): SpringSpec<T> = spring(
    dampingRatio = Spring.DampingRatioMediumBouncy,
    stiffness = Spring.StiffnessLow
)
