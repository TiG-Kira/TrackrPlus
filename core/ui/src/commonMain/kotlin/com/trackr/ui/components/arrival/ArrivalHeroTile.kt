package com.trackr.ui.components.arrival

import com.trackr.core.designsystem.ui.LocalContentColor
import com.trackr.core.designsystem.theme.TrackrTheme
import com.trackr.core.designsystem.ui.Text
import com.trackr.core.designsystem.ui.Surface
import com.trackr.core.designsystem.ui.TextButton
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trackr.core.designsystem.component.TrackrHeroTile
import com.trackr.core.designsystem.component.TrackrProximityDots
import com.trackr.core.designsystem.component.BusStickerTone
import com.trackr.core.designsystem.component.TrackrBusSticker
import com.trackr.core.designsystem.theme.eta
import com.trackr.core.domain.arrival.ArrivalTone

/**
 * 带公交实时到站语义的 Hero 追踪卡片（放在 `:core:ui`，把领域到站状态映射到 `:core:designsystem` 的 [TrackrHeroTile]）。
 *
 * 反色磁贴（如 Nothing 风格）上自动保证文字对比度：紧急/即将到站使用主题强调红，其余使用高对比反色文字。
 * 标准形态（强调容器卡）上内容全部走容器前景色：大数字不再按音调换成黑/绿等与容器打架的颜色，
 * 「结束」收敛成低透明度幽灵胶囊，整卡只保留一种强调观感。
 */
@Composable
fun ArrivalHeroTile(
    title: String,
    arrival: ArrivalUi,
    detail: String,
    onOpen: () -> Unit,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    actionModifier: Modifier = Modifier,
    proximityDots: Int? = null,
) {
    val isInvertedHero = TrackrTheme.specs.surface.useInvertedHeroSurface
    TrackrHeroTile(
        onClick = onOpen,
        modifier = modifier,
        header = {
            Text(
                text = title,
                style = TrackrTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        action = {
            if (isInvertedHero) {
                TextButton(onClick = onAction, modifier = actionModifier) {
                    Text(
                        text = actionLabel,
                        color = TrackrTheme.colors.inverseAccent,
                        style = TrackrTheme.typography.labelLarge,
                    )
                }
            } else {
                // 幽灵胶囊：容器前景色的低透明底 + 描边，弱化破坏性操作在强调卡上的视觉重量
                Surface(
                    onClick = onAction,
                    shape = CircleShape,
                    color = TrackrTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.14f),
                    contentColor = TrackrTheme.colorScheme.onPrimaryContainer,
                    border = BorderStroke(1.dp, TrackrTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.28f)),
                    modifier = actionModifier,
                ) {
                    Text(
                        text = actionLabel,
                        style = TrackrTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }
            }
        },
        metric = {
            val metricColor: Color = if (isInvertedHero) {
                when (arrival.tone) {
                    ArrivalTone.Go -> TrackrTheme.colors.inverseAccent
                    ArrivalTone.Normal -> LocalContentColor.current
                    ArrivalTone.Warn -> TrackrTheme.colors.inverseWarn
                    ArrivalTone.Mute -> LocalContentColor.current.copy(alpha = 0.65f)
                }
            } else {
                // 强调容器卡上统一用容器前景色（白），音调语义由文案本身（即将进站/已进站/已过站）表达
                TrackrTheme.colorScheme.onPrimaryContainer
            }
            Text(
                text = arrival.big,
                style = TrackrTheme.typography.eta,
                color = metricColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        supporting = if (detail.isNotBlank()) {
            {
                Text(
                    text = detail,
                    style = TrackrTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else null,
        progress = if (isInvertedHero && proximityDots != null) {
            {
                TrackrProximityDots(
                    filledCount = proximityDots,
                    accentColor = TrackrTheme.colors.inverseAccent,
                    highlightLastActive = arrival.tone == ArrivalTone.Go,
                )
            }
        } else null,
        // 右下角公交状态贴图：进站 / 运行中 / 停运打盹 / 已过站幽灵，随到站 tone 切换。
        sticker = {
            val stickerTone = when (arrival.tone) {
                ArrivalTone.Go -> BusStickerTone.Arriving
                ArrivalTone.Normal -> BusStickerTone.Running
                ArrivalTone.Warn -> BusStickerTone.Sleeping
                ArrivalTone.Mute -> BusStickerTone.Ghost
            }
            val stickerTint = if (isInvertedHero) {
                TrackrTheme.colorScheme.inverseOnSurface
            } else {
                TrackrTheme.colorScheme.onPrimaryContainer
            }
            TrackrBusSticker(tone = stickerTone, tint = stickerTint)
        },
    )
}
