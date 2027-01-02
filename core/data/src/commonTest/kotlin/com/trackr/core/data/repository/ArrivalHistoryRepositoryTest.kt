package com.trackr.core.data.repository

import com.trackr.core.data.local.InMemoryArrivalHistoryRepository
import com.trackr.core.model.BusStop
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 本机历史到站仓库（内存回退实现）：跨站记录、30 分钟桶聚合、过期清理、清空 */
class ArrivalHistoryRepositoryTest {

    private val stops = listOf(
        BusStop(stopId = "s1", name = "甲站", order = 1),
        BusStop(stopId = "s2", name = "乙站", order = 2),
        BusStop(stopId = "s3", name = "丙站", order = 3),
        BusStop(stopId = "s4", name = "丁站", order = 4)
    )

    @Test
    fun recordPassages_recordsPassedStopsInRange_only() = runTest {
        val repo = InMemoryArrivalHistoryRepository()
        repo.recordPassages("L1", 0, stops, fromOrder = 1, toOrder = 3, busId = "b1", clockMinute = 485, timestampMillis = 1_000L)
        // 顺序反了 / 线路 id 为空：不记
        repo.recordPassages("L1", 0, stops, fromOrder = 3, toOrder = 1, busId = "b1", clockMinute = 485, timestampMillis = 2_000L)
        repo.recordPassages("", 0, stops, fromOrder = 1, toOrder = 3, busId = "b1", clockMinute = 485, timestampMillis = 2_000L)

        assertEquals(2, repo.countAll())
        assertTrue(repo.queryBuckets("L1", 0, 1, sinceMillis = 0L).isEmpty())
        val buckets = repo.queryBuckets("L1", 0, 2, sinceMillis = 0L)
        assertEquals(1, buckets.size)
        assertEquals(2, buckets.single().stationOrder)
        assertEquals("乙站", buckets.single().stationName)
        assertEquals(480, buckets.single().bucketMinute)
        assertEquals(485.0, buckets.single().averageClockMinute)
        assertEquals(1, buckets.single().samples)
        // 方向不同查不到
        assertTrue(repo.queryBuckets("L1", 1, 3, sinceMillis = 0L).isEmpty())
    }

    @Test
    fun queryBuckets_groupsBy30Minute_andFiltersBySince() = runTest {
        val repo = InMemoryArrivalHistoryRepository()
        repo.recordPassages("L1", 0, stops, 1, 2, "b1", clockMinute = 481, timestampMillis = 1_000L)
        repo.recordPassages("L1", 0, stops, 1, 2, "b2", clockMinute = 489, timestampMillis = 2_000L)
        repo.recordPassages("L1", 0, stops, 1, 2, "b3", clockMinute = 493, timestampMillis = 3_000L)
        repo.recordPassages("L1", 0, stops, 1, 2, "b4", clockMinute = 512, timestampMillis = 4_000L)

        val all = repo.queryBuckets("L1", 0, 2, sinceMillis = 0L)
        assertEquals(listOf(480, 510), all.map { it.bucketMinute })
        assertEquals(listOf(3, 1), all.map { it.samples })
        assertEquals((481.0 + 489.0 + 493.0) / 3, all[0].averageClockMinute, 1e-9)

        val recent = repo.queryBuckets("L1", 0, 2, sinceMillis = 3_000L)
        assertEquals(listOf(480, 510), recent.map { it.bucketMinute })
        assertEquals(1, recent[0].samples)

        // 清理早于 3000 的记录
        repo.pruneBefore(3_000L)
        assertEquals(2, repo.countAll())
        // clockMinute 越界会被钳到 0..1439
        repo.recordPassages("L2", 0, stops, 0, 1, "b9", clockMinute = 2000, timestampMillis = 5_000L)
        assertEquals(1439.0, repo.queryBuckets("L2", 0, 1, sinceMillis = 0L).single().averageClockMinute)

        repo.clear()
        assertEquals(0, repo.countAll())
    }
}
