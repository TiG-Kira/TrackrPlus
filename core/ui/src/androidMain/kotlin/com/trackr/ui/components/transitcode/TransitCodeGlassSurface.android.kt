package com.trackr.ui.components.transitcode

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Android 乘车码按钮表面：miuix 主题胶囊（surfaceContainer 底 + 主色内容）。
 *
 * 注：按钮位于页面内容子树内（根内容上已注册 `.layerBackdrop` 取景层）；若在
 * 同一子树里再用 glassPanel 采样祖先取景层，RenderThread 会递归采样导致栈溢出崩溃。
 * 因此页面内容内的按钮使用 miuix 实体胶囊，玻璃材质用于取景层之外的顶栏 / 底栏 /
 * 收窄单格（与 Kiba 的兄弟宿主约束同源）。
 */
@Composable
internal actual fun TransitCodeGlassSurface(
    backdrop: Backdrop?,
    onClick: () -> Unit,
    modifier: Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    Box(
        modifier = modifier
            .background(colors.surfaceContainer, RoundedCornerShape(24.dp))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
        content = content,
    )
}
