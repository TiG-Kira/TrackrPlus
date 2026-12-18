package com.trackr.ui.components.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import com.trackr.core.designsystem.ui.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.trackr.ui.bottombar.LocalGlassBackdrop
import top.yukonga.miuix.kmp.glass.GlassTopAppBar as MiuixGlassTopAppBar
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * 追客+ 顶栏：miuix 标准玻璃顶栏 [MiuixGlassTopAppBar]（`top.yukonga.miuix.kmp.glass.GlassTopAppBar`），
 * 与「设置」页同款：大标题随滚动收起 / 展开（`expandable = true`），玻璃底带随折叠渐显，
 * 导航 / 操作按钮用 miuix 标准 [top.yukonga.miuix.kmp.glass.GlassIconButton]（44dp 玻璃胶囊、
 * 12dp 栏内缩，间隔与 Kiba 一致的 miuix 默认值）。
 *
 * 折叠接线由页面负责：`Scaffold(modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection))`
 * 或交给 miuix [com.trackr.ui.components.common.TrackrPullToRefreshBox] 的
 * `topAppBarScrollBehavior` 统一委派（首页公交 / 线路详情）。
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

/**
 * 富文本标题变体（见主 KDoc）。
 *
 * - [title]：收缩态富文本（城市胶囊 / 计数徽标）。`null` 时交给 miuix 内部渲染标准紧凑标题
 *   （title3 / Medium / 居中 / spring 浮现）。非空时 miuix 内部紧凑标题置空，由
 *   [MiuixCompactRichTitle] 按 miuix 收缩态口径叠放：52dp 行居中、`collapsedFraction×3 ≥ 1`
 *   触发、与 miuix 相同的 spring（浮现 0.3s 临界阻尼 / 消隐 0.15s）alpha + translationY(20px)。
 * - [largeTitleContent]：展开态富文本大标题（共享元素 morph 目标）。`null` 时交给 miuix
 *   内部渲染 `largeTitle` 字符串。非空时 miuix 内部大标题用空格占位（保持 heightOffsetLimit
 *   测量与滚动机制），由 [MiuixLargeRichTitle] 按 miuix 展开态口径复刻：顶部留 52dp 折叠
 *   高度、横向 26dp（`TitlePadding`），随 `heightOffset` 上移、`1 − collapsedFraction×3` 淡出。
 */
@Composable
fun TrackrMiuixTopBar(
    largeTitle: String,
    modifier: Modifier = Modifier,
    title: (@Composable () -> Unit)? = null,
    largeTitleContent: (@Composable () -> Unit)? = null,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    scrollBehavior: TopAppBarScrollBehavior? = null,
) {
    Box(modifier = modifier.fillMaxWidth()) {
        MiuixGlassTopAppBar(
            // 收缩态：富文本时置空内部紧凑标题，由 MiuixCompactRichTitle 叠放；
            // 展开态：富大标题时给一个空格占位——保持内部大标题的高度测量（heightOffsetLimit）
            // 与滚动机制，视觉由 MiuixLargeRichTitle 按 miuix 同款口径复刻
            title = if (title == null) largeTitle else "",
            largeTitle = if (largeTitleContent != null) " " else largeTitle,
            expandable = true,
            backdrop = LocalGlassBackdrop.current,
            scrollBehavior = scrollBehavior?.miuixBehavior,
            modifier = Modifier.fillMaxWidth(),
            navigationIcon = navigationIcon,
            actions = actions,
        )
        if (title != null) {
            MiuixCompactRichTitle(
                scrollBehavior = scrollBehavior,
                content = title,
                modifier = Modifier.matchParentSize(),
            )
        }
        if (largeTitleContent != null && scrollBehavior != null) {
            MiuixLargeRichTitle(
                scrollBehavior = scrollBehavior,
                content = largeTitleContent,
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}

/**
 * miuix 收缩态复刻（富文本紧凑标题）：52dp 行内居中；`collapsedFraction×3 ≥ 1` 翻转触发
 * spring 动画（alpha 0↔1、translationY 20px↔0），参数对齐 miuix `TopAppBar` 内部实现
 * （folmeSpring damping 1.0，show response 0.3s ≈ stiffness 439、hide 0.15s ≈ 1755）。
 */
@Composable
private fun MiuixCompactRichTitle(
    scrollBehavior: TopAppBarScrollBehavior?,
    content: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visible = if (scrollBehavior != null) {
        val behavior = scrollBehavior
        remember(behavior) {
            derivedStateOf { behavior.state.collapsedFraction * 3f >= 1f }
        }.value
    } else {
        true
    }
    val alpha = remember { Animatable(if (visible) 1f else 0f) }
    val translationY = remember { Animatable(if (visible) 0f else 20f) }
    LaunchedEffect(visible) {
        if (visible) {
            val showSpec = spring<Float>(dampingRatio = 1f, stiffness = 439f)
            launch { alpha.animateTo(1f, showSpec) }
            launch { translationY.animateTo(0f, showSpec) }
        } else {
            val hideSpec = spring<Float>(dampingRatio = 1f, stiffness = 1755f)
            launch { alpha.animateTo(0f, hideSpec) }
            launch { translationY.animateTo(20f, hideSpec) }
        }
    }
    Box(
        modifier = modifier
            .windowInsetsPadding(WindowInsets.statusBars)
            .height(MiuixTopBarCollapsedHeight)
            .graphicsLayer {
                this.alpha = alpha.value
                this.translationY = translationY.value
            },
    ) {
        Box(modifier = Modifier.align(Alignment.Center)) { content() }
    }
}

/**
 * miuix 展开态复刻（富文本大标题）：状态栏下先留 52dp 折叠高度，横向 `TitlePadding`(26dp)；
 * 内容随 `heightOffset` 上移（与 miuix 大标题同源位移），`1 − collapsedFraction×3` 淡出。
 * 位移与透明度都在布局 / 绘制阶段读取 state，滚动时不触发重组。
 */
@Composable
private fun MiuixLargeRichTitle(
    scrollBehavior: TopAppBarScrollBehavior,
    content: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val behavior = scrollBehavior.miuixBehavior
    Box(
        modifier = modifier
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(
                top = MiuixTopBarCollapsedHeight,
                start = MiuixTopBarTitlePadding,
                end = MiuixTopBarTitlePadding,
            ),
    ) {
        Column(
            modifier = Modifier
                .offset { IntOffset(0, behavior.state.heightOffset.roundToInt()) }
                .graphicsLayer {
                    val fade = (behavior.state.collapsedFraction * 3f).coerceIn(0f, 1f)
                    alpha = 1f - fade
                },
        ) {
            content()
        }
    }
}

/** miuix `TopAppBarDefaults.CollapsedHeight`。 */
private val MiuixTopBarCollapsedHeight = 52.dp

/** miuix `TopAppBarDefaults.TitlePadding`。 */
private val MiuixTopBarTitlePadding = 26.dp

/** 大标题顶栏（原 `LargeTopAppBar` 的 miuix 玻璃实现，形态与 [TrackrMiuixTopBar] 一致）。 */
@Composable
fun TrackrMiuixLargeTopBar(
    largeTitle: String,
    modifier: Modifier = Modifier,
    title: (@Composable () -> Unit)? = null,
    largeTitleContent: (@Composable () -> Unit)? = null,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    scrollBehavior: TopAppBarScrollBehavior? = null,
) {
    TrackrMiuixTopBar(
        largeTitle = largeTitle,
        title = title,
        largeTitleContent = largeTitleContent,
        modifier = modifier,
        navigationIcon = navigationIcon,
        actions = actions,
        scrollBehavior = scrollBehavior,
    )
}
