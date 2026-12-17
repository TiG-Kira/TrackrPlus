package com.trackr.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.dynamiccolor.DynamicColor
import com.materialkolor.dynamiccolor.DynamicScheme
import com.materialkolor.dynamiccolor.MaterialDynamicColors
import com.materialkolor.hct.Hct
import com.materialkolor.scheme.SchemeContent
import com.materialkolor.scheme.SchemeExpressive
import com.materialkolor.scheme.SchemeFidelity
import com.materialkolor.scheme.SchemeFruitSalad
import com.materialkolor.scheme.SchemeMonochrome
import com.materialkolor.scheme.SchemeNeutral
import com.materialkolor.scheme.SchemeRainbow
import com.materialkolor.scheme.SchemeTonalSpot
import com.materialkolor.scheme.SchemeVibrant
import com.trackr.core.model.SavedColorTheme
import com.trackr.core.model.SystemThemeSeed
import com.trackr.core.model.ThemeColorSource
import com.trackr.core.model.ThemeColorStyle
import com.trackr.core.model.ThemeColors

@Immutable
data class SystemThemeColors(
    val light: ColorScheme,
    val dark: ColorScheme,
    val primarySeed: Color,
    val secondarySeed: Color,
    val tertiarySeed: Color,
) {
    fun seed(choice: SystemThemeSeed): Color = when (choice) {
        SystemThemeSeed.Primary -> primarySeed
        SystemThemeSeed.Secondary -> secondarySeed
        SystemThemeSeed.Tertiary -> tertiarySeed
    }
}

/** Null on platforms without Android system palettes. Reads configuration so overlay changes refresh it. */
@Composable
expect fun rememberSystemThemeColors(): SystemThemeColors?

fun themeSeedColor(colors: ThemeColors, system: SystemThemeColors?): Color = when (colors.source) {
    ThemeColorSource.System -> system?.seed(colors.systemSeed) ?: Color(0xFF000000L or colors.preset.rgb.toLong())
    ThemeColorSource.Preset -> Color(0xFF000000L or colors.preset.rgb.toLong())
    ThemeColorSource.Custom -> Color(0xFF000000L or colors.normalized().customRgb.toLong())
}

/** 与原有 material-kolor 5.0.1 一致：9 种风格均基于 Material Color Utilities（SPEC_2021）真实算法生成。 */
fun generatedThemeColorScheme(seed: Color, style: ThemeColorStyle, dark: Boolean): ColorScheme {
    val source = Hct.fromInt(seed.toArgb())
    val spec = ColorSpec.SpecVersion.SPEC_2021
    val platform = DynamicScheme.Platform.PHONE
    val contrast = 0.0
    val scheme: DynamicScheme = when (style) {
        ThemeColorStyle.TonalSpot -> SchemeTonalSpot(source, dark, contrast, spec, platform)
        ThemeColorStyle.Neutral -> SchemeNeutral(source, dark, contrast, spec, platform)
        ThemeColorStyle.Vibrant -> SchemeVibrant(source, dark, contrast, spec, platform)
        ThemeColorStyle.Expressive -> SchemeExpressive(source, dark, contrast, spec, platform)
        ThemeColorStyle.Fidelity -> SchemeFidelity(source, dark, contrast, spec, platform)
        ThemeColorStyle.Content -> SchemeContent(source, dark, contrast, spec, platform)
        ThemeColorStyle.Monochrome -> SchemeMonochrome(source, dark, contrast, spec, platform)
        ThemeColorStyle.Rainbow -> SchemeRainbow(source, dark, contrast, spec, platform)
        ThemeColorStyle.FruitSalad -> SchemeFruitSalad(source, dark, contrast, spec, platform)
    }
    val colors = MaterialDynamicColors()
    fun dynamic(color: DynamicColor): Color = Color(scheme.getArgb(color))
    return ColorScheme(
        primary = dynamic(colors.primary),
        onPrimary = dynamic(colors.onPrimary),
        primaryContainer = dynamic(colors.primaryContainer),
        onPrimaryContainer = dynamic(colors.onPrimaryContainer),
        inversePrimary = dynamic(colors.inversePrimary),
        secondary = dynamic(colors.secondary),
        onSecondary = dynamic(colors.onSecondary),
        secondaryContainer = dynamic(colors.secondaryContainer),
        onSecondaryContainer = dynamic(colors.onSecondaryContainer),
        tertiary = dynamic(colors.tertiary),
        onTertiary = dynamic(colors.onTertiary),
        tertiaryContainer = dynamic(colors.tertiaryContainer),
        onTertiaryContainer = dynamic(colors.onTertiaryContainer),
        background = dynamic(colors.background),
        onBackground = dynamic(colors.onBackground),
        surface = dynamic(colors.surface),
        onSurface = dynamic(colors.onSurface),
        surfaceVariant = dynamic(colors.surfaceVariant),
        onSurfaceVariant = dynamic(colors.onSurfaceVariant),
        surfaceTint = dynamic(colors.surfaceTint),
        inverseSurface = dynamic(colors.inverseSurface),
        inverseOnSurface = dynamic(colors.inverseOnSurface),
        error = dynamic(colors.error),
        onError = dynamic(colors.onError),
        errorContainer = dynamic(colors.errorContainer),
        onErrorContainer = dynamic(colors.onErrorContainer),
        outline = dynamic(colors.outline),
        outlineVariant = dynamic(colors.outlineVariant),
        scrim = dynamic(colors.scrim),
        surfaceBright = dynamic(colors.surfaceBright),
        surfaceDim = dynamic(colors.surfaceDim),
        surfaceContainer = dynamic(colors.surfaceContainer),
        surfaceContainerHigh = dynamic(colors.surfaceContainerHigh),
        surfaceContainerHighest = dynamic(colors.surfaceContainerHighest),
        surfaceContainerLow = dynamic(colors.surfaceContainerLow),
        surfaceContainerLowest = dynamic(colors.surfaceContainerLowest),
        primaryFixed = dynamic(colors.primaryFixed),
        primaryFixedDim = dynamic(colors.primaryFixedDim),
        onPrimaryFixed = dynamic(colors.onPrimaryFixed),
        onPrimaryFixedVariant = dynamic(colors.onPrimaryFixedVariant),
        secondaryFixed = dynamic(colors.secondaryFixed),
        secondaryFixedDim = dynamic(colors.secondaryFixedDim),
        onSecondaryFixed = dynamic(colors.onSecondaryFixed),
        onSecondaryFixedVariant = dynamic(colors.onSecondaryFixedVariant),
        tertiaryFixed = dynamic(colors.tertiaryFixed),
        tertiaryFixedDim = dynamic(colors.tertiaryFixedDim),
        onTertiaryFixed = dynamic(colors.onTertiaryFixed),
        onTertiaryFixedVariant = dynamic(colors.onTertiaryFixedVariant),
    )
}

@Composable
fun rememberThemeColorScheme(
    colors: ThemeColors,
    dark: Boolean,
    system: SystemThemeColors? = rememberSystemThemeColors(),
): ColorScheme {
    return remember(colors, dark, system) { themeColorScheme(colors, dark, system) }
}

fun themeColorScheme(colors: ThemeColors, dark: Boolean, system: SystemThemeColors?): ColorScheme =
    if (colors.source == ThemeColorSource.System && colors.followSystem && system != null) {
        if (dark) system.dark else system.light
    } else {
        generatedThemeColorScheme(themeSeedColor(colors, system), colors.style, dark)
    }

data class NotificationColors(val accent: Color, val progress: Color, val upcoming: Color)

/** 系统通知始终使用浅色方案的前景色，品牌种子用于通知图标，次色用于站间进度。 */
fun ResolvedTheme.notificationColors(
    colors: ThemeColors,
    custom: SavedColorTheme?,
    systemColors: () -> SystemThemeColors?,
): NotificationColors {
    if (!supportsDynamicColor) {
        val scheme = palette.colorScheme(darkTheme = false)
        return NotificationColors(scheme.primary, scheme.secondary, scheme.outline)
    }
    val system = if (colors.source == ThemeColorSource.System) systemColors() else null
    val scheme = themeColorScheme(colors, dark = false, system).applyTokenOverrides(custom?.light.orEmpty())
    val accent = if (custom == null && colors.source != ThemeColorSource.System) {
        themeSeedColor(colors, system)
    } else scheme.primary
    return NotificationColors(accent, scheme.secondary, scheme.outline)
}
