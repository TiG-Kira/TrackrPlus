package com.trackr.core.designsystem.ui

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.glass.GlassIconButton

/**
 * 玻璃圆钮：与顶栏 [GlassIconButton] 走同一渲染路径——不传 backdrop，由 miuix 用
 * header fallback 的实色板，亮色白底黑图标 / 暗色黑底白图标。
 *
 * 底栏圆钮夹在 GlassBar 里，原先传页级 backdrop 采样到的只有页面底色，玻璃折射后
 * 与底栏融成一片、底板看不见；后来垫 surfaceContainerHigh 又变成灰底。对齐顶栏
 * 渲染即可找回正确底板。
 *
 * @param size 圆形直径（默认 48dp，与底栏乘车码钮同款）。
 * @param enabled 禁用态用半透明表达（miuix GlassIconButton 无 enabled 参数）。
 */
@Composable
fun GlassCircleIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    GlassIconButton(
        onClick = onClick,
        size = size,
        modifier = modifier
            .size(size)
            .alpha(if (enabled) 1f else 0.4f),
    ) {
        content()
    }
}
