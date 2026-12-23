package com.trackr.core.designsystem.ui

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.glass.GlassIconButton

/**
 * 玻璃圆钮：和顶栏 [GlassIconButton]、根底栏乘车码钮走同一条渲染路径——采样页级取景层，
 * 让 miuix 走真玻璃分支（`glass()`：puredThinGlass 材质 + 柔光描边 + 阴影），亮色透白 /
 * 暗色透黑，视觉与顶栏按钮一致。
 *
 * 必须传 backdrop：不传时 `GlassIconButton` 在 header 上下文之外会落到 fallback 分支
 * `background(buttonFill() = surfaceContainerHigh)`，渲染成突兀的深灰实心圆钮——这正是
 * 底栏按钮「渲染异常」的根因。页级层只记录页面内容槽、底栏在槽外，采样无自采样环。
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
    val backdrop = LocalPageGlassBackdropState.current?.safeGlassBackdrop
    GlassIconButton(
        onClick = onClick,
        backdrop = backdrop,
        size = size,
        modifier = modifier
            .size(size)
            .alpha(if (enabled) 1f else 0.4f),
    ) {
        content()
    }
}
