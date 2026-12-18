package com.trackr.ui.bottombar

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

/** 应用底栏的实际内容高度，不包含系统安全区；没有底栏（详情页、长辈版）时为 0。 */
val LocalBottomBarHeight = staticCompositionLocalOf { 0.dp }

/**
 * 底栏（页签）收起时，页面底部贴着它的悬浮元素要跟着往下挪的距离（px）。
 *
 * 由应用根布局提供：0 = 底栏完全显示；正数 = 底栏已经滑下去多少，页面里贴底的按钮跟着挪多少。
 * 页面在布局阶段读这个值（`Modifier.offset { }`），底栏动画时不用重组也能逐帧跟上。
 */
val LocalBottomBarCollapseOffset = staticCompositionLocalOf<() -> Float> { { 0f } }

/**
 * 追客+：导航栏「收缩为左下角小圆钮」的进度（0f = 完全展开，1f = 已收缩）。
 * 由根布局在布局 / 绘制阶段读取，乘车码按钮据此同步缩小并下沉为与圆钮同尺寸的圆形按钮。
 */
val LocalBottomBarCollapseFraction = staticCompositionLocalOf<() -> Float> { { 0f } }

/**
 * 页面取景层（根内容挂 `.layerBackdrop`）：页面里的玻璃控件（乘车码按钮等）
 * 采样它做 miuix glass 折射，与顶栏 / 底栏共用同一条取样链；为 null 时回落纯色。
 */
val LocalGlassBackdrop = staticCompositionLocalOf<top.yukonga.miuix.kmp.blur.Backdrop?> { null }
