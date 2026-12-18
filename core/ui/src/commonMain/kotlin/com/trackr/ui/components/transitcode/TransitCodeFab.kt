package com.trackr.ui.components.transitcode

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trackr.core.designsystem.theme.TrackrTheme
import com.trackr.ui.bottombar.LocalBottomBarCollapseFraction
import com.trackr.ui.bottombar.LocalGlassBackdrop
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 「乘车码」悬浮按钮的展开 / 缩小（v3：往下滑缩成只有图标，往上滑展开）。
 *
 * 把 [nestedScrollConnection] 挂在列表外层（`Modifier.nestedScroll`），按列表实际滚动的方向切换。
 * 手指上推（内容往下翻）缩小；手指下拉（往回翻、或在顶部继续下拉）展开。
 */
@Stable
class TransitCodeFabState(initiallyExpanded: Boolean = true) {

    var expanded: Boolean by mutableStateOf(initiallyExpanded)
        private set

    val nestedScrollConnection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            onScrolled(consumedY = consumed.y, availableY = available.y)
            return Offset.Zero
        }
    }

    /** 列表滚了一段：[consumedY] < 0 是内容往下翻，> 0 是往回翻；[availableY] > 0 是在顶部还在往下拉 */
    fun onScrolled(consumedY: Float, availableY: Float = 0f) {
        if (consumedY < -SCROLL_THRESHOLD_PX) {
            expanded = false
        } else if (consumedY > SCROLL_THRESHOLD_PX || availableY > SCROLL_THRESHOLD_PX) {
            expanded = true
        }
    }

    companion object {
        /** 小于这个距离（px）的抖动不切换 */
        const val SCROLL_THRESHOLD_PX = 8f

        val Saver: Saver<TransitCodeFabState, Boolean> = Saver(
            save = { it.expanded },
            restore = { TransitCodeFabState(initiallyExpanded = it) }
        )
    }
}

@Composable
fun rememberTransitCodeFabState(): TransitCodeFabState =
    rememberSaveable(saver = TransitCodeFabState.Saver) { TransitCodeFabState() }

/** 测试和 UI 自动化找按钮用 */
const val TRANSIT_CODE_FAB_TAG = "transit_code_fab"

/**
 * 「乘车码」悬浮按钮（追客+：miuix glass 胶囊按钮，`glassPanel` 采样页面取景层，
 * 主色图标与文字；无取景层 / 低版本系统回落主题 surfaceContainer 胶囊）。
 *
 * 点击就打开。三种形态由动画平滑衔接：
 * 1. 展开：图标 + 「乘车码」文字（112dp 胶囊）；
 * 2. 列表下滑自动缩小：仅图标（48dp 胶囊）；
 * 3. 导航栏收缩为左端单格玻璃方时：强制缩为 48dp 方形，并随底栏收缩下沉到右下角同高对齐。
 */
@Composable
fun TransitCodeFab(
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val collapse = LocalBottomBarCollapseFraction.current
    val navCollapsed = collapse() > 0.5f
    val showLabel = expanded && !navCollapsed
    val motion = TrackrTheme.motion
    val width by animateDpAsState(
        targetValue = if (showLabel) 112.dp else 48.dp,
        animationSpec = if (motion.reducedMotion) snap() else spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "transitCodeFabWidth",
    )
    val tint = MiuixTheme.colorScheme.primary

    if (!showLabel) {
        // 收窄态 48dp 方形：miuix 标准 GlassIconButton（圆形玻璃按钮，玻璃材质 / 按压态
        // 由 miuix 内部裁剪，不存在涟漪溢出圆角的问题）。
        GlassIconButton(
            onClick = onClick,
            backdrop = LocalGlassBackdrop.current,
            size = 48.dp,
            modifier = modifier
                .height(48.dp)
                .width(48.dp)
                .testTag(TRANSIT_CODE_FAB_TAG)
                .semantics { contentDescription = TRANSIT_CODE_LABEL },
        ) {
            TrackrTheme.icons.Qr(contentDescription = null, tint = tint, size = 24.dp)
        }
    } else {
        TransitCodeGlassSurface(
            backdrop = LocalGlassBackdrop.current,
            onClick = onClick,
            modifier = modifier
                .height(48.dp)
                .width(width)
                .testTag(TRANSIT_CODE_FAB_TAG)
                .semantics { contentDescription = TRANSIT_CODE_LABEL },
        ) {
            Row(
                modifier = Modifier.fillMaxHeight().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                TrackrTheme.icons.Qr(contentDescription = null, tint = tint, size = 24.dp)
                Box(Modifier.width(6.dp))
                Text(
                    text = TRANSIT_CODE_LABEL,
                    color = tint,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}

private const val TRANSIT_CODE_LABEL = "乘车码"
