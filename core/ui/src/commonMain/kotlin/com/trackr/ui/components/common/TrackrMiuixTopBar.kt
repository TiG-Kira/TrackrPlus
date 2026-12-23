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
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.TopAppBarDefaults as MiuixTopAppBarDefaults
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.blur.progressiveTextureBlur
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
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
    /**
     * 折叠带是否「透明化」：只保留 miuix 的渐进模糊（progressive blur），去掉实色 scrim。
     * 详见 [GlassTopBarShell]。
     */
    transparentBand: Boolean = true,
) {
    val backdrop = LocalTopBarGlassBackdrop.current
    // Kiba 同款思路：折叠后的顶栏 band 走 miuix 官方渐进纹理模糊（ProgressiveBlur.Top，
    // curve 0.6，半径用官方默认 32dp；底栏渐隐按 Kiba 同参用 Bottom curve 0.3 / 80f）。
    // 运行时着色器不可用时 miuix 会自动忽略该开关，只保留原来的渐隐底板；
    // 这里提前收窄为 null 条件，避免无意义地创建取景层。
    val progressiveBlur = backdrop != null && isRuntimeShaderSupported()
    GlassTopBarShell(
        modifier = modifier,
        scrollBehavior = scrollBehavior,
        transparentBand = transparentBand,
    ) {
        MiuixGlassTopAppBar(
            title = title,
            subtitle = subtitle,
            expandable = true,
            progressiveBlur = progressiveBlur,
            backdrop = backdrop,
            isContentScrolled = rememberGlassFloating(scrollBehavior).value,
            scrollBehavior = scrollBehavior?.miuixBehavior,
            modifier = Modifier.fillMaxWidth(),
            navigationIcon = navigationIcon,
            actions = actions,
            // 折叠时的大标题模糊是逐帧变化的 RenderEffect（BlurEffect）：在滑动首帧会撞上
            // shader 编译 / 分层分配，Kiba 也显式关掉它（标题本身已有位移 + 淡出）。
            // 渐进模糊带的 RenderEffect 是固定参数的（不随滚动重建），不受此影响。
            titleBlurRadius = 0.dp,
            // miuix 内建 band 的实色 scrim 被关掉（见 [GlassTopBarShell]），模糊层改由自绘承担。
            backgroundAlpha = if (transparentBand && progressiveBlur) ({ 0f }) else ({ 1f }),
        )
    }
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
     * 折叠带是否「透明化」：只保留 miuix 的渐进模糊（progressive blur），去掉实色 scrim。
     * 详见 [GlassTopBarShell]。
     */
    transparentBand: Boolean = true,
) {
    val backdrop = LocalTopBarGlassBackdrop.current
    val progressiveBlur = backdrop != null && isRuntimeShaderSupported()
    Box(modifier = modifier.fillMaxWidth()) {
        GlassTopBarShell(
            modifier = Modifier.fillMaxWidth(),
            scrollBehavior = scrollBehavior,
            transparentBand = transparentBand,
        ) {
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
                // miuix 内建 band 的实色 scrim 被关掉（见 [GlassTopBarShell]），模糊层改由自绘承担。
                backgroundAlpha = if (transparentBand && progressiveBlur) ({ 0f }) else ({ 1f }),
            )
        }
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
 * 顶栏外壳：把 miuix 内建 band 的「实色 scrim」拆掉，只保留**渐进模糊**。
 *
 * ## 为什么必须自绘
 *
 * miuix rc06 的 `ProgressiveTopAppBarBand` 把两层东西焊在同一个 alpha 上：
 * `alpha = bandProgress × backgroundAlpha`，其中
 *
 * - `bandProgress` = 折叠进度（`collapsedFraction`）；
 * - 渐进模糊层 = `progressiveTextureBlur(backdrop, ProgressiveBlur.Top, 32dp)`；
 * - 实色 scrim = `drawRect(Brush.verticalGradient(surface.copy(alpha = 0.56f) → Transparent))`。
 *
 * `scrimBrush` 硬编码在 private 函数里，公开参数（`progressiveBlur` / `bandBrush` /
 * `backgroundAlpha`）**无法只关 scrim 而留模糊**：`backgroundAlpha = 0f` 会把模糊一起关掉。
 * 改 `MiuixTheme.colorScheme.surface` 也不行——scrim 用的是 `surface.copy(alpha = 0.56f)`，
 * `Color.copy(alpha=)` 会**覆盖** alpha 保留 RGB，surface 设成 `Color.Transparent` 只会得到
 * 一层 56% 的**黑色**雾，比原来的实色栏更糟。
 *
 * 所以这里让 miuix 内建 band 整体不绘制（`backgroundAlpha = { 0f }`），再按 miuix 的口径
 * **自绘一条只含渐进模糊的 band**：
 *
 * - 模糊参数与 miuix 完全一致：`ProgressiveBlur.Top.copy(startFraction = 0f, curve = 0.6f)`、
 *   半径 `GlassTopAppBarDefaults.ProgressiveBlurRadius`（32dp）；
 * - band 高度口径与 miuix `GlassTopAppBarLayout` 的 progressive 分支逐行对齐
 *   （`coveredHeight + BandOverhang`，`coveredHeight` 随 `heightOffset` 变化），
 *   保证模糊渐隐的位置和 miuix 一致；
 * - 透明度沿用 miuix 的 `bandProgress`（`collapsedFraction`），折叠时渐显、展开时归零。
 *
 * 顶栏的玻璃按钮仍走 miuix 自己的采样链路（`progressiveBackdrop`），不受影响。
 */
@Composable
private fun GlassTopBarShell(
    modifier: Modifier,
    scrollBehavior: TopAppBarScrollBehavior?,
    transparentBand: Boolean,
    content: @Composable () -> Unit,
) {
    val backdrop = LocalTopBarGlassBackdrop.current
    // 没有取景层 / 不支持运行时着色器时无从模糊，退回 miuix 默认的实色渐隐带。
    if (!transparentBand || backdrop == null || !isRuntimeShaderSupported()) {
        Box(modifier = modifier.fillMaxWidth()) { content() }
        return
    }

    // 折叠进度（与 miuix `bandProgress` 同源：`collapsedFraction`）。
    // 用 derivedStateOf 把它压成「绘制期读取」——逐帧变化只触发图层失效，不触发重组。
    val bandProgress = remember(scrollBehavior) {
        derivedStateOf { (scrollBehavior?.state?.collapsedFraction ?: 0f).coerceIn(0f, 1f) }
    }
    // 布尔量只在翻转时通知重组：band 完全不生效时连 RenderEffect 都不用开。
    val bandActive = remember(scrollBehavior) {
        derivedStateOf { (scrollBehavior?.state?.collapsedFraction ?: 0f) > 0.001f }
    }
    // `WindowInsets.systemBars` 是 @Composable getter（依赖 WindowInsetsHolder），必须在组合期读取；
    // 拿到对象后 `getTop()` 可在测量期调用，inset 变化时仍能取到最新值。
    val systemBarInsets = WindowInsets.systemBars

    Layout(
        modifier = modifier.fillMaxWidth(),
        content = {
            // band：只有渐进模糊，没有实色 scrim。
            Box(
                modifier = Modifier
                    .graphicsLayer { alpha = bandProgress.value }
                    .progressiveTextureBlur(
                        backdrop = backdrop,
                        shape = RectangleShape,
                        gradient = ProgressiveBlur.Top.copy(startFraction = 0f, curve = 0.6f),
                        blurRadius = GlassTopAppBarDefaults.ProgressiveBlurRadius.value,
                        enabled = bandActive.value,
                    ),
            )
            content()
        },
    ) { measurables, constraints ->
        // 前景先量：band 与前景共用这一趟测量，顺序与 miuix `GlassTopAppBarLayout` 一致。
        val foreground = measurables[1].measure(constraints.copy(minWidth = 0, minHeight = 0))
        val width = foreground.width.coerceIn(constraints.minWidth, constraints.maxWidth)
        val height = foreground.height.coerceIn(constraints.minHeight, constraints.maxHeight)

        // —— band 高度：逐行对齐 miuix `GlassTopAppBarLayout` 的 progressive 分支 ——
        val density = this
        val collapsedHeightPx = with(density) { MiuixTopAppBarDefaults.CollapsedHeight.toPx() }
        val topInsetPx = systemBarInsets.getTop(density)
        val state = scrollBehavior?.state
        val coveredHeight = if (state != null) {
            val limit = state.heightOffsetLimit
            if (limit <= 0f && limit >= -height.toFloat()) {
                val offset = state.heightOffset
                val boundedOffset = if (offset.isNaN()) 0f else offset.coerceIn(limit, 0f)
                (height.toFloat() + limit - boundedOffset).coerceAtLeast(collapsedHeightPx)
            } else {
                maxOf(height.toFloat(), topInsetPx + collapsedHeightPx)
            }
        } else {
            maxOf(height.toFloat(), topInsetPx + collapsedHeightPx)
        }
        val bandHeight = (coveredHeight + with(density) { GlassTopAppBarDefaults.BandOverhang.toPx() })
            .roundToInt()

        val background = measurables[0].measure(Constraints.fixed(width, bandHeight))
        // 向 Scaffold 上报「当前视觉高度」而不是恒定的展开高度。
        //
        // miuix 的折叠是 offset 机制（heightOffset 从 0 负向走到 heightOffsetLimit），
        // 顶栏测量高度始终是展开态高度 → Scaffold 的 innerPadding.top 不随折叠变小
        // → 页面内容永远避让到展开态下沿。顶栏收窄后，收窄下沿到展开下沿之间就成了
        // 一片没有内容的空白（只有页面底色），看起来就是一条「实体顶栏」；而且那片
        // 区域的取景层里没有任何内容，渐进模糊也就无从谈起。
        //
        // 这里把上报高度收到「顶栏当前视觉高度」，innerPadding.top 随折叠同步变小：
        // 内容始终贴着顶栏下沿，滚动时内容能进入顶栏区域被渐进模糊采样。
        // miuix Scaffold 不裁剪顶栏，缩小上报高度不影响顶栏自身的绘制。
        val collapseOffset = state?.heightOffset?.takeIf { !it.isNaN() } ?: 0f
        val collapsedTotalPx = (topInsetPx + collapsedHeightPx).roundToInt()
        val visualHeight = (height + collapseOffset.roundToInt())
            .coerceIn(collapsedTotalPx.coerceAtMost(height), height)
        layout(width, visualHeight) {
            background.placeRelative(0, 0)
            foreground.placeRelative(0, 0)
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
