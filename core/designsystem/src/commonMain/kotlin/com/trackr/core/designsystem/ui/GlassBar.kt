// Copyright 2026, Trackr+
// SPDX-License-Identifier: Apache-2.0

package com.trackr.core.designsystem.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.trackr.core.designsystem.theme.TrackrTheme
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.GlassMaterials
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported

/**
 * 玻璃底栏容器：采样当前页内容层，透出下面的内容，而不是盖一块实体底色。
 *
 * 底栏在 Scaffold 的 bottomBar 槽里（位于内容层之外），因此采样页级取景层
 * （[LocalPageGlassBackdropState]）不会自采样——不会出现玻璃组件采样到自己的环。
 * 没有可用层（例如页面没挂内容层）时退化为不透明实色，保证底栏仍然可读、不透视。
 *
 * 渲染口径对齐 miuix 官方玻璃组件（GlassFloatingToolbar / GlassNavigationBar）：
 * 传 puredThinGlass 材质 + 主题描边、`shading = false`（栏类不折射），
 * fallback 用实色 `clip + background` 而不是空 Modifier——否则 shader 不可用时
 * 底栏只剩一层半透明垫底，会「透过去、不模糊」（用户反馈的渲染异常）。
 */
@Composable
fun GlassBar(
    modifier: Modifier = Modifier,
    topCornerRadius: Dp = 28.dp,
    bottomCornerRadius: Dp = 0.dp,
    fallbackColor: Color? = null,
    content: @Composable () -> Unit,
) {
    val backdrop = LocalPageGlassBackdropState.current?.safeGlassBackdrop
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
    val isDark = TrackrTheme.colorScheme.surface.luminance() < 0.5f
    val material = remember(isDark) { GlassMaterials.puredThinGlass(isDark) }
    val stroke = remember(isDark) { GlassEdgeStrokes.forTheme(isDark) }
    val fallback = fallbackColor ?: TrackrTheme.colorScheme.surface
    Box(
        modifier = modifier.glassPanel(
            backdrop = backdrop,
            shape = glassShape,
            material = material,
            stroke = stroke,
            shading = false,
            fallback = if (backdrop == null || !isRuntimeShaderSupported()) {
                Modifier.clip(shape).background(fallback)
            } else {
                null
            },
        )
    ) {
        content()
    }
}
