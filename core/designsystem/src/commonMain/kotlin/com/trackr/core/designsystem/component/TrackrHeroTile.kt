package com.trackr.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.trackr.core.designsystem.theme.TrackrTheme
import com.trackr.core.designsystem.ui.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.trackr.core.designsystem.theme.specs.HeroStyle

/**
 * 纯视觉 5 槽位主信息磁贴 / 追踪卡片。
 *
 * 根据 [TrackrTheme.layout].heroStyle 在设计系统内部选择呈现形态，业务层零皮肤判断：
 * - [HeroStyle.Standard]：标准 M3 `primaryContainer` 卡片；
 * - [HeroStyle.Matrix]：Nothing 风格高对比反色纯黑/纯白磁贴（大圆角 + 顶部元信息 + 居中大数字 + 底部点阵进度）。
 */
@Composable
fun TrackrHeroTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    header: @Composable () -> Unit,
    action: (@Composable () -> Unit)? = null,
    metric: @Composable () -> Unit,
    supporting: (@Composable () -> Unit)? = null,
    progress: (@Composable () -> Unit)? = null,
    /** 右下角状态贴图（如公交进站/运行中小贴图）。装饰性水印，叠在内容层之下不抢文字。 */
    sticker: (@Composable () -> Unit)? = null,
) {
    when (TrackrTheme.layout.heroStyle) {
        HeroStyle.Standard -> StandardHeroTile(
            onClick = onClick,
            modifier = modifier,
            header = header,
            action = action,
            metric = metric,
            supporting = supporting,
            progress = progress,
            sticker = sticker,
        )
        HeroStyle.Matrix -> MatrixHeroTile(
            onClick = onClick,
            modifier = modifier,
            header = header,
            action = action,
            metric = metric,
            supporting = supporting,
            progress = progress,
            sticker = sticker,
        )
    }
}

@Composable
private fun StandardHeroTile(
    onClick: () -> Unit,
    modifier: Modifier,
    header: @Composable () -> Unit,
    action: (@Composable () -> Unit)?,
    metric: @Composable () -> Unit,
    supporting: (@Composable () -> Unit)?,
    progress: (@Composable () -> Unit)?,
    sticker: (@Composable () -> Unit)?,
) {
    val dimens = TrackrTheme.dimens
    Surface(
        onClick = onClick,
        shape = TrackrTheme.shapes.medium,
        color = TrackrTheme.colorScheme.primaryContainer,
        contentColor = TrackrTheme.colorScheme.onPrimaryContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Box(Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    // 容器色之上叠一层极轻的纵向明暗（上亮下深），让强调卡有纵深而不是一块平涂色
                    .background(
                        Brush.verticalGradient(
                            0f to Color.White.copy(alpha = 0.10f),
                            1f to Color.Black.copy(alpha = 0.10f),
                        )
                    )
                    // 四边统一 cardPadding：标题行 / 大数字 / 说明左对齐同一条线，右侧留白对称。
                    .padding(dimens.cardPadding),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { header() }
                    action?.invoke()
                }
                // 标题行与 40sp 大数字之间拉开 spaceS：hero 数字是整卡的视觉主体，需要呼吸感。
                Spacer(Modifier.height(dimens.spaceS))
                metric()
                supporting?.let {
                    // 大数字紧贴一行说明（spaceXs）：它们表达同一个「当前状态」。
                    Spacer(Modifier.height(dimens.spaceXs))
                    it()
                }
                progress?.let {
                    Spacer(Modifier.height(dimens.spaceS))
                    it()
                }
            }
            // 状态贴图：右下角水印式叠放，给卡片一点插画温度。
            sticker?.let {
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = dimens.spaceS, bottom = dimens.spaceXs)
                ) { it() }
            }
        }
    }
}

@Composable
private fun MatrixHeroTile(
    onClick: () -> Unit,
    modifier: Modifier,
    header: @Composable () -> Unit,
    action: (@Composable () -> Unit)?,
    metric: @Composable () -> Unit,
    supporting: (@Composable () -> Unit)?,
    progress: (@Composable () -> Unit)?,
    sticker: (@Composable () -> Unit)?,
) {
    val dimens = TrackrTheme.dimens
    val surfaceSpec = TrackrTheme.specs.surface
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(surfaceSpec.cardCornerRadius),
        color = TrackrTheme.colorScheme.inverseSurface,
        contentColor = TrackrTheme.colorScheme.inverseOnSurface,
        modifier = modifier.fillMaxWidth(),
    ) {
        Box(Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(
                    horizontal = dimens.cardPadding + 2.dp,
                    vertical = dimens.cardPadding,
                ),
                verticalArrangement = Arrangement.spacedBy(dimens.spaceS),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f)) { header() }
                    action?.invoke()
                }
                metric()
                if (supporting != null || progress != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Box(Modifier.weight(1f)) { supporting?.invoke() }
                        progress?.invoke()
                    }
                }
            }
            sticker?.let {
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = dimens.spaceS, bottom = dimens.spaceXs)
                ) { it() }
            }
        }
    }
}
