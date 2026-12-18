package com.trackr.ui.components.transitcode

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.GlassMaterials
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Android 乘车码按钮表面：miuix 玻璃胶囊（`glassPanel` 采样根底栏取景层）。
 *
 * 按钮现挂在根底栏（GlassNavigationBar trailingAction / 收窄单格）子树内，位于
 * `.layerBackdrop` 取景层之外，采样不会成环——与顶栏 / 底栏同一套玻璃材质。
 * 无取景层 / 不支持运行时着色器时回落 miuix 主题实色胶囊（surfaceContainer 底 + 主色内容）。
 *
 * 点击涟漪必须按胶囊圆角裁剪（`clip` 在 `clickable` 之前），否则按下效果溢出按钮边界。
 */
@Composable
internal actual fun TransitCodeGlassSurface(
    backdrop: Backdrop?,
    onClick: () -> Unit,
    modifier: Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val shape = remember { RoundedCornerShape(24.dp) }
    val glassShape = remember { GlassShape(24.dp) }
    val glassActive = backdrop != null && isRuntimeShaderSupported()
    val isDark = colors.background.luminance() < 0.5f
    val material = remember(isDark) { GlassMaterials.puredThinGlass(isDark) }
    val stroke = remember(isDark) { GlassEdgeStrokes.forTheme(isDark) }
    val baseModifier = if (glassActive) {
        modifier
            .clip(shape)
            .glassPanel(
                backdrop = backdrop!!,
                shape = glassShape,
                style = GlassDefaults.Style,
                material = material,
                stroke = stroke,
                shadow = GlassShadows.Float,
                shading = false,
            )
    } else {
        modifier
            .clip(shape)
            .background(colors.surfaceContainer)
    }
    Box(
        modifier = baseModifier.clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
        content = content,
    )
}
