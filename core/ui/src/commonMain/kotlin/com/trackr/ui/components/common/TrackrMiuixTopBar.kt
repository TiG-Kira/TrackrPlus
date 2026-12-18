package com.trackr.ui.components.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import com.trackr.core.designsystem.ui.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.trackr.ui.bottombar.LocalGlassBackdrop
import top.yukonga.miuix.kmp.glass.GlassTopAppBar as MiuixGlassTopAppBar
import top.yukonga.miuix.kmp.basic.TopAppBarDefaults as MiuixTopAppBarDefaults

/**
 * 追客+ 顶栏：miuix 标准玻璃顶栏 [MiuixGlassTopAppBar]（`top.yukonga.miuix.kmp.glass.GlassTopAppBar`），
 * 与「设置」页同款：大标题随滚动收起 / 展开（`expandable = true`），玻璃底带随折叠渐显，
 * 导航 / 操作按钮用 miuix 标准 [top.yukonga.miuix.kmp.glass.GlassIconButton]（44dp 玻璃胶囊、
 * 12dp 栏内缩，间隔与 Kiba 一致的 miuix 默认值）。
 *
 * 折叠接线由页面负责：`Scaffold(modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection))`
 * 或交给 miuix [com.trackr.ui.components.common.TrackrPullToRefreshBox] 的
 * `topAppBarScrollBehavior` 统一委派（首页公交）。
 *
 * 标题是富文本 Composable 时（首页「城市胶囊」、定时计数徽标、共享元素标题），用第二个重载：
 * [largeTitle] 文本驱动折叠区间，收起后在紧凑行（52dp）叠放 [title] 内容，透明度跟随
 * `collapsedFraction`——展开态只见 miuix 大标题，收起态只见富文本标题。
 */
@Composable
fun TrackrMiuixTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String = "",
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    scrollBehavior: TopAppBarScrollBehavior? = null,
) {
    MiuixGlassTopAppBar(
        title = title,
        subtitle = subtitle,
        expandable = true,
        backdrop = LocalGlassBackdrop.current,
        scrollBehavior = scrollBehavior?.miuixBehavior,
        modifier = modifier.fillMaxWidth(),
        navigationIcon = navigationIcon,
        actions = actions,
    )
}

/** 富文本标题变体（见主 KDoc）：[largeTitle] 驱动折叠区间，收起后叠放 [title]。 */
@Composable
fun TrackrMiuixTopBar(
    title: @Composable () -> Unit,
    largeTitle: String,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    scrollBehavior: TopAppBarScrollBehavior? = null,
) {
    Box(modifier = modifier.fillMaxWidth()) {
        MiuixGlassTopAppBar(
            title = "",
            largeTitle = largeTitle,
            expandable = true,
            backdrop = LocalGlassBackdrop.current,
            scrollBehavior = scrollBehavior?.miuixBehavior,
            modifier = Modifier.fillMaxWidth(),
            navigationIcon = navigationIcon,
            actions = actions,
        )
        val collapsedAlpha = if (scrollBehavior != null) {
            scrollBehavior.state.collapsedFraction.coerceIn(0f, 1f)
        } else {
            1f
        }
        Box(modifier = Modifier.matchParentSize()) {
            Box(
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .height(MiuixTopAppBarDefaults.CollapsedHeight)
                    .graphicsLayer { alpha = collapsedAlpha },
            ) {
                Box(modifier = Modifier.align(Alignment.CenterStart).padding(horizontal = 16.dp)) {
                    title()
                }
            }
        }
    }
}

/** 大标题顶栏（原 `LargeTopAppBar` 的 miuix 玻璃实现，形态与 [TrackrMiuixTopBar] 一致）。 */
@Composable
fun TrackrMiuixLargeTopBar(
    title: @Composable () -> Unit,
    largeTitle: String,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    scrollBehavior: TopAppBarScrollBehavior? = null,
) {
    TrackrMiuixTopBar(
        title = title,
        largeTitle = largeTitle,
        modifier = modifier,
        navigationIcon = navigationIcon,
        actions = actions,
        scrollBehavior = scrollBehavior,
    )
}
