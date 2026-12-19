package com.trackr.core.model

/**
 * 地铁时刻表静态兜底（1.1.7）。
 *
 * Open Metro 动态接口不可用时用这份近似数据：全国地铁绝大多数线路的首班在 05:50~06:30、
 * 末班在 22:30~23:30。这里给一个保守的通用区间，并明确标注 [MetroTimeSource.STATIC]，
 * UI 必须提示「静态时刻表，运营可能有变化」。这是"能推算但精度有限"的兜底，不是精确班次。
 */
object MetroStaticSchedule {

    /** 通用首末班（周一至周日相同），静态近似 */
    private val WEEK = List(7) { "06:00" }
    private val WEEK_END = List(7) { "23:00" }

    /**
     * 给一条线路构造静态兜底时刻表。
     * @param rideSecondsByStop 若能拿到分段乘车时长则带上，否则空（此时不显示站间用时）
     */
    fun fallback(
        networkId: String,
        lineId: String,
        lineName: String,
        rideSecondsByStop: List<Int> = emptyList(),
        directionLabel: String = ""
    ): MetroLineSchedule = MetroLineSchedule(
        networkId = networkId,
        lineId = lineId,
        lineName = lineName,
        directionLabel = directionLabel,
        firstTrain = WEEK,
        lastTrain = WEEK_END,
        rideSecondsByStop = rideSecondsByStop,
        source = MetroTimeSource.STATIC,
        syncedAtMillis = 0L
    )
}
