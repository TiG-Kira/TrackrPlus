package com.trackr.ui.components.arrival

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import com.trackr.core.designsystem.theme.TrackrTheme
import com.trackr.core.designsystem.ui.Surface
import com.trackr.core.designsystem.ui.Text
import com.trackr.core.designsystem.component.BusStickerTone
import com.trackr.core.designsystem.component.TrackrBusSticker
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trackr.core.designsystem.theme.item
import com.trackr.core.domain.arrival.ArrivalDisplay
import com.trackr.core.domain.arrival.ArrivalTone

/**
 * 一条到站文字的扁平 UI 模型（重构计划 §4.1：只有 String / 枚举，编译器自动判稳定）。
 *
 * @param big 右侧大字（「4 分钟」「到站了」「下一班 07:20」）
 * @param small 大字下面的小字（「2 站」「从 白石洲 发车」）；空串不显示
 */
@Immutable
data class ArrivalUi(
    val big: String,
    val small: String,
    val tone: ArrivalTone
) {
    companion object {
        /** 由 [ArrivalDisplay] 转来 */
        fun of(display: ArrivalDisplay): ArrivalUi =
            ArrivalUi(big = display.headline, small = display.detail, tone = display.tone)
    }
}

/** 到站文字颜色：绿 = 快到 / 已到；正文色 = 在路上；灰 = 车都过了 / 没发车 / 加载；橙 = 末班已过 / 停运（v3） */
@Composable
fun arrivalToneColor(tone: ArrivalTone): Color = when (tone) {
    ArrivalTone.Go -> TrackrTheme.colors.go
    ArrivalTone.Normal -> TrackrTheme.colorScheme.onSurface
    ArrivalTone.Mute -> TrackrTheme.colorScheme.onSurfaceVariant
    ArrivalTone.Warn -> TrackrTheme.colors.warn
}

/** 行尾的到站文字：上面大字（按 [ArrivalTone] 上色），下面小字，右对齐；贴图锚定在卡片最右缘（与状态行同高） */
@Composable
fun ArrivalTrailing(arrival: ArrivalUi, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = arrival.big,
                style = TrackrTheme.typography.item,
                color = arrivalToneColor(arrival.tone),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End
            )
            if (arrival.small.isNotBlank()) {
                Text(
                    text = arrival.small,
                    style = TrackrTheme.typography.bodySmall,
                    color = TrackrTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End
                )
            }
        }
        // 卡片右侧的公交状态贴图：与追踪卡同一套状态图标（进站 / 运行中 / 停运打盹 / 已过站幽灵）。
        // 位于 RowCard 的 cardPadding 内边距之内，不贴死卡片边缘。
        val stickerTone = when (arrival.tone) {
            ArrivalTone.Go -> BusStickerTone.Arriving
            ArrivalTone.Normal -> BusStickerTone.Running
            ArrivalTone.Warn -> BusStickerTone.Sleeping
            ArrivalTone.Mute -> BusStickerTone.Ghost
        }
        TrackrBusSticker(
            tone = stickerTone,
            tint = TrackrTheme.colorScheme.onSurfaceVariant,
            accent = TrackrTheme.colorScheme.primary,
            modifier = Modifier.size(width = 46.dp, height = 31.dp),
        )
    }
}

/** 线路号小方块（v3：圆角 8dp，品牌浅蓝底）；名字为空时不画空壳，免得只剩一个空白圆角块（issue #20） */
@Composable
fun LineBadge(name: String, modifier: Modifier = Modifier) {
    if (name.isBlank()) return
    Surface(
        shape = TrackrTheme.shapes.small,
        color = TrackrTheme.colorScheme.primaryContainer,
        contentColor = TrackrTheme.colorScheme.onPrimaryContainer,
        modifier = modifier
    ) {
        Text(
            text = name,
            style = TrackrTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}
