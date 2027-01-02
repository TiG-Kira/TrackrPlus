package com.trackr.core.designsystem.theme

import androidx.compose.animation.core.Spring
import androidx.compose.runtime.Immutable
import com.trackr.core.designsystem.theme.specs.ControlSpec
import com.trackr.core.designsystem.theme.specs.HeroStyle
import com.trackr.core.designsystem.theme.specs.LayoutSpec
import com.trackr.core.designsystem.theme.specs.NavigationMotionSpec
import com.trackr.core.designsystem.theme.specs.PageTransitionStyle
import com.trackr.core.designsystem.theme.specs.PanelMotionSpec
import com.trackr.core.designsystem.theme.specs.SurfaceSpec
import com.trackr.core.designsystem.theme.specs.TrackrDesignSpecs
import com.trackr.core.designsystem.theme.specs.TrackrMotionSpec
import com.trackr.core.designsystem.theme.specs.TransitMotionSpec
import com.trackr.core.model.IconPackStyle
import com.trackr.core.model.RouteRailStyle
import com.trackr.core.model.TabBarStyle
import com.trackr.core.model.UiMode

/** 一种视觉方案的底层 Token 集合（标准版 / 长辈版）。 */
interface ThemeTokens {
    fun colorScheme(darkTheme: Boolean): TrackrColorScheme
    fun colors(darkTheme: Boolean): TrackrColors
    val typography: Typography
    val trackrTypography: TrackrTypography
    val shapes: Shapes
    val dimens: TrackrDimens
    val motion: MotionScheme
}

/**
 * 所有优先级计算完成后的最终主题模型。
 *
 * 由纯函数 [ThemeResolver.resolve] 产出，作为根主题、底栏与设置页的唯一真相源。
 * 主题数据层已删除，仅剩「标准版 / 长辈版」两种界面模式，不再有多主题 / 配色覆写。
 */
@Immutable
data class ResolvedTheme(
    val uiMode: UiMode,
    val tokens: ThemeTokens,
    val specs: TrackrDesignSpecs,
    val iconPack: IconPackStyle,
    val tabBar: TabBarStyle,
    val supportsDynamicColor: Boolean,
    val kit: TrackrComponentKit = TrackrComponentKit(),
    val highContrast: Boolean = false,
)

/**
 * 主题解析器（纯函数，唯一裁决点）。
 *
 * 优先级：
 * - 视觉与布局：`UiMode.Elder > 标准 miuix 方案`
 * - 高对比度：标准模式下只替换颜色 Token，保留标准布局 / 字号 / 触控 / 动效；长辈版本身已是高对比，不重复覆盖
 * - 动效：`系统弱动效 (reducedMotion) > UiMode.Elder > 标准动效`
 */
object ThemeResolver {
    private val standardResolvedTheme = ResolvedTheme(
        uiMode = UiMode.Standard,
        tokens = StandardTokens,
        specs = TrackrDesignSpecs(
            surface = SurfaceSpec(),
            controls = ControlSpec(),
            layout = LayoutSpec(
                routeRail = RouteRailStyle.ContinuousLine,
                heroStyle = HeroStyle.Standard,
            ),
            motion = TrackrMotionSpec(),
        ),
        iconPack = IconPackStyle.LineVector,
        tabBar = TabBarStyle.ClassicDocked,
        supportsDynamicColor = false,
    )

    private val elderResolvedTheme = ResolvedTheme(
        uiMode = UiMode.Elder,
        tokens = ElderTokens,
        specs = TrackrDesignSpecs(
            surface = SurfaceSpec(),
            controls = ControlSpec(useNativeMaterialSwitch = true),
            layout = LayoutSpec(
                routeRail = RouteRailStyle.ContinuousLine,
                heroStyle = HeroStyle.Standard,
            ),
            motion = TrackrMotionSpec(
                navigation = NavigationMotionSpec(
                    pageTransition = PageTransitionStyle.FadeOnly,
                    tabFadeThroughMillis = 180,
                    tabEnterScale = 1f,
                    pushDurationMillis = 200,
                    pushEnterFraction = 0f,
                    pushParallaxFraction = 0f,
                    barVisibilityMillis = 180,
                ),
                panel = PanelMotionSpec(
                    durationMillis = 180,
                    slideFraction = 0f,
                    sizeDamping = Spring.DampingRatioNoBouncy,
                    sizeStiffness = Spring.StiffnessMediumLow,
                ),
                transit = TransitMotionSpec(
                    busMovementDamping = Spring.DampingRatioNoBouncy,
                    busMovementStiffness = Spring.StiffnessMediumLow,
                    rotationDamping = Spring.DampingRatioNoBouncy,
                    rotationStiffness = Spring.StiffnessMediumLow,
                    pulseEnabled = false,
                    animateBusMovement = true,
                ),
                sharedElementsEnabled = false,
                microMotionEnabled = false,
                themeSwitch = com.trackr.core.designsystem.theme.specs.ThemeSwitchStyle.None,
            ),
        ),
        iconPack = IconPackStyle.LineVector,
        tabBar = TabBarStyle.ClassicDocked,
        supportsDynamicColor = false,
    )

    fun resolve(
        uiMode: UiMode,
        reducedMotion: Boolean = false,
        highContrast: Boolean = false,
    ): ResolvedTheme {
        val base = if (uiMode == UiMode.Elder) elderResolvedTheme else standardResolvedTheme
        val contrasted = when {
            !highContrast -> base
            uiMode == UiMode.Elder -> base.copy(highContrast = true)
            else -> base.copy(tokens = HighContrastTokens, highContrast = true)
        }
        return if (reducedMotion) {
            contrasted.copy(specs = contrasted.specs.copy(motion = TrackrMotionSpec.Reduced))
        } else {
            contrasted
        }
    }
}
