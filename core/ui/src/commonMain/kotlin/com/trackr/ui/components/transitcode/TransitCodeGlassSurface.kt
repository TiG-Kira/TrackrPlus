package com.trackr.ui.components.transitcode

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import top.yukonga.miuix.kmp.blur.Backdrop

/**
 * 乘车码玻璃按钮表面：Android 用 miuix `glassPanel`（puredThinGlass + Float 阴影），
 * 无取景层 / 不支持运行时着色器 / iOS 时回落纯色圆角胶囊。
 */
@Composable
internal expect fun TransitCodeGlassSurface(
    backdrop: Backdrop?,
    onClick: () -> Unit,
    modifier: Modifier,
    content: @Composable BoxScope.() -> Unit,
)
