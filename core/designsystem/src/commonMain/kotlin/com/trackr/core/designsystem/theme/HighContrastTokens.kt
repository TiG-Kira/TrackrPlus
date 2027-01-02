package com.trackr.core.designsystem.theme

/*
 * 高对比度 Token（标准模式可用，不改变布局 / 字号 / 触控尺寸 / 动效）。
 * 沿用长辈版经过对比度校验的黑白高对比色板，只替换颜色，让标准版也能一键看得更清楚。
 */

internal val HighContrastLightTrackrColors = ElderLightTrackrColors
internal val HighContrastDarkTrackrColors = ElderDarkTrackrColors
internal val HighContrastLightColorScheme = ElderLightColorScheme
internal val HighContrastDarkColorScheme = ElderDarkColorScheme

internal object HighContrastTokens : ThemeTokens {
    override fun colorScheme(darkTheme: Boolean) = if (darkTheme) HighContrastDarkColorScheme else HighContrastLightColorScheme
    override fun colors(darkTheme: Boolean) = if (darkTheme) HighContrastDarkTrackrColors else HighContrastLightTrackrColors
    override val typography = StandardTypography
    override val trackrTypography = StandardTrackrTypography
    override val shapes = StandardShapes
    override val dimens = StandardDimens
    override val motion = MotionScheme.expressive()
}
