package com.trackr.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * 追踪卡贴图的语义变体（由到站 tone 映射）：
 * - [Arriving] 公交进站：车身 + 站牌杆；
 * - [Running] 公开运行中：车身 + 左侧速度线；
 * - [Sleeping] 停运 / 末班已过：车身 + 眼前飘「z z」（打盹）；
 * - [Ghost] 已过站 / 未发车：虚线幽灵车。
 */
enum class BusStickerTone { Arriving, Running, Sleeping, Ghost }

/**
 * 追踪卡右下角的公交状态贴图。纯 Canvas 自绘（不依赖图片资源，KMP 全平台可用），
 * 单色 [tint] + 透明度分层：填充弱、描边中、细节强——叠在强调容器 / 反色磁贴上都成立。
 */
@Composable
fun TrackrBusSticker(
    tone: BusStickerTone,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val ghost = tone == BusStickerTone.Ghost
    Canvas(modifier.size(width = 92.dp, height = 62.dp)) {
        val w = size.width
        val h = size.height
        // 设计稿坐标 92x62，等比缩放到实际画布
        fun sx(x: Float) = x * w / 92f
        fun sy(y: Float) = y * h / 62f
        val dash = PathEffect.dashPathEffect(floatArrayOf(9f, 7f))
        val outline = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        val ghostOutline = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, pathEffect = dash)
        val thin = Stroke(width = 2.4f * w / 92f, cap = StrokeCap.Round)

        // —— 地面线 ——
        drawLine(
            color = tint.copy(alpha = if (ghost) 0.15f else 0.24f),
            start = Offset(sx(4f), sy(55f)),
            end = Offset(sx(86f), sy(55f)),
            strokeWidth = 2.6f * h / 62f,
            cap = StrokeCap.Round,
        )

        // —— 车身 ——
        val body = Rect(sx(18f), sy(10f), sx(78f), sy(48f))
        if (!ghost) {
            drawRoundRect(
                color = tint.copy(alpha = 0.14f),
                topLeft = body.topLeft,
                size = body.size,
                cornerRadius = CornerRadius(sx(10f), sy(10f)),
            )
        }
        drawRoundRect(
            color = tint.copy(alpha = if (ghost) 0.34f else 0.55f),
            topLeft = body.topLeft,
            size = body.size,
            cornerRadius = CornerRadius(sx(10f), sy(10f)),
            style = if (ghost) ghostOutline else outline,
        )

        // —— 车窗：一整条侧窗 + 前风挡 ——
        val sideWindow = Rect(sx(24f), sy(16f), sx(58f), sy(28f))
        val frontWindow = Rect(sx(62f), sy(16f), sx(74f), sy(28f))
        drawRoundRect(
            color = tint.copy(alpha = if (ghost) 0.10f else 0.32f),
            topLeft = sideWindow.topLeft,
            size = sideWindow.size,
            cornerRadius = CornerRadius(sx(4f), sy(4f)),
        )
        drawRoundRect(
            color = tint.copy(alpha = if (ghost) 0.10f else 0.32f),
            topLeft = frontWindow.topLeft,
            size = frontWindow.size,
            cornerRadius = CornerRadius(sx(3f), sy(3f)),
        )

        // —— 车门（前轮后方的竖门）——
        val door = Rect(sx(62f), sy(34f), sx(74f), sy(46f))
        drawRoundRect(
            color = tint.copy(alpha = if (ghost) 0.10f else 0.28f),
            topLeft = door.topLeft,
            size = door.size,
            cornerRadius = CornerRadius(sx(3f), sy(3f)),
        )

        // —— 车轮 ——
        for (cx in listOf(34f, 64f)) {
            val center = Offset(sx(cx), sy(48f))
            if (ghost) {
                drawCircle(
                    color = tint.copy(alpha = 0.34f),
                    radius = sx(6.5f),
                    center = center,
                    style = ghostOutline,
                )
            } else {
                drawCircle(color = tint.copy(alpha = 0.72f), radius = sx(6.5f), center = center)
                drawCircle(color = tint.copy(alpha = 0.18f), radius = sx(2.6f), center = center)
            }
        }

        // —— 车头灯 ——
        if (!ghost) {
            drawCircle(color = tint.copy(alpha = 0.5f), radius = sx(2.1f), center = Offset(sx(76f), sy(43f)))
        }

        when (tone) {
            // 站牌杆 + 牌子：车已经到站
            BusStickerTone.Arriving -> {
                drawLine(
                    color = tint.copy(alpha = 0.55f),
                    start = Offset(sx(10f), sy(6f)),
                    end = Offset(sx(10f), sy(55f)),
                    strokeWidth = 2.4f * w / 92f,
                    cap = StrokeCap.Round,
                )
                drawRoundRect(
                    color = tint.copy(alpha = 0.62f),
                    topLeft = Offset(sx(4f), sy(6f)),
                    size = Size(sx(12f), sy(11f)),
                    cornerRadius = CornerRadius(sx(3f), sy(3f)),
                )
            }
            // 左侧速度线：车在路上跑
            BusStickerTone.Running -> {
                val speeds = listOf(
                    Offset(sx(2f), sy(18f)) to Offset(sx(13f), sy(18f)),
                    Offset(sx(6f), sy(28f)) to Offset(sx(15f), sy(28f)),
                    Offset(sx(2f), sy(38f)) to Offset(sx(11f), sy(38f)),
                )
                for ((a, b) in speeds) {
                    drawLine(color = tint.copy(alpha = 0.42f), start = a, end = b, strokeWidth = thin.width, cap = StrokeCap.Round)
                }
            }
            // 车头飘「z z」：停运打盹
            BusStickerTone.Sleeping -> {
                val zAlpha = 0.58f
                // 第一枚 z（小）
                drawLine(color = tint.copy(alpha = zAlpha), start = Offset(sx(66f), sy(2f)), end = Offset(sx(71f), sy(2f)), strokeWidth = thin.width, cap = StrokeCap.Round)
                drawLine(color = tint.copy(alpha = zAlpha), start = Offset(sx(71f), sy(2f)), end = Offset(sx(66f), sy(7f)), strokeWidth = thin.width, cap = StrokeCap.Round)
                // 第二枚 z（大一点）
                drawLine(color = tint.copy(alpha = zAlpha), start = Offset(sx(76f), sy(9f)), end = Offset(sx(82f), sy(9f)), strokeWidth = thin.width, cap = StrokeCap.Round)
                drawLine(color = tint.copy(alpha = zAlpha), start = Offset(sx(82f), sy(9f)), end = Offset(sx(76f), sy(15f)), strokeWidth = thin.width, cap = StrokeCap.Round)
            }
            BusStickerTone.Ghost -> Unit
        }
    }
}
