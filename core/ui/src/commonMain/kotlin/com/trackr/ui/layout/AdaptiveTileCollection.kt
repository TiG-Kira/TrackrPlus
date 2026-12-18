package com.trackr.ui.layout

import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridScope
import com.trackr.core.designsystem.theme.TrackrTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * 网格列表项的统一重排位移动画扩展：
 * 仅开启位置过渡、关闭淡入淡出，避免实时公交轮询列表频繁闪烁；弱动效或关闭微动效时直接退化为无动画。
 */
@Composable
fun LazyGridItemScope.trackrAnimateItemPlacement(enabled: Boolean = true): Modifier {
    if (!enabled) return Modifier
    val motion = TrackrTheme.motion
    return if (motion.microMotionEnabled && !motion.reducedMotion) {
        Modifier.animateItem(
            fadeInSpec = null,
            fadeOutSpec = null,
            placementSpec = TrackrTheme.motionScheme.defaultSpatialSpec(),
        )
    } else {
        Modifier
    }
}

/** 纵向列表项的统一重排位移动画扩展（规则同网格版）。 */
@Composable
fun LazyItemScope.trackrAnimateItemPlacement(enabled: Boolean = true): Modifier {
    if (!enabled) return Modifier
    val motion = TrackrTheme.motion
    return if (motion.microMotionEnabled && !motion.reducedMotion) {
        Modifier.animateItem(
            fadeInSpec = null,
            fadeOutSpec = null,
            placementSpec = TrackrTheme.motionScheme.defaultSpatialSpec(),
        )
    } else {
        Modifier
    }
}

/** 标题、提示等固定占满一行，前一组有奇数张磁贴时也从新行开始。 */
fun LazyGridScope.fullWidthItem(key: Any, contentType: Any, content: @Composable LazyGridItemScope.() -> Unit) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }, contentType = contentType, content = content)
}
