package com.trackr.core.data.repository

import com.trackr.core.model.ArrivalHistoryBucket
import com.trackr.core.model.BusStop

/**
 * 本机历史到站（1.2.20）：线路详情轮询看到车辆跨站时记一条「某线路某站某时刻有车」，
 * 无实时 / 候车信息时用 30 分钟时间桶聚合出历史参考。只存在本机，不上传。
 */
interface ArrivalHistoryRepository {

    /**
     * 记录从 [fromOrder]（不含）到 [toOrder]（含）之间经过的站点；[stops] 是当前线路站表。
     * 不满足条件（`toOrder <= fromOrder`、线路 id 为空等）时什么都不做。
     */
    suspend fun recordPassages(
        lineId: String,
        direction: Int,
        stops: List<BusStop>,
        fromOrder: Int,
        toOrder: Int,
        busId: String,
        clockMinute: Int,
        timestampMillis: Long
    )

    /** 某线路 / 方向 / 站在 [sinceMillis] 之后的 30 分钟桶，按桶起点升序 */
    suspend fun queryBuckets(
        lineId: String,
        direction: Int,
        stationOrder: Int,
        sinceMillis: Long
    ): List<ArrivalHistoryBucket>

    /** 清掉 [beforeMillis] 之前的旧记录（控制库大小） */
    suspend fun pruneBefore(beforeMillis: Long)

    /** 本机一共存了多少条到站记录（「我的」清空入口显示用） */
    suspend fun countAll(): Int

    /** 清空全部本机历史到站 */
    suspend fun clear()
}
