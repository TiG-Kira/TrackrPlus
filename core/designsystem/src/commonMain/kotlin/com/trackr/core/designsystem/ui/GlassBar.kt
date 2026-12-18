// Copyright 2026, Trackr+
// SPDX-License-Identifier: Apache-2.0

package com.trackr.core.designsystem.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.trackr.core.designsystem.theme.TrackrTheme
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.material.GlassShape

/**
 * 玻璃底栏容器：采样当前页内容层，透出下面的内容，而不是盖一块实体底色。
 *
 * 底栏在 Scaffold 的 bottomBar 槽里（位于内容层之外），因此采样页级取景层
 * （[LocalPageGlassBackdropState]）不会自采样——不会出现玻璃组件采样到自己的环。
 * 没有可用层（例如页面没挂内容层）时退化为半透明实色，保证底栏仍然可读。
 */
@Composable
fun GlassBar(
    modifier: Modifier = Modifier,
    topCornerRadius: Dp = 28.dp,
    bottomCornerRadius: Dp = 0.dp,
    fallbackColor: Color? = null,
    content: @Composable () -> Unit,
) {
    val backdrop = LocalPageGlassBackdropState.current?.current
    val shape = RoundedCornerShape(
        topStart = topCornerRadius,
        topEnd = topCornerRadius,
        bottomEnd = bottomCornerRadius,
        bottomStart = bottomCornerRadius,
    )
    val glassShape = GlassShape(
        topStart = shape.topStart,
        topEnd = shape.topEnd,
        bottomEnd = shape.bottomEnd,
        bottomStart = shape.bottomStart,
    )
    // 衬底色：玻璃层下垫一层半透明 surface，底栏在任意页面底色下都有边界，
    // 不会因为「玻璃折射后与页面同色」而看起来整条底栏消失。
    val fallback = fallbackColor ?: TrackrTheme.colorScheme.surface
    Box(
        modifier = modifier
            .clip(shape)
            .background(fallback.copy(alpha = 0.55f))
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .glassPanel(
                    backdrop = backdrop,
                    shape = glassShape,
                    fallback = Modifier,
                )
        )
        content()
    }
}
