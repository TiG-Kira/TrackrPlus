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
import com.trackr.core.designsystem.theme.TrackrTheme
import com.trackr.core.designsystem.ui.LocalTopBarGlassBackdrop
import com.trackr.core.designsystem.ui.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.glass.GlassTopAppBar as MiuixGlassTopAppBar
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import kotlinx.coroutines.launch
import kotlin.math.roundToInt




/**
 * 追客+ 顶栏：miuix 标准玻璃顶栏 [MiuixGlassTopAppBar]（`top.yukonga.miuix.kmp.glass.GlassTopAppBar`），
 * 与「设置」页同款：大标题随滚动收起 / 展开（`expandable = true`），玻璃底带随折叠渐显，
 * 导航 / 操作按钮用 miuix 标准 [top.yukonga.miuix.kmp.glass.GlassIconButton]（44dp 玻璃胶囊、
 * 12dp 栏内缩，间隔与 Kiba 一致的 miuix 默认值）。
 *
 * 浮起判定（按钮柔光底板何时浮现）：rc06 内部用 `contentOffset < -1f` 推导——它要求内容真的
 * 滚进顶栏下方；但线路详情这类「内容不动、顶栏自己收」的页面 contentOffset 恒为 0，底板永不
 * 浮现。这里改用显式 [MiuixGlassTopAppBar] `isContentScrolled` 重载：顶栏开始收起（heightOffset
 * 偏移）或内容滚入（contentOffset / overscroll）任一成立即浮起。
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
    val backdrop = LocalTopBarGlassBackdrop.current
    // Kiba 同款思路：折叠后的顶栏 band 走 miuix 官方渐进纹理模糊（ProgressiveBlur.Top，
    // curve 0.6，半径用官方默认 32dp；底栏渐隐按 Kiba 同参用 Bottom curve 0.3 / 80f）。
    // 运行时着色器不可用时 miuix 会自动忽略该开关，只保留原来的渐隐底板；
    // 这里提前收窄为 null 条件，避免无意义地创建取景层。
    val progressiveBlur = backdrop != null && isRuntimeShaderSupported()
    MiuixGlassTopAppBar(
        title = title,
        subtitle = subtitle,
        expandable = true,
        progressiveBlur = progressiveBlur,
        backdrop = backdrop,
        isContentScrolled = rememberGlassFloating(scrollBehavior).value,
        scrollBehavior = scrollBehavior?.miuixBehavior,
        modifier = modifier.fillMaxWidth(),
        navigationIcon = navigationIcon,
        actions = actions,
        // 折叠时的大标题模糊是逐帧变化的 RenderEffect（BlurEffect）：在滑动首帧会撞上
        // shader 编译 / 分层分配，Kiba 也显式关掉它（标题本身已有位移 + 淡出）。
        // 渐进模糊带的 RenderEffect 是固定参数的（不随滚动重建），不受此影响。
        titleBlurRadius = 0.dp,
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
    /**
     * 折叠带实色底（scrim）的强度，1f = miuix 默认实色带。
     * 个别页面（如线路详情）需要把折叠顶栏透明化、让 progressiveBlur 的模糊纹理透出来时调低此值。
     */
    bandBackgroundAlpha: () -> Float = { 1f },
) {
    val backdrop = LocalTopBarGlassBackdrop.current
    val progressiveBlur = backdrop != null && isRuntimeShaderSupported()
    Box(modifier = modifier.fillMaxWidth()) {
        MiuixGlassTopAppBar(
            // 收缩态：富文本时置空内部紧凑标题，由 MiuixCompactRichTitle 叠放；
            // 展开态：富大标题时给一个空格占位——保持内部大标题的高度测量（heightOffsetLimit）
            // 与滚动机制，视觉由 MiuixLargeRichTitle 按 miuix 同款口径复刻
            title = if (title == null) largeTitle else "",
            largeTitle = if (largeTitleContent != null) " " else largeTitle,
            expandable = true,
            progressiveBlur = progressiveBlur,
            backdrop = backdrop,
            isContentScrolled = rememberGlassFloating(scrollBehavior).value,
            scrollBehavior = scrollBehavior?.miuixBehavior,
            modifier = Modifier.fillMaxWidth(),
            navigationIcon = navigationIcon,
            actions = actions,
            titleBlurRadius = 0.dp,
            backgroundAlpha = bandBackgroundAlpha,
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

/**
 * 玻璃按钮「浮起」判定：内容滚入顶栏下方（rc06 默认口径）**或**顶栏自身开始收起。
 * 顶栏收起在 exitUntilCollapsed 的 pre-scroll 里消化，`contentOffset` 不动——只用 rc06
 * 默认推导的话，「内容不动、顶栏自己收」的页面（线路详情）底板永远不会浮现。
 * derivedStateOf 包一层：只在布尔翻转时通知重组，滚动逐帧变化不触发。
 */
@Composable
private fun rememberGlassFloating(scrollBehavior: TopAppBarScrollBehavior?): State<Boolean> =
    remember(scrollBehavior) {
        derivedStateOf {
            scrollBehavior?.state?.let { state ->
                state.contentOffset < -1f || state.overscrollOffset < -1f || state.heightOffset < -1f
            } ?: false
        }
    }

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
