package com.trackr.core.designsystem.theme

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 追客+ 自有语义配色 Token（替代 Material3 TrackrColorScheme）。
 * 字段命名沿用既有语义键，组件通过 `TrackrTheme.colorScheme` 读取。
 */
@Immutable
data class TrackrColorScheme(
    val primary: Color = Color(0xFF1F5FD6),
    val onPrimary: Color = Color(0xFFFFFFFF),
    val primaryContainer: Color = Color(0xFFDCE6FF),
    val onPrimaryContainer: Color = Color(0xFF0A2A6B),
    val inversePrimary: Color = Color(0xFF8AB0FF),
    val secondary: Color = Color(0xFF1F5FD6),
    val onSecondary: Color = Color(0xFFFFFFFF),
    val secondaryContainer: Color = Color(0xFFDCE6FF),
    val onSecondaryContainer: Color = Color(0xFF0A2A6B),
    val tertiary: Color = Color(0xFF1F5FD6),
    val onTertiary: Color = Color(0xFFFFFFFF),
    val tertiaryContainer: Color = Color(0xFFDCE6FF),
    val onTertiaryContainer: Color = Color(0xFF0A2A6B),
    val background: Color = Color(0xFFF5F6F8),
    val onBackground: Color = Color(0xFF15181D),
    val surface: Color = Color(0xFFFFFFFF),
    val onSurface: Color = Color(0xFF15181D),
    val surfaceVariant: Color = Color(0xFFEDF0F4),
    val onSurfaceVariant: Color = Color(0xFF5B6470),
    val surfaceTint: Color = Color(0xFF1F5FD6),
    val inverseSurface: Color = Color(0xFF2A2F36),
    val inverseOnSurface: Color = Color(0xFFEFF1F4),
    val error: Color = Color(0xFFD93025),
    val onError: Color = Color(0xFFFFFFFF),
    val errorContainer: Color = Color(0xFFFDE3E1),
    val onErrorContainer: Color = Color(0xFF8C1D18),
    val outline: Color = Color(0xFFD6DBE2),
    val outlineVariant: Color = Color(0xFFEDF0F4),
    val scrim: Color = Color(0xFF000000),
    val surfaceBright: Color = Color(0xFFFFFFFF),
    val surfaceDim: Color = Color(0xFFE4E7EC),
    val surfaceContainerLowest: Color = Color(0xFFFFFFFF),
    val surfaceContainerLow: Color = Color(0xFFFFFFFF),
    val surfaceContainer: Color = Color(0xFFFFFFFF),
    val surfaceContainerHigh: Color = Color(0xFFF2F4F7),
    val surfaceContainerHighest: Color = Color(0xFFEDF0F4),
    val primaryFixed: Color = Color(0xFFDCE6FF),
    val primaryFixedDim: Color = Color(0xFF8AB0FF),
    val onPrimaryFixed: Color = Color(0xFF0A2A6B),
    val onPrimaryFixedVariant: Color = Color(0xFF1F5FD6),
    val secondaryFixed: Color = Color(0xFFDCE6FF),
    val secondaryFixedDim: Color = Color(0xFF8AB0FF),
    val onSecondaryFixed: Color = Color(0xFF0A2A6B),
    val onSecondaryFixedVariant: Color = Color(0xFF1F5FD6),
    val tertiaryFixed: Color = Color(0xFFDCE6FF),
    val tertiaryFixedDim: Color = Color(0xFF8AB0FF),
    val onTertiaryFixed: Color = Color(0xFF0A2A6B),
    val onTertiaryFixedVariant: Color = Color(0xFF1F5FD6),
)

@Suppress("UNUSED_PARAMETER")
fun lightColorScheme(
    primary: Color = Color(0xFF1F5FD6),
    onPrimary: Color = Color(0xFFFFFFFF),
    primaryContainer: Color = Color(0xFFDCE6FF),
    onPrimaryContainer: Color = Color(0xFF0A2A6B),
    inversePrimary: Color = Color(0xFF8AB0FF),
    secondary: Color = Color(0xFF1F5FD6),
    onSecondary: Color = Color(0xFFFFFFFF),
    secondaryContainer: Color = Color(0xFFDCE6FF),
    onSecondaryContainer: Color = Color(0xFF0A2A6B),
    tertiary: Color = Color(0xFF1F5FD6),
    onTertiary: Color = Color(0xFFFFFFFF),
    tertiaryContainer: Color = Color(0xFFDCE6FF),
    onTertiaryContainer: Color = Color(0xFF0A2A6B),
    background: Color = Color(0xFFF5F6F8),
    onBackground: Color = Color(0xFF15181D),
    surface: Color = Color(0xFFFFFFFF),
    onSurface: Color = Color(0xFF15181D),
    surfaceVariant: Color = Color(0xFFEDF0F4),
    onSurfaceVariant: Color = Color(0xFF5B6470),
    surfaceTint: Color = Color(0xFF1F5FD6),
    inverseSurface: Color = Color(0xFF2A2F36),
    inverseOnSurface: Color = Color(0xFFEFF1F4),
    error: Color = Color(0xFFD93025),
    onError: Color = Color(0xFFFFFFFF),
    errorContainer: Color = Color(0xFFFDE3E1),
    onErrorContainer: Color = Color(0xFF8C1D18),
    outline: Color = Color(0xFFD6DBE2),
    outlineVariant: Color = Color(0xFFEDF0F4),
    scrim: Color = Color(0xFF000000),
    surfaceBright: Color = Color(0xFFFFFFFF),
    surfaceDim: Color = Color(0xFFE4E7EC),
    surfaceContainerLowest: Color = Color(0xFFFFFFFF),
    surfaceContainerLow: Color = Color(0xFFFFFFFF),
    surfaceContainer: Color = Color(0xFFFFFFFF),
    surfaceContainerHigh: Color = Color(0xFFF2F4F7),
    surfaceContainerHighest: Color = Color(0xFFEDF0F4),
    primaryFixed: Color = Color(0xFFDCE6FF),
    primaryFixedDim: Color = Color(0xFF8AB0FF),
    onPrimaryFixed: Color = Color(0xFF0A2A6B),
    onPrimaryFixedVariant: Color = Color(0xFF1F5FD6),
    secondaryFixed: Color = Color(0xFFDCE6FF),
    secondaryFixedDim: Color = Color(0xFF8AB0FF),
    onSecondaryFixed: Color = Color(0xFF0A2A6B),
    onSecondaryFixedVariant: Color = Color(0xFF1F5FD6),
    tertiaryFixed: Color = Color(0xFFDCE6FF),
    tertiaryFixedDim: Color = Color(0xFF8AB0FF),
    onTertiaryFixed: Color = Color(0xFF0A2A6B),
    onTertiaryFixedVariant: Color = Color(0xFF1F5FD6),
): TrackrColorScheme = TrackrColorScheme(
    primary = primary, onPrimary = onPrimary, primaryContainer = primaryContainer,
    onPrimaryContainer = onPrimaryContainer, inversePrimary = inversePrimary,
    secondary = secondary, onSecondary = onSecondary, secondaryContainer = secondaryContainer,
    onSecondaryContainer = onSecondaryContainer, tertiary = tertiary, onTertiary = onTertiary,
    tertiaryContainer = tertiaryContainer, onTertiaryContainer = onTertiaryContainer,
    background = background, onBackground = onBackground, surface = surface, onSurface = onSurface,
    surfaceVariant = surfaceVariant, onSurfaceVariant = onSurfaceVariant, surfaceTint = surfaceTint,
    inverseSurface = inverseSurface, inverseOnSurface = inverseOnSurface, error = error, onError = onError,
    errorContainer = errorContainer, onErrorContainer = onErrorContainer, outline = outline,
    outlineVariant = outlineVariant, scrim = scrim, surfaceBright = surfaceBright, surfaceDim = surfaceDim,
    surfaceContainerLowest = surfaceContainerLowest, surfaceContainerLow = surfaceContainerLow,
    surfaceContainer = surfaceContainer, surfaceContainerHigh = surfaceContainerHigh,
    surfaceContainerHighest = surfaceContainerHighest, primaryFixed = primaryFixed,
    primaryFixedDim = primaryFixedDim, onPrimaryFixed = onPrimaryFixed,
    onPrimaryFixedVariant = onPrimaryFixedVariant, secondaryFixed = secondaryFixed,
    secondaryFixedDim = secondaryFixedDim, onSecondaryFixed = onSecondaryFixed,
    onSecondaryFixedVariant = onSecondaryFixedVariant, tertiaryFixed = tertiaryFixed,
    tertiaryFixedDim = tertiaryFixedDim, onTertiaryFixed = onTertiaryFixed,
    onTertiaryFixedVariant = onTertiaryFixedVariant,
)

@Suppress("UNUSED_PARAMETER")
fun darkColorScheme(
    primary: Color = Color(0xFF8AB0FF),
    onPrimary: Color = Color(0xFF082561),
    primaryContainer: Color = Color(0xFF1D3B80),
    onPrimaryContainer: Color = Color(0xFFDCE6FF),
    inversePrimary: Color = Color(0xFF1F5FD6),
    secondary: Color = Color(0xFF8AB0FF),
    onSecondary: Color = Color(0xFF082561),
    secondaryContainer: Color = Color(0xFF1D3B80),
    onSecondaryContainer: Color = Color(0xFFDCE6FF),
    tertiary: Color = Color(0xFF8AB0FF),
    onTertiary: Color = Color(0xFF082561),
    tertiaryContainer: Color = Color(0xFF1D3B80),
    onTertiaryContainer: Color = Color(0xFFDCE6FF),
    background: Color = Color(0xFF0F1115),
    onBackground: Color = Color(0xFFE7EAEE),
    surface: Color = Color(0xFF181B21),
    onSurface: Color = Color(0xFFE7EAEE),
    surfaceVariant: Color = Color(0xFF22262E),
    onSurfaceVariant: Color = Color(0xFF9AA3AF),
    surfaceTint: Color = Color(0xFF8AB0FF),
    inverseSurface: Color = Color(0xFFE7EAEE),
    inverseOnSurface: Color = Color(0xFF181B21),
    error: Color = Color(0xFFFF8A80),
    onError: Color = Color(0xFF4A1612),
    errorContainer: Color = Color(0xFF4A1612),
    onErrorContainer: Color = Color(0xFFFFDAD6),
    outline: Color = Color(0xFF343A44),
    outlineVariant: Color = Color(0xFF22262E),
    scrim: Color = Color(0xFF000000),
    surfaceBright: Color = Color(0xFF2A2E36),
    surfaceDim: Color = Color(0xFF0F1115),
    surfaceContainerLowest: Color = Color(0xFF0F1115),
    surfaceContainerLow: Color = Color(0xFF181B21),
    surfaceContainer: Color = Color(0xFF181B21),
    surfaceContainerHigh: Color = Color(0xFF1D2027),
    surfaceContainerHighest: Color = Color(0xFF22262E),
    primaryFixed: Color = Color(0xFF1D3B80),
    primaryFixedDim: Color = Color(0xFF1D3B80),
    onPrimaryFixed: Color = Color(0xFFDCE6FF),
    onPrimaryFixedVariant: Color = Color(0xFF8AB0FF),
    secondaryFixed: Color = Color(0xFF1D3B80),
    secondaryFixedDim: Color = Color(0xFF1D3B80),
    onSecondaryFixed: Color = Color(0xFFDCE6FF),
    onSecondaryFixedVariant: Color = Color(0xFF8AB0FF),
    tertiaryFixed: Color = Color(0xFF1D3B80),
    tertiaryFixedDim: Color = Color(0xFF1D3B80),
    onTertiaryFixed: Color = Color(0xFFDCE6FF),
    onTertiaryFixedVariant: Color = Color(0xFF8AB0FF),
): TrackrColorScheme = TrackrColorScheme(
    primary = primary, onPrimary = onPrimary, primaryContainer = primaryContainer,
    onPrimaryContainer = onPrimaryContainer, inversePrimary = inversePrimary,
    secondary = secondary, onSecondary = onSecondary, secondaryContainer = secondaryContainer,
    onSecondaryContainer = onSecondaryContainer, tertiary = tertiary, onTertiary = onTertiary,
    tertiaryContainer = tertiaryContainer, onTertiaryContainer = onTertiaryContainer,
    background = background, onBackground = onBackground, surface = surface, onSurface = onSurface,
    surfaceVariant = surfaceVariant, onSurfaceVariant = onSurfaceVariant, surfaceTint = surfaceTint,
    inverseSurface = inverseSurface, inverseOnSurface = inverseOnSurface, error = error, onError = onError,
    errorContainer = errorContainer, onErrorContainer = onErrorContainer, outline = outline,
    outlineVariant = outlineVariant, scrim = scrim, surfaceBright = surfaceBright, surfaceDim = surfaceDim,
    surfaceContainerLowest = surfaceContainerLowest, surfaceContainerLow = surfaceContainerLow,
    surfaceContainer = surfaceContainer, surfaceContainerHigh = surfaceContainerHigh,
    surfaceContainerHighest = surfaceContainerHighest, primaryFixed = primaryFixed,
    primaryFixedDim = primaryFixedDim, onPrimaryFixed = onPrimaryFixed,
    onPrimaryFixedVariant = onPrimaryFixedVariant, secondaryFixed = secondaryFixed,
    secondaryFixedDim = secondaryFixedDim, onSecondaryFixed = onSecondaryFixed,
    onSecondaryFixedVariant = onSecondaryFixedVariant, tertiaryFixed = tertiaryFixed,
    tertiaryFixedDim = tertiaryFixedDim, onTertiaryFixed = onTertiaryFixed,
    onTertiaryFixedVariant = onTertiaryFixedVariant,
)

/** 追客+ 自有圆角 Token（替代 Material3 Shapes）。 */
@Immutable
data class Shapes(
    val extraSmall: Shape = RoundedCornerShape(4.dp),
    val small: Shape = RoundedCornerShape(8.dp),
    val medium: Shape = RoundedCornerShape(12.dp),
    val large: Shape = RoundedCornerShape(16.dp),
    val extraLarge: Shape = RoundedCornerShape(28.dp),
)

/** 追客+ 自有字号体系（替代 Material3 Typography）。 */
@Immutable
data class Typography(
    val displayLarge: TextStyle = TextStyle(fontSize = 57.sp, lineHeight = 64.sp, fontWeight = FontWeight.Normal),
    val displayMedium: TextStyle = TextStyle(fontSize = 45.sp, lineHeight = 52.sp, fontWeight = FontWeight.Normal),
    val displaySmall: TextStyle = TextStyle(fontSize = 36.sp, lineHeight = 44.sp, fontWeight = FontWeight.Normal),
    val headlineLarge: TextStyle = TextStyle(fontSize = 32.sp, lineHeight = 40.sp, fontWeight = FontWeight.Normal),
    val headlineMedium: TextStyle = TextStyle(fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.Normal),
    val headlineSmall: TextStyle = TextStyle(fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.Normal),
    val titleLarge: TextStyle = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Normal),
    val titleMedium: TextStyle = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.15.sp),
    val titleSmall: TextStyle = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.1.sp),
    val bodyLarge: TextStyle = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.5.sp),
    val bodyMedium: TextStyle = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.25.sp),
    val bodySmall: TextStyle = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.4.sp),
    val labelLarge: TextStyle = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.1.sp),
    val labelMedium: TextStyle = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.5.sp),
    val labelSmall: TextStyle = TextStyle(fontSize = 11.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.5.sp),
)

/** 追客+ 自有动效规格（替代 Material3 MotionScheme），保留原有弹性物理动画。 */
@Immutable
class MotionScheme internal constructor(
    private val fastSpatialDamping: Float,
    private val fastSpatialStiffness: Float,
    private val fastEffectsDamping: Float,
    private val fastEffectsStiffness: Float,
    private val defaultSpatialDamping: Float,
    private val defaultSpatialStiffness: Float,
    private val defaultEffectsDamping: Float,
    private val defaultEffectsStiffness: Float,
) {
    fun <T> fastSpatialSpec(): SpringSpec<T> = spring(dampingRatio = fastSpatialDamping, stiffness = fastSpatialStiffness)
    fun <T> fastEffectsSpec(): SpringSpec<T> = spring(dampingRatio = fastEffectsDamping, stiffness = fastEffectsStiffness)
    fun <T> defaultSpatialSpec(): SpringSpec<T> = spring(dampingRatio = defaultSpatialDamping, stiffness = defaultSpatialStiffness)
    fun <T> defaultEffectsSpec(): SpringSpec<T> = spring(dampingRatio = defaultEffectsDamping, stiffness = defaultEffectsStiffness)
    fun <T> slowSpatialSpec(): SpringSpec<T> = spring(dampingRatio = defaultSpatialDamping, stiffness = defaultSpatialStiffness / 2f)
    fun <T> slowEffectsSpec(): SpringSpec<T> = spring(dampingRatio = defaultEffectsDamping, stiffness = defaultEffectsStiffness / 2f)

    companion object {
        fun standard(): MotionScheme = MotionScheme(
            fastSpatialDamping = Spring.DampingRatioNoBouncy, fastSpatialStiffness = 1400f,
            fastEffectsDamping = Spring.DampingRatioNoBouncy, fastEffectsStiffness = 3800f,
            defaultSpatialDamping = Spring.DampingRatioNoBouncy, defaultSpatialStiffness = 700f,
            defaultEffectsDamping = Spring.DampingRatioNoBouncy, defaultEffectsStiffness = 1600f,
        )

        fun expressive(): MotionScheme = MotionScheme(
            fastSpatialDamping = 0.8f, fastSpatialStiffness = 1400f,
            fastEffectsDamping = Spring.DampingRatioNoBouncy, fastEffectsStiffness = 3800f,
            defaultSpatialDamping = 0.8f, defaultSpatialStiffness = 700f,
            defaultEffectsDamping = Spring.DampingRatioNoBouncy, defaultEffectsStiffness = 1600f,
        )
    }
}
