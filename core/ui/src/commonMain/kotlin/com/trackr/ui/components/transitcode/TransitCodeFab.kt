package com.trackr.ui.components.transitcode

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.trackr.core.designsystem.theme.TrackrTheme
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.glass.GlassIconButton
import com.trackr.core.designsystem.ui.LocalPageGlassBackdropState

/**
 * 「乘车码」悬浮按钮的展开 / 缩小状态（v3 历史形态）。
 *
 * 底栏尾巴已统一为纯图标圆钮（切页签几何不变，消除强制刷新感），本状态的展开 / 缩小
 * 不再影响渲染；保留类型与 Saver 以兼容既有调用方与测试。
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
 * 「乘车码」悬浮按钮（追客+：统一 48dp 圆形玻璃钮，仅图标，不显示文字）。
 * 底栏收窄态与展开态同形，采样页级取景层；无取景层回落 miuix 无采样柔光板。
 */
@Composable
fun TransitCodeFab(
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassIconButton(
        onClick = onClick,
        backdrop = LocalPageGlassBackdropState.current?.safeGlassBackdrop,
        size = 48.dp,
        modifier = modifier
            .height(48.dp)
            .width(48.dp)
            .testTag(TRANSIT_CODE_FAB_TAG)
            .semantics { contentDescription = TRANSIT_CODE_LABEL },
    ) {
        TrackrTheme.icons.Qr(contentDescription = null, tint = MiuixTheme.colorScheme.primary, size = 24.dp)
    }
}

private const val TRANSIT_CODE_LABEL = "乘车码"
