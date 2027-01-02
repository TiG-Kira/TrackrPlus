package com.trackr.core.data.local

import com.trackr.core.data.repository.ArrivalHistoryRepository
import com.trackr.core.database.TrackrDatabase
import com.trackr.core.database.entity.ArrivalPassageEntity
import com.trackr.core.model.ArrivalHistoryBucket
import com.trackr.core.model.BusStop
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** 新存储：本机历史到站落 Room `arrival_passage`（库版本 7） */
class RoomArrivalHistoryRepository(
    private val db: TrackrDatabase
) : ArrivalHistoryRepository {

    override suspend fun recordPassages(
        lineId: String,
        direction: Int,
        stops: List<BusStop>,
        fromOrder: Int,
        toOrder: Int,
        busId: String,
        clockMinute: Int,
        timestampMillis: Long
    ) {
        if (lineId.isBlank() || toOrder <= fromOrder) return
        val passed = stops.filter { it.order > fromOrder && it.order <= toOrder }
        if (passed.isEmpty()) return
        val clock = clockMinute.coerceIn(0, 24 * 60 - 1)
        db.arrivalPassages().insertAll(
            passed.map { stop ->
                ArrivalPassageEntity(
                    lineId = lineId,
                    direction = direction,
                    stationOrder = stop.order,
                    stationName = stop.name,
                    busId = busId,
                    ts = timestampMillis,
                    clockMin = clock
                )
            }
        )
    }

    override suspend fun queryBuckets(
        lineId: String,
        direction: Int,
        stationOrder: Int,
        sinceMillis: Long
    ): List<ArrivalHistoryBucket> =
        db.arrivalPassages().buckets(lineId, direction, stationOrder, sinceMillis).map { row ->
            ArrivalHistoryBucket(
                stationOrder = row.stationOrder,
                stationName = row.stationName,
                bucketMinute = row.bucketMinute,
                averageClockMinute = row.averageClockMinute,
                samples = row.samples
            )
        }

    override suspend fun pruneBefore(beforeMillis: Long) {
        db.arrivalPassages().deleteOlderThan(beforeMillis)
    }

    override suspend fun countAll(): Int = db.arrivalPassages().countAll()

    override suspend fun clear() {
        db.arrivalPassages().deleteAll()
    }
}

/**
 * 旧存储回退路径（SharedPreferences，没有 Room 库）用的内存版：
 * 这次启动里记着、能查，重启就没了；功能和 Room 版一致。
 */
class InMemoryArrivalHistoryRepository : ArrivalHistoryRepository {
    private data class Passage(
        val lineId: String,
        val direction: Int,
        val stationOrder: Int,
        val stationName: String,
        val clockMinute: Int,
        val ts: Long
    )

    private val mutex = Mutex()
    private val passages = mutableListOf<Passage>()

    override suspend fun recordPassages(
        lineId: String,
        direction: Int,
        stops: List<BusStop>,
        fromOrder: Int,
        toOrder: Int,
        busId: String,
        clockMinute: Int,
        timestampMillis: Long
    ) {
        if (lineId.isBlank() || toOrder <= fromOrder) return
        val passed = stops.filter { it.order > fromOrder && it.order <= toOrder }
        if (passed.isEmpty()) return
        val clock = clockMinute.coerceIn(0, 24 * 60 - 1)
        mutex.withLock {
            passed.forEach { stop ->
                passages += Passage(lineId, direction, stop.order, stop.name, clock, timestampMillis)
            }
        }
    }

    override suspend fun queryBuckets(
        lineId: String,
        direction: Int,
        stationOrder: Int,
        sinceMillis: Long
    ): List<ArrivalHistoryBucket> = mutex.withLock {
        passages
            .filter {
                it.lineId == lineId && it.direction == direction &&
                    it.stationOrder == stationOrder && it.ts >= sinceMillis
            }
            .groupBy { (it.clockMinute / 30) * 30 }
            .map { (bucket, rows) ->
                ArrivalHistoryBucket(
                    stationOrder = stationOrder,
                    stationName = rows.last().stationName,
                    bucketMinute = bucket,
                    averageClockMinute = rows.map { it.clockMinute }.average(),
                    samples = rows.size
                )
            }
            .sortedBy { it.bucketMinute }
    }

    override suspend fun pruneBefore(beforeMillis: Long) {
        mutex.withLock { passages.removeAll { it.ts < beforeMillis } }
    }

    override suspend fun countAll(): Int = mutex.withLock { passages.size }

    override suspend fun clear() {
        mutex.withLock { passages.clear() }
    }
}
