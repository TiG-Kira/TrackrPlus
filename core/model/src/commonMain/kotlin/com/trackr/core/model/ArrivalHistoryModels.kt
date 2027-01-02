package com.trackr.core.model

import kotlin.math.roundToInt

/**
 * 本机历史到站按 30 分钟时间桶聚合的一行（[bucketMinute] 是桶起点，例如 480 = 08:00）。
 * 只存在本机，不上传。
 */
data class ArrivalHistoryBucket(
    val stationOrder: Int,
    val stationName: String,
    val bucketMinute: Int,
    val averageClockMinute: Double,
    val samples: Int
)

/**
 * 线路详情页在无实时 / 候车信息处展示的历史到站参考：
 * 最近若干天里，该站最接近当前时刻的 30 分钟桶的平均到站时刻。
 */
data class ArrivalHistoryReference(
    val stationOrder: Int,
    val stationName: String,
    val averageClockMinute: Double,
    val samples: Int
) {
    /** 平均到站时刻（HH:mm，四舍五入到分钟） */
    val clockText: String
        get() {
            val total = averageClockMinute.roundToInt().coerceIn(0, 24 * 60 - 1)
            val h = total / 60
            val m = total % 60
            return "${h.toString().padStart(2, '0')}:${m.toString().padStart(2, '0')}"
        }
}
