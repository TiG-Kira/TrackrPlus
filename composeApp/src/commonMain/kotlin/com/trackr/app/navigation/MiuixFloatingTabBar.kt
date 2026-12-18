package com.trackr.app.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.trackr.app.bottomTabLabel
import com.trackr.core.designsystem.resources.Res
import com.trackr.core.designsystem.resources.ic_bus
import com.trackr.core.designsystem.resources.ic_clock
import com.trackr.core.designsystem.resources.ic_person
import com.trackr.core.designsystem.resources.ic_qr_code
import com.trackr.core.designsystem.resources.ic_route
import com.trackr.core.navigation.ScreenKey
import com.trackr.ui.bottombar.LocalTransitCodeBarState
import org.jetbrains.compose.resources.vectorResource
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.foundation.layout.size
import kotlin.math.roundToInt

/** 底栏页签的展示数据（miuix 玻璃导航项需要 ImageVector 图标）。 */
@Immutable
internal data class GlassTabItem(
    val key: ScreenKey,
    val icon: ImageVector,
    val label: String,
)

/** 内容取景层（根内容挂 `.layerBackdrop`），底栏玻璃胶囊与收窄单格采样它。 */
internal val LocalGlassTabBarBackdrop = androidx.compose.runtime.staticCompositionLocalOf<Backdrop?> { null }

/** 收窄进度（读 [BarCollapseState.progress]，在绘制 / 布局相位读取，避免整树重组）。 */
internal val LocalGlassTabBarProgress = androidx.compose.runtime.staticCompositionLocalOf<() -> Float> { { 0f } }

/** 点击收窄后的左端单格胶囊 = 展开回底栏。 */
internal val LocalGlassTabBarExpand = androidx.compose.runtime.staticCompositionLocalOf<() -> Unit> { {} }

/**
 * 真正调用 miuix-glass 的 [top.yukonga.miuix.kmp.glass.GlassNavigationBar]（仅 Android 有产物）；
 * iOS 回退到 miuix-ui 的 FloatingNavigationBar。
 */
@Composable
internal expect fun PlatformGlassNavigationBar(
    items: List<GlassTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    backdrop: Backdrop?,
    selectedColor: Color,
    trailingAction: (@Composable () -> Unit)?,
    modifier: Modifier,
)

/** 收窄态左端单格：miuix glassPanel（`puredThinGlass` + Float 阴影 + 玻璃描边）。 */
@Composable
internal expect fun PlatformCompactGlassCell(
    icon: ImageVector,
    tint: Color,
    backdrop: Backdrop?,
    onClick: () -> Unit,
    modifier: Modifier,
)

/** 底栏底部渐隐蒙版；Android 上再叠 miuix 渐进纹理模糊（Backdrop 采样页面内容）。 */
@Composable
internal expect fun PlatformGlassScrim(
    backdrop: Backdrop?,
    fadeColor: Color,
    modifier: Modifier,
)

/**
 * 追客+ 浮动玻璃底栏（与 Kiba 同一套 miuix-glass 体系）：
 *
 * - 展开态：miuix [PlatformGlassNavigationBar]（GlassNavigationBar）+ 共享内容取景层
 *   `glassNavBackdrop`，玻璃胶囊直接采样页面内容折射；
 * - 底部渐隐：`PlatformGlassScrim`（surface 四段竖渐变镜像顶栏 + 渐进模糊），
 *   位于 bottomBar 槽内（取景层子树之外），高度随收窄同步收缩；
 * - 收窄态：整块展开栏交叉淡出，左端由 miuix `glassPanel` 自绘单格玻璃方接管
 *   （当前页图标高亮），几何与弹簧由 [BarCollapsePolicy] 驱动，底边钉在展开底栏底边；
 * - 点击左端单格 = 展开回两行。
 */
internal class MiuixFloatingTabBar : AppTabBar {
    override val collapsesOnScroll: Boolean = true
    override val initialContentHeight: Dp = 74.dp

    @Composable
    override fun Content(
        tabs: List<ScreenKey>,
        selected: ScreenKey,
        onSelect: (ScreenKey) -> Unit,
        modifier: Modifier,
    ) {
        val items = tabs.map { key ->
            GlassTabItem(key = key, icon = tabBarIcon(key), label = bottomTabLabel(key))
        }
        val selectedIndex = tabs.indexOf(selected).coerceAtLeast(0)
        val backdrop = LocalGlassTabBarBackdrop.current
        val progress = LocalGlassTabBarProgress.current
        val expand = LocalGlassTabBarExpand.current
        val codeState = LocalTransitCodeBarState.current
        val codeVisible = codeState?.visible == true
        val qrIcon = vectorResource(Res.drawable.ic_qr_code)
        val colors = MiuixTheme.colorScheme
        val density = LocalDensity.current
        val controlPx = with(density) { BarCollapsePolicy.CONTROL_DP.dp.toPx() }
        val gapPx = with(density) { BarCollapsePolicy.GAP_DP.dp.toPx() }
        val navInset = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
        var navFullHeightPx by remember { mutableIntStateOf(0) }
        val compactComposed by remember { derivedStateOf { progress() > 0.01f } }

        fun navFullHeight(): Int = navFullHeightPx.takeIf { it > 0 } ?: with(density) { 54.dp.roundToPx() }

        Box(modifier = modifier.fillMaxWidth()) {
            // 底部渐隐 + 渐进模糊：整块底栏区域；收窄时高度从整栈收缩到「导航行 + 24dp 余量」。
            // 画在 bottomBar 槽内（取景层子树之外），采样页面内容不会成环。
            Box(modifier = Modifier.matchParentSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .layout { measurable, constraints ->
                            val pV = BarCollapsePolicy.progress(progress())
                            val total = constraints.maxHeight.toFloat()
                            val target = navFullHeight() + with(density) { 24.dp.roundToPx() }
                            val targetH = BarCollapsePolicy
                                .lerp(total, target.toFloat(), pV)
                                .roundToInt()
                                .coerceAtLeast(0)
                            val placeable = measurable.measure(
                                Constraints(
                                    minWidth = constraints.maxWidth,
                                    maxWidth = constraints.maxWidth,
                                    minHeight = targetH,
                                    maxHeight = targetH,
                                ),
                            )
                            layout(constraints.maxWidth, constraints.maxHeight) {
                                placeable.place(0, total.roundToInt() - targetH)
                            }
                        },
                ) {
                    PlatformGlassScrim(
                        backdrop = backdrop,
                        fadeColor = colors.surface,
                        modifier = Modifier.matchParentSize(),
                    )
                }
            }
            // 行容器：左右各 24dp 内缩成浮动胶囊，底部让出系统导航栏高度。
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, bottom = navInset),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 12.dp),
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        // 展开态导航槽：宽度从全行收到左端方形胶囊（起点锚定左缘），
                        // 底边恒钉在展开底栏底边；容器高恒为固有高度，页面零跳动。
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .layout { measurable, constraints ->
                                    val p = BarCollapsePolicy.progress(progress())
                                    if (p <= 0.0001f) {
                                        val placeable = measurable.measure(constraints)
                                        val h = navFullHeightPx.takeIf { it > 0 } ?: placeable.height
                                        layout(constraints.maxWidth, h) { placeable.place(0, 0) }
                                    } else {
                                        val navH = navFullHeight().toFloat()
                                        val geom = collapseGeometry(
                                            p = p,
                                            rowWidthPx = constraints.maxWidth.toFloat(),
                                            navFullHeightPx = navH,
                                            controlPx = controlPx,
                                            gapPx = gapPx,
                                            tabsCount = items.size,
                                        )
                                        val placeable = measurable.measure(
                                            Constraints(
                                                minWidth = geom.capsuleWidth.roundToInt().coerceAtLeast(1),
                                                maxWidth = geom.capsuleWidth.roundToInt().coerceAtLeast(1),
                                                minHeight = geom.controlHeight.roundToInt().coerceAtLeast(1),
                                                maxHeight = geom.controlHeight.roundToInt().coerceAtLeast(1),
                                            ),
                                        )
                                        layout(constraints.maxWidth, navH.roundToInt()) {
                                            placeable.place(0, geom.top.roundToInt())
                                        }
                                    }
                                }
                                .onGloballyPositioned { coords ->
                                    if (BarCollapsePolicy.progress(progress()) < 0.01f && coords.size.height > 0) {
                                        navFullHeightPx = coords.size.height
                                    }
                                },
                        ) {
                            Box(
                                modifier = Modifier.graphicsLayer {
                                    alpha = BarCollapsePolicy.expandedContentAlpha(progress())
                                },
                            ) {
                                PlatformGlassNavigationBar(
                                    items = items,
                                    selectedIndex = selectedIndex,
                                    onSelect = { index -> items.getOrNull(index)?.let { onSelect(it.key) } },
                                    backdrop = backdrop,
                                    selectedColor = colors.primary,
                                    trailingAction = if (codeVisible && codeState != null) {
                                        {
                                            if (codeState.label != null) {
                                                // 乘车码：图标 + 文字的玻璃胶囊（缩小态自动变纯图标）。
                                                TransitCodeTabAction(
                                                    expanded = codeState.expanded,
                                                    onClick = { codeState.onClick?.invoke() },
                                                    modifier = codeState.testTag?.let { Modifier.testTag(it) }
                                                        ?: Modifier,
                                                )
                                            } else {
                                                // 纯图标尾巴（如定时页「新建定时」＋号）：miuix 标准
                                                // GlassIconButton 圆形玻璃按钮，与顶栏按钮同款。
                                                GlassIconButton(
                                                    onClick = { codeState.onClick?.invoke() },
                                                    backdrop = backdrop,
                                                    size = 48.dp,
                                                    modifier = codeState.testTag?.let { Modifier.testTag(it) }
                                                        ?: Modifier,
                                                ) {
                                                    Icon(
                                                        imageVector = codeState.icon ?: qrIcon,
                                                        contentDescription = null,
                                                        tint = colors.primary,
                                                        modifier = Modifier.size(24.dp),
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        null
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }

                        // 收窄态覆盖层：左端单格玻璃方（当前页图标高亮），点按展开回两行。
                        fun compactGeom(constraints: Constraints) = collapseGeometry(
                            p = BarCollapsePolicy.progress(progress()),
                            rowWidthPx = constraints.maxWidth.toFloat(),
                            navFullHeightPx = navFullHeight().toFloat(),
                            controlPx = controlPx,
                            gapPx = gapPx,
                            tabsCount = items.size,
                        )
                        if (compactComposed) {
                            val compactTab = items.getOrNull(selectedIndex) ?: items.firstOrNull()
                            if (compactTab != null) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .layout { measurable, constraints ->
                                            val geom = compactGeom(constraints)
                                            val placeable = measurable.measure(
                                                Constraints(
                                                    minWidth = geom.capsuleWidth.roundToInt().coerceAtLeast(1),
                                                    maxWidth = geom.capsuleWidth.roundToInt().coerceAtLeast(1),
                                                    minHeight = geom.controlHeight.roundToInt().coerceAtLeast(1),
                                                    maxHeight = geom.controlHeight.roundToInt().coerceAtLeast(1),
                                                ),
                                            )
                                            layout(constraints.maxWidth, navFullHeight()) {
                                                placeable.place(0, geom.top.roundToInt())
                                            }
                                        }
                                        .graphicsLayer {
                                            alpha = BarCollapsePolicy.compactContentAlpha(progress())
                                        },
                                ) {
                                    PlatformCompactGlassCell(
                                        icon = compactTab.icon,
                                        tint = colors.primary,
                                        backdrop = backdrop,
                                        onClick = expand,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                            // 收窄态右端：页面注册的尾巴单格玻璃方（乘车码二维码 / 新建定时＋号；
                            // Kiba 脱离控件同款几何：宽度从页签格收成 48dp 方形，与左胶囊同一底边线）。
                            if (codeVisible && codeState != null) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .layout { measurable, constraints ->
                                            val geom = compactGeom(constraints)
                                            val w = geom.searchWidth.roundToInt().coerceAtLeast(1)
                                            val placeable = measurable.measure(
                                                Constraints(
                                                    minWidth = w,
                                                    maxWidth = w,
                                                    minHeight = geom.controlHeight.roundToInt().coerceAtLeast(1),
                                                    maxHeight = geom.controlHeight.roundToInt().coerceAtLeast(1),
                                                ),
                                            )
                                            layout(constraints.maxWidth, navFullHeight()) {
                                                placeable.place(
                                                    constraints.maxWidth - w,
                                                    geom.top.roundToInt(),
                                                )
                                            }
                                        }
                                        .graphicsLayer {
                                            alpha = BarCollapsePolicy.searchAlpha(progress())
                                        },
                                ) {
                                    PlatformCompactGlassCell(
                                        icon = codeState.icon ?: qrIcon,
                                        tint = colors.primary,
                                        backdrop = backdrop,
                                        onClick = { codeState.onClick?.invoke() },
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 底栏展开态的「乘车码」按钮（跟随底栏收窄进度缩小，保留原 FAB 动画与 miuix 控件）。 */
@Composable
private fun TransitCodeTabAction(
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    com.trackr.ui.components.transitcode.TransitCodeFab(
        expanded = expanded,
        onClick = onClick,
        modifier = modifier,
    )
}

/** 底栏页签图标：复用项目线性矢量图标资源，交给 miuix 玻璃导航栏着色。 */
@Composable
private fun tabBarIcon(key: ScreenKey): ImageVector = when (key) {
    ScreenKey.Home -> vectorResource(Res.drawable.ic_bus)
    ScreenKey.RoutePlan -> vectorResource(Res.drawable.ic_route)
    ScreenKey.Reminders -> vectorResource(Res.drawable.ic_clock)
    ScreenKey.More -> vectorResource(Res.drawable.ic_person)
    else -> error("$key 不是顶层页签")
}
