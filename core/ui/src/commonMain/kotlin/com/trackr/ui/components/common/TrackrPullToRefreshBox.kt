package com.trackr.ui.components.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import com.trackr.core.designsystem.ui.PullToRefreshState
import com.trackr.core.designsystem.ui.TopAppBarScrollBehavior
import com.trackr.core.designsystem.ui.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.trackr.core.designsystem.theme.TrackrTheme
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.rememberPullToRefreshState as rememberMiuixPullToRefreshState
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 统一的主动下拉刷新容器（追客+：改用 miuix 的 [PullToRefresh] 控件）。
 *
 * - 使用 miuix 下拉刷新指示器与四态文案（下拉刷新 / 松开立即刷新 / 正在刷新… / 刷新完成）；
 * - 仅在用户主动触发下拉刷新且允许微动效时给出轻量触觉反馈，后台静默轮询不触发。
 *
 * @param state 兼容既有调用方的旧状态参数；miuix 刷新状态在内部自持，不使用该参数。
 * @param indicatorTopPadding 刷新指示器顶部预留（映射到 miuix 的 contentPadding.top）。
 */
@Composable
fun TrackrPullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    state: PullToRefreshState = rememberPullToRefreshState(),
    indicatorTopPadding: Dp = 0.dp,
    topAppBarScrollBehavior: TopAppBarScrollBehavior? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val motion = TrackrTheme.motion
    val hapticEnabled = motion.microMotionEnabled && !motion.reducedMotion
    val miuixState = rememberMiuixPullToRefreshState()

    PullToRefresh(
        isRefreshing = isRefreshing,
        onRefresh = {
            if (hapticEnabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            onRefresh()
        },
        modifier = modifier,
        pullToRefreshState = miuixState,
        contentPadding = PaddingValues(top = indicatorTopPadding),
        topAppBarScrollBehavior = topAppBarScrollBehavior?.miuixBehavior,
        color = MiuixTheme.colorScheme.primary,
        refreshTexts = listOf("下拉刷新", "松开立即刷新", "正在刷新…", "刷新完成"),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            content()
        }
    }
}
