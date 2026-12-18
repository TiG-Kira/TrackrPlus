package com.trackr.ui.components.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import com.trackr.core.designsystem.ui.TopAppBarColors
import com.trackr.core.designsystem.ui.TopAppBarDefaults
import com.trackr.core.designsystem.ui.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.trackr.ui.bottombar.LocalGlassBackdrop
import top.yukonga.miuix.kmp.glass.GlassTopAppBar as MiuixGlassTopAppBar

/**
 * 追客+ 顶栏：miuix 标准玻璃顶栏 [MiuixGlassTopAppBar]（`top.yukonga.miuix.kmp.glass.GlassTopAppBar`，
 * 玻璃底带 + GlassIconButton 圆形按钮体系），外层保留原 `TopAppBar` 参数形态以兼容既有页面调用。
 *
 * 页面标题是富文本 Composable（如首页的「城市选择胶囊」、定时的计数徽标），玻璃顶栏的标题
 * 是字符串参数，因此玻璃顶栏占位后由本组件在同一高度叠加标题内容，并按导航按钮 / 操作按钮
 * 的实测宽度避让。
 *
 * 滚动折叠：传入 [scrollBehavior] 时交给玻璃顶栏托管（`expandable = false` 会把折叠区间钉在
 * 0，滚动全部直达列表；玻璃底带随滚动渐显）。
 */
@Composable
fun TrackrMiuixTopBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    @Suppress("UNUSED_PARAMETER") expandedHeight: Dp = 64.dp,
    @Suppress("UNUSED_PARAMETER") windowInsets: WindowInsets = TopAppBarDefaults.windowInsets(),
    @Suppress("UNUSED_PARAMETER") colors: TopAppBarColors = TopAppBarDefaults.topAppBarColors(),
    scrollBehavior: TopAppBarScrollBehavior? = null,
) {
    val density = LocalDensity.current
    var navPx by remember { mutableStateOf(0) }
    var actionsPx by remember { mutableStateOf(0) }
    val navWidth: Dp = if (navPx > 0) with(density) { navPx.toDp() } else 0.dp
    val actionsWidth: Dp = if (actionsPx > 0) with(density) { actionsPx.toDp() } else 0.dp
    val startPadding = if (navWidth > 0.dp) navWidth + 4.dp else 16.dp
    val endPadding = if (actionsWidth > 0.dp) actionsWidth + 8.dp else 16.dp

    Box(modifier = modifier.fillMaxWidth()) {
        MiuixGlassTopAppBar(
            title = "",
            expandable = false,
            backdrop = LocalGlassBackdrop.current,
            scrollBehavior = scrollBehavior?.miuixBehavior,
            modifier = Modifier.fillMaxWidth(),
            navigationIcon = {
                Box(Modifier.onGloballyPositioned { navPx = it.size.width }) { navigationIcon() }
            },
            actions = {
                Box(Modifier.onGloballyPositioned { actionsPx = it.size.width }) {
                    Row(verticalAlignment = Alignment.CenterVertically, content = actions)
                }
            },
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = startPadding, end = endPadding)
            ) {
                title()
            }
        }
    }
}

/** 大标题顶栏（原 `LargeTopAppBar` 的 miuix 玻璃实现，形态与 [TrackrMiuixTopBar] 一致）。 */
@Composable
fun TrackrMiuixLargeTopBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    expandedHeight: Dp = 152.dp,
    windowInsets: WindowInsets = TopAppBarDefaults.windowInsets(),
    colors: TopAppBarColors = TopAppBarDefaults.topAppBarColors(),
    scrollBehavior: TopAppBarScrollBehavior? = null,
) {
    TrackrMiuixTopBar(
        title = title,
        modifier = modifier,
        navigationIcon = navigationIcon,
        actions = actions,
        expandedHeight = expandedHeight,
        windowInsets = windowInsets,
        colors = colors,
        scrollBehavior = scrollBehavior,
    )
}
