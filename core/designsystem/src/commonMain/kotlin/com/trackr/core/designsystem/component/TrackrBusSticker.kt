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
 * - [Arriving] 公交进站：公交 + 站牌杆（车已到站）；
 * - [Running] 公交运行中：公交 + 左侧速度线；
 * - [Sleeping] 停运 / 末班已过：车头飘「z z」（打盹）；
 * - [Ghost] 已过站 / 未发车：虚线幽灵公交。
 */
enum class BusStickerTone { Arriving, Running, Sleeping, Ghost }

/**
 * 公交状态贴图——具象侧视公交插画。
 *
 * 绘制规范（网格 120×72，等比缩放）：
 * - 双色分层：[tint] 负责结构（描边/车窗/车轮），[accent] 负责强调（腰线/站牌/车灯/速度线），
 *   默认 accent = tint，单色场景零配置；
 * - 层级：车身填充（弱）→ 腰线（中）→ 车窗/车门（中）→ 结构描边（强）→ 车轮/车灯（最强）；
 * - 语义元素统一挂左/上方，不与车身结构抢戏。
 *
 * 各场景尺寸档位（宽×高 dp，保持 120:72 比例或其近似约数）：
 * - 追踪卡水印：112×68 / 线路页发车卡：88×54 / 公交页行卡：46×31。
 */
@Composable
fun TrackrBusSticker(
    tone: BusStickerTone,
    tint: Color,
    modifier: Modifier = Modifier,
    accent: Color = tint,
) {
    val ghost = tone == BusStickerTone.Ghost
    Canvas(modifier.size(width = 120.dp, height = 72.dp)) {
        val w = size.width
        val h = size.height
        fun sx(x: Float) = x * w / 120f
        fun sy(y: Float) = y * h / 72f
        fun r(rx: Float, ry: Float) = CornerRadius(sx(rx), sy(ry))
        val bodyStroke = Stroke(width = 3f * w / 120f, cap = StrokeCap.Round)
        val ghostStroke = Stroke(width = 3f * w / 120f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f)))
        val detailStroke = Stroke(width = 2.2f * w / 120f, cap = StrokeCap.Round)

        // —— 地面投影线：贴图落地感 ——
        drawLine(
            color = tint.copy(alpha = if (ghost) 0.14f else 0.22f),
            start = Offset(sx(6f), sy(64f)),
            end = Offset(sx(114f), sy(64f)),
            strokeWidth = 2.6f * h / 72f,
            cap = StrokeCap.Round,
        )

        // —— 车身（低地板公交：前脸在右）——
        val body = Rect(sx(14f), sy(8f), sx(106f), sy(54f))
        if (!ghost) {
            drawRoundRect(
                color = tint.copy(alpha = 0.10f),
                topLeft = body.topLeft,
                size = body.size,
                cornerRadius = r(13f, 13f),
            )
            // 腰线（强调色横带，画在窗/门之下、车身描边之上）
            drawLine(
                color = accent.copy(alpha = 0.45f),
                start = Offset(sx(18f), sy(45f)),
                end = Offset(sx(102f), sy(45f)),
                strokeWidth = 5f * h / 72f,
                cap = StrokeCap.Butt,
            )
        }

        // —— 车窗带：侧窗 + 前风挡（车头朝右）——
        val sideWindow = Rect(sx(22f), sy(14f), sx(56f), sy(28f))
        val windshield = Rect(sx(60f), sy(14f), sx(94f), sy(28f))
        drawRoundRect(
            color = tint.copy(alpha = if (ghost) 0.10f else 0.26f),
            topLeft = sideWindow.topLeft,
            size = sideWindow.size,
            cornerRadius = r(5f, 5f),
        )
        drawRoundRect(
            color = tint.copy(alpha = if (ghost) 0.10f else 0.26f),
            topLeft = windshield.topLeft,
            size = windshield.size,
            cornerRadius = r(5f, 5f),
        )

        // —— 双开门（居中：两扇 + 中缝 + 把手，门组中心对齐车身中线 x=60）——
        val doorL = Rect(sx(47f), sy(32f), sx(59f), sy(52f))
        val doorR = Rect(sx(61f), sy(32f), sx(73f), sy(52f))
        drawRoundRect(
            color = tint.copy(alpha = if (ghost) 0.10f else 0.20f),
            topLeft = doorL.topLeft,
            size = doorL.size,
            cornerRadius = r(3f, 3f),
        )
        drawRoundRect(
            color = tint.copy(alpha = if (ghost) 0.10f else 0.20f),
            topLeft = doorR.topLeft,
            size = doorR.size,
            cornerRadius = r(3f, 3f),
        )
        if (!ghost) {
            drawLine(
                color = tint.copy(alpha = 0.45f),
                start = Offset(sx(60f), sy(33f)),
                end = Offset(sx(60f), sy(51f)),
                strokeWidth = 1.8f * w / 120f,
            )
            drawLine(
                color = tint.copy(alpha = 0.45f),
                start = Offset(sx(53f), sy(40f)),
                end = Offset(sx(56f), sy(40f)),
                strokeWidth = 1.8f * w / 120f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = tint.copy(alpha = 0.45f),
                start = Offset(sx(64f), sy(40f)),
                end = Offset(sx(67f), sy(40f)),
                strokeWidth = 1.8f * w / 120f,
                cap = StrokeCap.Round,
            )
        }

        // —— 车身结构描边 ——
        drawRoundRect(
            color = tint.copy(alpha = if (ghost) 0.38f else 0.62f),
            topLeft = body.topLeft,
            size = body.size,
            cornerRadius = r(13f, 13f),
            style = if (ghost) ghostStroke else bodyStroke,
        )

        // —— 车轮：后轮居车尾、前轮顶到车头下方（x=88），前后轴均衡 ——
        for (cx in listOf(32f, 88f)) {
            val center = Offset(sx(cx), sy(54f))
            if (ghost) {
                drawCircle(
                    color = tint.copy(alpha = 0.38f),
                    radius = sx(8f),
                    center = center,
                    style = ghostStroke,
                )
            } else {
                drawCircle(color = tint.copy(alpha = 0.72f), radius = sx(8f), center = center)
                drawCircle(color = tint.copy(alpha = 0.22f), radius = sx(3.2f), center = center)
            }
        }

        // —— 车头灯 + 尾灯（强调色）——
        if (!ghost) {
            drawCircle(color = accent.copy(alpha = 0.65f), radius = sx(2.4f), center = Offset(sx(102f), sy(48f)))
            drawCircle(color = accent.copy(alpha = 0.40f), radius = sx(1.8f), center = Offset(sx(17f), sy(48f)))
        }

        when (tone) {
            // 站牌杆 + 牌子：车已进站（强调色站牌）
            BusStickerTone.Arriving -> {
                drawLine(
                    color = tint.copy(alpha = 0.55f),
                    start = Offset(sx(7f), sy(4f)),
                    end = Offset(sx(7f), sy(64f)),
                    strokeWidth = 2.4f * w / 120f,
                    cap = StrokeCap.Round,
                )
                drawRoundRect(
                    color = accent.copy(alpha = 0.68f),
                    topLeft = Offset(sx(2f), sy(4f)),
                    size = Size(sx(13f), sy(12f)),
                    cornerRadius = r(3.5f, 3.5f),
                )
            }
            // 左侧速度线：车在路上跑
            BusStickerTone.Running -> {
                val speeds = listOf(
                    Offset(sx(1f), sy(16f)) to Offset(sx(10f), sy(16f)),
                    Offset(sx(3f), sy(28f)) to Offset(sx(12f), sy(28f)),
                    Offset(sx(1f), sy(40f)) to Offset(sx(9f), sy(40f)),
                )
                for ((a, b) in speeds) {
                    drawLine(
                        color = accent.copy(alpha = 0.5f),
                        start = a,
                        end = b,
                        strokeWidth = detailStroke.width,
                        cap = StrokeCap.Round,
                    )
                }
            }
            // 车头飘「z z」：停运打盹
            BusStickerTone.Sleeping -> {
                val zAlpha = 0.6f
                // 第一枚 z（小）
                drawLine(color = accent.copy(alpha = zAlpha), start = Offset(sx(84f), sy(1f)), end = Offset(sx(90f), sy(1f)), strokeWidth = detailStroke.width, cap = StrokeCap.Round)
                drawLine(color = accent.copy(alpha = zAlpha), start = Offset(sx(90f), sy(1f)), end = Offset(sx(84f), sy(7f)), strokeWidth = detailStroke.width, cap = StrokeCap.Round)
                // 第二枚 z（大）
                drawLine(color = accent.copy(alpha = zAlpha), start = Offset(sx(96f), sy(6f)), end = Offset(sx(103f), sy(6f)), strokeWidth = detailStroke.width, cap = StrokeCap.Round)
                drawLine(color = accent.copy(alpha = zAlpha), start = Offset(sx(103f), sy(6f)), end = Offset(sx(96f), sy(13f)), strokeWidth = detailStroke.width, cap = StrokeCap.Round)
            }
            BusStickerTone.Ghost -> Unit
        }
    }
}
