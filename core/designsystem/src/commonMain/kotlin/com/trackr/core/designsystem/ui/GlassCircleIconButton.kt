package com.trackr.core.designsystem.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.glass.GlassIconButton

/**
 * Kiba 同款玻璃圆钮：采样页级取景层，亮色透白 / 暗色透黑的柔光底板。
 *
 * 替代 Material 风格的 `FilledTonalIconButton`（实色 secondaryContainer 圆底）——后者在
 * 追客+ 的玻璃体系里观感不一致（用户反馈「按钮底板丢了，还是实体底栏」）。
 *
 * 取景层优先用页级层（[LocalPageGlassBackdropState]）：页面内容绘制在层内、按钮在层外，
 * 采样无自采样环；页面层未注册时回落无采样柔光板。
 *
 * @param size 圆形直径（默认 48dp，与底栏乘车码钮同款）。
 * @param enabled 禁用态用半透明表达（miuix GlassIconButton 无 enabled 参数）。
 * @param plateColor 玻璃层下垫的圆形底板色。底栏圆钮夹在 GlassBar 里，采样的页级 backdrop
 *   在该处只有页面底色，玻璃折射后与底栏同色 → 只剩阴影看不见圆底；传 top bar fill
 *   同色的 surfaceContainerHigh 即可找回底板。顶栏按钮自身有 header fill，无需传。
 */
@Composable
fun GlassCircleIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    enabled: Boolean = true,
    plateColor: Color? = null,
    content: @Composable () -> Unit,
) {
    val backdrop = LocalPageGlassBackdropState.current?.current
    val alphaModifier = Modifier.alpha(if (enabled) 1f else 0.4f)
    if (plateColor != null) {
        // 垫板在玻璃层下面：玻璃仍有柔光采样，但底色不会与底栏融成一片
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(plateColor)
                .then(alphaModifier),
            contentAlignment = Alignment.Center,
        ) {
            GlassIconButton(
                onClick = onClick,
                backdrop = backdrop,
                size = size,
            ) {
                content()
            }
        }
    } else {
        GlassIconButton(
            onClick = onClick,
            backdrop = backdrop,
            size = size,
            modifier = modifier
                .size(size)
                .then(alphaModifier),
        ) {
            content()
        }
    }
}
