package com.trackr.app.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.blur.progressiveTextureBlur
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.GlassMaterials
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Android：官方 miuix-glass 玻璃胶囊导航栏。 */
@Composable
internal actual fun PlatformGlassNavigationBar(
    items: List<GlassTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    backdrop: Backdrop?,
    selectedColor: Color,
    trailingAction: (@Composable () -> Unit)?,
    modifier: Modifier,
) {
    val navItems = remember(items) {
        items.map { item ->
            GlassNavigationItem(
                icon = item.icon,
                label = item.label,
                contentDescription = item.label,
            )
        }
    }
    GlassNavigationBar(
        items = navItems,
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        backdrop = backdrop,
        modifier = modifier,
        // 底部系统导航栏留白由 MiuixFloatingTabBar 的行容器统一处理，避免双重变高。
        defaultWindowInsetsPadding = false,
        selectedColor = selectedColor,
        material = GlassNavigationBarDefaults.material(),
        trailingAction = trailingAction,
    )
}

/** Android：Kiba 同款收窄单格 —— glassPanel 自绘玻璃方（puredThinGlass + Float 阴影）。 */
@Composable
internal actual fun PlatformCompactGlassCell(
    icon: ImageVector,
    tint: Color,
    backdrop: Backdrop?,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val material = remember(isDark) { GlassMaterials.puredThinGlass(isDark) }
    val stroke = remember(isDark) { GlassEdgeStrokes.forTheme(isDark) }
    // shape 必须 remember 固定身份，避免每次重组新建 GlassShape 导致取景重录、视觉微抖。
    val shape = remember { GlassShape(29.dp) }
    val fallbackColor = MiuixTheme.colorScheme.surfaceContainer
    val fallback = remember(shape, fallbackColor) {
        Modifier
            .clip(shape)
            .background(fallbackColor)
    }
    // API 33 以下 / 无取景层时回落纯色玻璃方，避免调用不支持的运行时着色器。
    val glassActive = backdrop != null && isRuntimeShaderSupported()
    Box(
        modifier = modifier
            .then(if (glassActive) Modifier else fallback)
            .then(
                if (glassActive) {
                    Modifier.glassPanel(
                        backdrop = backdrop!!,
                        shape = shape,
                        style = GlassDefaults.Style,
                        material = material,
                        stroke = stroke,
                        shadow = GlassShadows.Float,
                        shading = false,
                    )
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(24.dp),
        )
    }
}

/**
 * Android：底部渐隐 + 渐进纹理模糊（与 Kiba 的 BottomBarEdgeMask 同参数）。
 *
 * - 渐隐：surface 四段竖渐变（0 透明 → 0.35/0.30 → 0.70/0.62 → 1.00/0.92），镜像顶栏；
 * - 渐进模糊：`ProgressiveBlur.Bottom.copy(curve = 0.3f)`、80f、淡色混合 alpha 0.2，
 *   叠在渐隐之下采样页面内容（先模糊背后、再盖渐隐色）。
 * - 安全闸门：取景层为 null（无页面层 / 页面正在 dispose）或运行时着色器不支持
 *   （API < 33）时完全不挂 `progressiveTextureBlur`，只画原来的渐隐，绝不触碰 AGSL。
 */
@Composable
internal actual fun PlatformGlassScrim(
    backdrop: Backdrop?,
    fadeColor: Color,
    modifier: Modifier,
) {
    val activeBackdrop = backdrop?.takeIf { isRuntimeShaderSupported() }
    val blurColors = if (activeBackdrop != null) {
        BlurDefaults.blurColors(
            blendColors = listOf(BlendColorEntry(fadeColor.copy(alpha = 0.2f))),
        )
    } else {
        null
    }
    Box(
        modifier = modifier
            .then(
                if (activeBackdrop != null && blurColors != null) {
                    Modifier.progressiveTextureBlur(
                        backdrop = activeBackdrop,
                        shape = RectangleShape,
                        gradient = ProgressiveBlur.Bottom.copy(curve = 0.3f),
                        blurRadius = 80f,
                        colors = blurColors,
                    )
                } else {
                    Modifier
                },
            )
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.00f to Color.Transparent,
                            0.35f to fadeColor.copy(alpha = 0.30f),
                            0.70f to fadeColor.copy(alpha = 0.62f),
                            1.00f to fadeColor.copy(alpha = 0.92f),
                        ),
                    ),
                )
            },
    )
}
